package ar.orbital;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Solo en -Psmoke. Hace avanzar los controladores reales del mundo de prueba en el hilo del servidor. */
public final class PadCheck {
    private final ServerPlayer player;
    private Machine m;
    private final boolean light;
    private final String name,mission;
    private final List<String> cues=new ArrayList<>();
    private int tick;

    private PadCheck(ServerPlayer player,Machine m,boolean light){
        this.player=player;this.m=m;this.light=light;
        name=light?"FALCON9":"STARSHIP";
        mission=light?"repetidor":"luna";
    }

    static void run(ServerPlayer p,Machine starship,Machine falcon){
        if(!p.server.isSameThread()||p.serverLevel()!=p.server.overworld()||starship==null||falcon==null)
            throw new IllegalStateException("PAD CHECK missing server context or controller");
        var book=Book.get(p.server);
        String team=Worlds.team(p);
        var campaign=book.teams.getCompound(team).copy();
        if(starship.team.equals(falcon.team)||starship.team.equals(team)||falcon.team.equals(team)
            ||Frames.axis(starship).distSqr(Frames.axis(falcon))<32*32)
            throw new IllegalStateException("PAD CHECK overlapping pads or shared teams");
        p.closeContainer();
        var o=Frames.axis(starship);
        new PadCheck(p,falcon,true).exercise();
        new PadCheck(p,starship,false).exercise();
        if(!Worlds.team(p).equals(team)||!campaign.equals(book.teams.getCompound(team)))
            throw new IllegalStateException("PAD CHECK campaign modified by a test flight");

        // El vuelo tripulado se prueba aparte en LunarCheck. Acá la Starship sigue montada.
        p.getAbilities().flying=true;p.onUpdateAbilities();p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        p.teleportTo(p.serverLevel(),o.getX()+15.5,o.getY()+9,o.getZ()+28.5,152,-7);
        System.out.println("ORBITAL PAD CHECK PASSED · independent teams · lunar preflight at "+o.toShortString());
    }

    private void require(boolean pass,String reason){
        if(!pass)throw new IllegalStateException("PAD CHECK "+name+" "+reason+" at "+m.getBlockPos().toShortString()+
            " tick="+tick+" countdown="+m.countdown+" flight="+m.flight+" service="+m.service+" status="+m.status);
    }
    private void log(String detail){System.out.println("PAD CHECK "+name+" "+detail);}
    private CompoundTag stores(){
        var data=new CompoundTag();m.store.save(data);return data;
    }

    private void unchanged(CompoundTag full,String reason){
        require(m.countdown==0&&m.flight==0&&stores().equals(full)&&!Book.data(m).hasUUID("roverLaunch")
            &&!m.state.hasUUID("boarding")&&!player.isPassenger()&&player.serverLevel()==player.server.overworld(),reason);
    }

    private String preflight(){return Launch.check(m,light?player:null,mission);}

    private void manifest(){
        var net=Book.data(m);
        require(net.getInt("repetidor")==0&&net.getInt("satFE")==0&&!net.getBoolean("signal")
            &&!net.getBoolean("radio")&&!net.getBoolean("rover")&&!net.hasUUID("rv")
            &&!net.getBoolean("informe")&&!net.getBoolean("camp"),"progress granted before flight");
        require(m.store.count("repetidor")==(light?1:0)&&m.store.count("m01")==(light?0:1)
            &&m.store.count("filtro")==(light?0:1),"wrong compact cargo");
        int fuel=light?12000:96000;
        require(Launch.fuel(m,mission)*1000==fuel&&m.store.fluid[0]==4000&&m.store.fluid[1]==fuel
            &&m.store.fluid[light?3:2]==fuel&&m.store.fluid[light?2:3]==0&&m.store.gas[0]==(light?0:6000)
            &&m.store.fe==180000,"wrong compact supplies");
        require(!Launch.check(m,player,light?"robot":"repetidor").isEmpty(),"legacy mission accepted");
        long home=net.getLong("home");
        try{
            net.putLong("home",m.getBlockPos().east().asLong());
            require(!TestPad.check(m).isEmpty()&&!preflight().isEmpty(),"accepted a different demonstration controller");
        }finally{net.putLong("home",home);}
    }

    private void rejectMove(BlockPos dest,String reason){
        var level=player.serverLevel();
        var original=m.saveWithoutMetadata().copy();
        var net=Book.data(m).copy();
        require(!ControllerMove.move(player,m,dest).isEmpty(),"accepted move "+reason);
        require(level.getBlockEntity(m.getBlockPos())==m&&!m.isRemoved()&&level.isEmptyBlock(dest)
            &&level.getBlockEntity(dest)==null&&original.equals(m.saveWithoutMetadata())&&net.equals(Book.data(m)),
            "changed controller or team after rejected move "+reason);
    }

    // Simula que una protección de terreno veta la colocación ya iniciada en el destino.
    public static final class PlaceVeto {
        private final BlockPos dest;
        private final ServerPlayer player;
        private boolean seen;
        private PlaceVeto(BlockPos dest,ServerPlayer player){this.dest=dest;this.player=player;}
        @SubscribeEvent public void veto(BlockEvent.EntityPlaceEvent event){
            if(event.getEntity()==player&&event.getPos().equals(dest)){
                seen=true;event.setCanceled(true);
            }
        }
    }

    private void moveCheck(){
        var level=player.serverLevel();
        var axis=Frames.axis(m);
        var home=m.getBlockPos();
        var side=home.east(3);
        var area=new AABB(home).inflate(4);
        int drops=level.getEntitiesOfClass(ItemEntity.class,area).size();
        require(level.isEmptyBlock(side.above()),"unexpected floor above test site");
        rejectMove(side.above(2),"without floor");
        var owner=m.owner;
        try{
            m.owner=UUID.randomUUID();
            rejectMove(side,"by non-owner");
        }finally{m.owner=owner;}
        var veto=new PlaceVeto(side,player);
        MinecraftForge.EVENT_BUS.register(veto);
        try{
            rejectMove(side,"into protected land");
            require(veto.seen,"missing Forge placement event");
        }finally{MinecraftForge.EVENT_BUS.unregister(veto);}

        // Solo cambian el ancla explícita del eje y las coordenadas de la red.
        var expected=m.saveWithoutMetadata().copy();
        expected.getCompound("state").putLong("padAxis",axis.asLong());
        var net=Book.data(m).copy();
        for(var dest:List.of(side,home)){
            var old=m;
            var from=old.getBlockPos();
            String why=ControllerMove.move(player,old,dest);
            require(why.isEmpty(),"move to "+dest.toShortString()+" failed · "+why);
            require(old.isRemoved()&&level.isEmptyBlock(from)&&level.getBlockEntity(from)==null
                &&level.getBlockEntity(dest) instanceof Machine,"old or missing controller after move");
            m=(Machine)level.getBlockEntity(dest);
            var sync=m.getUpdateTag().getCompound("state");
            require(Frames.axis(m).equals(axis)&&sync.contains("padAxis")&&sync.getLong("padAxis")==axis.asLong(),
                "server or client axis drift");
            require(player.getUUID().equals(m.owner)&&m.locked&&m.allowed(player),"lost owner or permissions");
            require(expected.equals(m.saveWithoutMetadata()),"changed vehicle, cargo or controller state");
            require(level.getEntitiesOfClass(ItemEntity.class,area).size()==drops,"dropped cargo during move");
            net.putLong("home",dest.asLong());net.putLong("radioPos",dest.asLong());
            require(net.equals(Book.data(m)),"wrong team or radio after move");
            why=preflight();
            require(why.isEmpty()&&Worlds.actions(m).equals(List.of(mission)),"preflight after move · "+why);
        }
        log("MOVE PASSED · no floor, non-owner and Forge veto rejected · round trip without drops · axis and preflight OK");
    }

    private void interlocks(CompoundTag full){
        var level=player.serverLevel();
        var support=Frames.axis(m).east(light?2:4);
        var original=level.getBlockState(support);
        require(original.is(Orbital.block("apoyo")),"missing support in initial plan");
        // Sólo el Falcon sin tripulación debe iniciar una cuenta en esta prueba.
        for(boolean running:new boolean[]{false,true}){
            if(running&&!light)break;
            if(running){
                m.press(player,mission);
                require(m.countdown==600,"countdown before fault");
            }
            require(level.removeBlock(support,false),"could not remove test support");
            try{
                if(running)for(int i=0;i<20;i++)Launch.tick(m);
                else if(light)m.press(player,mission);
                unchanged(full,"charge with missing support");
                require((light?m.status:preflight()).contains(support.toShortString()),"missing fault position");
            }finally{
                level.setBlockAndUpdate(support,original);
            }
            require(preflight().isEmpty(),"did not recover after replacing support");
        }
        log("support removed and restored · rejected before launch"+(light?" and at T-29":"")+" · no charge");
        int oxygen=m.store.fluid[1];
        try{
            m.store.fluid[1]=oxygen-1;
            var shortLoad=stores();
            require(!preflight().isEmpty(),"accepted a short LOX load");
            if(light)m.press(player,mission);
            unchanged(shortLoad,"charged with 1 mB of LOX missing");
        }finally{
            m.store.fluid[1]=oxygen;
            m.sync();
        }
        log("one mB of LOX missing · no charge");
        if(!light){
            try{
                m.store.gas[0]--;
                require(!preflight().isEmpty(),"accepted a short breathable oxygen load");
            }finally{m.store.gas[0]++;}
            return;
        }
        m.press(player,mission);
        require(m.countdown==600&&Worlds.actions(m).contains("abortar"),"abort action missing");
        rejectMove(m.getBlockPos().east(3),"during countdown");
        for(int i=0;i<41;i++)Launch.tick(m);
        require(m.countdown==559,"early countdown drift");
        m.press(player,"abortar");
        unchanged(full,"charge after abort");
        log("manual abort after 41 ticks · inventory, fluids and FE unchanged");
    }

    // Serializar a bytes separa de verdad los CompoundTag y arreglos de la instancia en uso.
    private void reload(String when){
        try{
            var pilot=m.pilot();
            var original=m.saveWithoutMetadata().copy();
            var bytes=new ByteArrayOutputStream();
            NbtIo.writeCompressed(original,bytes);
            var saved=NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()));
            var fresh=new Machine(m.getBlockPos(),m.getBlockState());
            fresh.load(saved.copy());
            require(original.equals(fresh.saveWithoutMetadata()),"NBT mismatch "+when);
            m.load(saved);
            require(m.pilot()==pilot&&pilot==(light?player:null)&&m.allowed(player)
                &&m.state.getBoolean("compact")&&TestPad.check(m).isEmpty(),"reload "+when);
            m.sync();
            log("NBT round trip "+when+" · "+bytes.size()+" bytes");
        }catch(IOException ex){
            throw new IllegalStateException("PAD CHECK "+name+" NBT "+when,ex);
        }
    }

    @SubscribeEvent public void onSound(PlayLevelSoundEvent.AtPosition e){
        if(e.getLevel()!=m.getLevel()||e.getSource()!=SoundSource.BLOCKS||e.getSound()==null||e.getNewVolume()<=0)return;
        var id=e.getSound().value().getLocation();
        if(id.getNamespace().equals(Orbital.MOD))cues.add(id.getPath()+"@"+tick);
    }

    private void flight(CompoundTag full){
        var o=Frames.axis(m);
        int fuel=Launch.fuel(m,mission)*1000;
        UUID aborted=m.state.getUUID("launch");
        m.press(player,mission);
        UUID launch=m.state.getUUID("launch");
        require(m.countdown==600&&!aborted.equals(launch),"stale launch ID after abort");
        player.teleportTo(player.serverLevel(),o.getX()+.5,o.getY()+.05,o.getZ()+23.5,180,-15);
        for(tick=1;tick<600;tick++){
            Launch.tick(m);
            require(m.countdown==600-tick&&m.flight==0,"premature ignition or cancellation");
            if(tick==317)reload("during countdown");
        }
        require(stores().equals(full),"charged before ignition");
        Launch.tick(m);
        require(m.countdown==0&&m.flight==1&&m.store.fe==full.getInt("fe")-60000
            &&Arrays.stream(m.store.fluid).allMatch(v->v==0)&&m.store.count("repetidor")==0,"ignition charge");
        var net=Book.data(m);
        require(!net.hasUUID("roverLaunch")&&net.getInt("repetidor")==0,"premature or wrong payload reservation");
        log("ignition at tick 600 · 4000 mB water · "+fuel+" mB per propellant · 60000 FE");
        for(int f=1;f<=3000;f++){
            tick=600+f;
            Launch.tick(m);
            if(f<3000)require(m.flight==f+1,"flight stalled");
            if(f==540)require(m.status.equals("Separación"),"separation");
            if(f==1799)require(!m.state.getBoolean("delivered"),"premature delivery");
            if(f==1800){
                require(m.state.getBoolean("delivered")&&net.getBoolean("receipt_"+launch),"no delivery receipt");
                require(net.getInt("repetidor")==1&&!net.getBoolean("rover")&&!net.hasUUID("rv"),"wrong repeater delivery");
                reload("after delivery");
                var receipt=net.copy();
                require(Worlds.deliver(m)&&net.equals(receipt),"delivery repeated after reload");
                log("delivered "+mission+" once at flight tick 1800");
            }
        }
        log("sound events "+cues);
        require(cues.stream().filter(s->s.startsWith("start@")||s.startsWith("engine@")).toList()
            .equals(List.of("start@600","engine@664")),"ignition or engine timing");
    }

    private void recovered(UUID originalId){
        var sync=m.getUpdateTag().getCompound("state");
        require(m.flight==0&&m.vehicle.isEmpty()&&m.mission.isEmpty()&&m.state.getInt("f")==1
            &&originalId.equals(m.state.getUUID("fID")),"wrong recovered stage");
        require(!m.state.contains("aID")&&!m.state.contains("a")&&!m.state.getBoolean("soloA")
            &&!m.state.getBoolean("pair")&&m.state.getBoolean("first")&&!m.state.getBoolean("soloB"),"stage flags");
        require(sync.getBoolean("first")&&sync.getBoolean("compact")&&sync.getBoolean("compactFalcon")
            &&!sync.getBoolean("soloA")&&!sync.getBoolean("pair"),"client stage flags");
    }

    private void exercise(){
        var level=player.serverLevel();var o=Frames.axis(m);
        require(level.getBlockEntity(m.getBlockPos())==m&&m.allowed(player)&&m.state.getBoolean("compact")
            &&m.state.getBoolean("compactFalcon")==light&&Book.data(m).getBoolean("demo"),"not a live test controller");
        player.teleportTo(level,o.getX()+.5,o.getY()+.05,o.getZ()+9.5,180,28);
        String why=preflight();
        require(why.isEmpty()&&Worlds.actions(m).equals(List.of(mission)),"initial preflight · "+why);
        require(light||m.state.hasUUID("aID"),"missing initial booster");
        var originalId=m.state.getUUID(light?"fID":"bID");
        var full=stores();
        manifest();
        moveCheck();
        interlocks(full);
        if(!light){
            reload("before boarding");
            unchanged(full,"lunar preflight moved the pilot or consumed cargo");
            why=Launch.check(m,player,mission);
            require(why.isEmpty()&&!m.state.getBoolean("away")&&m.state.hasUUID("aID")
                &&originalId.equals(m.state.getUUID("bID")),"lunar boarding unavailable · "+why);
            log("PASSED · direct lunar preflight · M-01, filter, 6000 O2 · pilot remains on Earth");
            return;
        }
        MinecraftForge.EVENT_BUS.register(this);
        try{flight(full);}finally{MinecraftForge.EVENT_BUS.unregister(this);}
        recovered(originalId);
        require(m.service==1200,"first service duration");
        int fe=m.store.fe;
        for(int i=1;i<=1200;i++){
            Launch.maintain(m);
            require(m.service==1200-i,"maintenance stalled");
            if(i==407)reload("during service");
        }
        require(m.store.fe==fe-120000,"service energy");
        reload("after service");
        recovered(originalId);
        log("PASSED · Falcon first stage F · service 1200 ticks · 120000 FE");
    }
}
