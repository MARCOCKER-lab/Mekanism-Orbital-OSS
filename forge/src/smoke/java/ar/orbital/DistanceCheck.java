package ar.orbital;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Continuación de LunarCheck en el mundo descartable de CampaignCheck.
 * El escritorio y el operador están sobre la misma circunferencia de radio 100.
 * Se acelera el montaje. Cada tick de cuenta, vuelo y revisión pasa por Launch. */
final class DistanceCheck {
    private final ServerPlayer player;
    private final ServerLevel earth;
    private final Machine pad,desk;
    private final CompoundTag data;
    private final Vec3 observer;
    private final Set<UUID> ids=new HashSet<>();
    private String mission="radio";

    static void run(ServerPlayer p,Machine pad){
        new DistanceCheck(p,pad).campaign();
    }
    private DistanceCheck(ServerPlayer p,Machine pad){
        player=p;this.pad=pad;earth=p.server.overworld();data=Book.data(pad);
        expect(p.server.isSameThread()&&p.server.isSingleplayer()&&p.server.getPlayerCount()==1
            &&p.serverLevel()==earth&&!p.isCreative()&&!p.isPassenger()&&pad.getLevel()==earth
            &&!pad.state.getBoolean("compact")&&pad.state.getBoolean("soloB")&&pad.state.getBoolean("first")
            &&pad.service==1200&&data.getBoolean("camp")&&pad.team.equals(Worlds.team(p)),"campaña previa");
        BlockPos axis=Frames.axis(pad),target=axis.east(100);
        var old=Frequencies.peer(pad,1);
        earth.getChunkAt(target);
        expect(old!=null&&old.getBlockPos().equals(axis.offset(0,1,6))&&earth.isEmptyBlock(target)
            &&earth.isEmptyBlock(target.above())&&earth.removeBlock(old.getBlockPos(),false),"traslado de la consola");
        for(int x=-1;x<=1;x++)for(int z=-1;z<=3;z++)
            earth.setBlock(target.offset(x,-1,z),Blocks.GRAY_CONCRETE.defaultBlockState(),2);
        Habitat.place(earth,target,"escritorio",pad.team);
        desk=(Machine)earth.getBlockEntity(target);
        desk.claim(player);desk.store.fe=old.store.fe;
        Volumes.install(desk.kind(),earth,target,desk.getBlockState());
        var issue=Frequencies.sync(desk,player,pad.state.getInt("frequency"));
        expect(issue.isEmpty()&&Frequencies.peer(desk,0)==pad&&Frequencies.peer(pad,1)==desk
            &&Frequencies.ready(pad).isEmpty()&&axis.distSqr(desk.getBlockPos())==10000,"sincronización · "+issue);
        Frequencies.tick(desk);
        // Dos bloques frente a la pantalla, con un pequeño ajuste en X para mantener el radio exacto.
        observer=Vec3.atBottomCenterOf(axis).add(Math.sqrt(10000-4),0,2);
    }
    private void expect(boolean ok,String message){
        if(!ok)throw new IllegalStateException("ORBITAL REMOTE ["+mission+"] "+message+" · "+pad.status);
    }
    private void campaign(){
        var helmet=player.getItemBySlot(EquipmentSlot.HEAD);
        player.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
        try{
            expect(!Gear.suit(player)&&!Airlock.ready(player),"el operador conserva un traje completo");
            fly("repetidor",12000);
            fly("l01",12000);
            fly("luna",96000);
            fly("red_lunar",26000);
        }finally{player.setItemSlot(EquipmentSlot.HEAD,helmet);}
        expect(ids.size()==8&&pad.state.getInt("f")==27&&pad.state.getInt("b")==3&&data.getInt("ch4")==96000
            &&data.getInt("lox")==96000&&data.getString("cargo").equals("red_lunar"),"saldo final de campaña");
        System.out.println("ORBITAL REMOTE CHECK PASSED radius=100 desk=100 missions=4 countdown=600 flight=3000"
            +" pilot=ground suit=false abort=true duplicate=blocked l01=deployed F=27 B=3");
    }
    private void stationary(){
        expect(player.serverLevel()==earth&&player.position().distanceToSqr(observer)<1e-12
            &&Math.abs(player.position().distanceToSqr(Vec3.atBottomCenterOf(Frames.axis(pad)))-10000)<1e-7
            &&!player.isPassenger()&&!pad.state.hasUUID("boarding")&&!player.getPersistentData().contains("moRide")
            &&!player.getPersistentData().contains("moFlight")&&!data.hasUUID("flight_luna_craft")
            &&player.isAlive()&&!player.isOnFire(),"el operador se movió o embarcó al contar "+pad.countdown+"/"+pad.flight);
    }
    private CompoundTag stock(){var n=new CompoundTag();pad.store.save(n);return n;}
    private void ticket(UUID id){
        LaunchTickets.tick(earth,data,pad.team);
        var flight=data.getCompound("remoteFlights").getCompound(id.toString());
        expect(flight.hasUUID("launch")&&id.equals(flight.getUUID("launch"))
            &&flight.getLong("pad")==pad.getBlockPos().asLong()&&flight.getLong("axis")==Frames.axis(pad).asLong()
            &&flight.getLong("desk")==desk.getBlockPos().asLong()
            &&pad.state.getLong("remoteDesk")==desk.getBlockPos().asLong(),"se perdió el registro del vuelo");
    }
    private void closed(){
        expect(!pad.state.contains("remoteDesk")&&data.getCompound("remoteFlights").isEmpty(),
            "se siguen renovando sectores después de terminar la misión");
    }
    private void empty(){
        var s=pad.store;
        expect(s.fe==0&&Arrays.stream(s.fluid).allMatch(n->n==0)&&Arrays.stream(s.gas).allMatch(n->n==0),
            "sobrante de energía, gases o líquidos");
        for(int i=0;i<s.inventory.getSlots();i++)expect(s.inventory.getStackInSlot(i).isEmpty(),"residuo en "+i);
    }
    private void load(Map<String,Integer> parts){
        int slot=0;
        for(var part:parts.entrySet()){
            var stack=new ItemStack(Orbital.item(part.getKey()),part.getValue());
            expect(!stack.isEmpty()&&pad.store.io.insertItem(slot++,stack,false).isEmpty(),"insumo "+part.getKey());
        }
    }
    private void assemble(String plan){
        empty();
        expect(pad.service==1200&&pad.vehicle.isEmpty()&&pad.flight==0&&pad.countdown==0,"revisión pendiente");
        pad.store.fe=pad.service*100;
        for(int i=0;i<1200;i++)Launch.maintain(pad);
        expect(pad.service==0&&pad.store.fe==0,"revisión sin terminar");
        var job=Plans.get("controlador",plan);
        load(job.needs());
        var why=pad.begin(job,player);
        expect(why.isEmpty()&&pad.work==job.ticks(),"no se pudo montar "+plan+" · "+why);
        pad.store.fe=job.ticks()*job.cost();
        expect(pad.consume((job.ticks()-1)*job.cost()),"energía del montaje");
        pad.progress=job.ticks()-1;
        Machine.tick(earth,pad.getBlockPos(),pad.getBlockState(),pad);
        expect(pad.work==0&&pad.vehicle.equals(plan),"montaje interrumpido");
        empty();
    }
    private void refuse(String key,String reason){
        var before=stock();
        var why=Launch.remote(pad,desk,player,key);
        expect(!why.isEmpty()&&pad.countdown==0&&pad.flight==0&&!player.isPassenger()&&before.equals(stock()),
            "orden admitida o cobrada · "+reason);
    }
    private void access(){
        expect(player.distanceToSqr(Vec3.atCenterOf(desk.getBlockPos()))>64,"posición inicial del operador");
        refuse(mission,"fuera del alcance del escritorio");
        player.teleportTo(earth,observer.x,observer.y,observer.z,180,4);
        stationary();
        expect(earth.noCollision(player)&&player.distanceToSqr(Vec3.atCenterOf(desk.getBlockPos()))<=9,
            "acceso al escritorio");
        var board=earth.getScoreboard();
        var name=player.getScoreboardName();
        var previous=board.getPlayersTeam(name);
        var foreign=board.addPlayerTeam("orb_dist_check");
        try{
            board.addPlayerToTeam(name,foreign);
            expect(!Worlds.team(player).equals(pad.team),"no cambió el equipo del operador");
            refuse(mission,"equipo ajeno");
        }finally{
            board.removePlayerTeam(foreign);
            if(previous!=null)board.addPlayerToTeam(name,previous);
        }
        int channel=desk.state.getInt("frequency");
        desk.state.putInt("frequency",channel==1?2:1);
        try{refuse(mission,"frecuencias distintas");}
        finally{desk.state.putInt("frequency",channel);}
    }
    private void start(CompoundTag before,boolean abort){
        var why=Launch.remoteCheck(pad,player,mission);
        expect(why.isEmpty(),"prevuelo · "+why);
        // Abrir una sesión de servidor por cuenta sin mostrar una pantalla en el cliente.
        var previous=player.containerMenu;
        expect(previous==player.inventoryMenu,"hay otra interfaz abierta");
        player.containerMenu=new Panel(200+ids.size(),player.getInventory(),desk);
        try{
            expect(player.containerMenu.stillValid(player),"panel del escritorio fuera de alcance");
            desk.press(player,"remote/launch/"+mission);
            expect(pad.countdown==0&&pad.flight==0&&before.equals(stock()),"orden sin prevuelo de esta sesión");
            desk.press(player,"remote/check/"+mission);
            desk.press(player,"remote/launch/"+mission);
            expect(pad.countdown==600&&pad.flight==0&&pad.mission.equals(mission)&&pad.pilot()==player
                &&before.equals(stock())&&pad.state.hasUUID("launch"),"orden desde el escritorio · "+desk.status);
            stationary();
            var id=pad.state.getUUID("launch");
            expect(ids.add(id),"identificador reutilizado");
            ticket(id);
            if(abort){
                for(int i=0;i<20;i++){Launch.tick(pad);stationary();}
                expect(pad.countdown==580,"cuenta previa a la cancelación");
                desk.press(player,"remote/abortar");
                expect(pad.countdown==0&&pad.flight==0&&before.equals(stock())&&!data.getBoolean("receipt_"+id),
                    "cancelación por escritorio · "+desk.status);
                closed();
                stationary();
            }
        }finally{player.containerMenu=previous;}
    }
    private void countdown(CompoundTag before){
        start(before,true);
        start(before,false);
        var id=pad.state.getUUID("launch");
        for(int left=599;left>=0;left--){
            Launch.tick(pad);
            if(left==300){
                pad.load(pad.saveWithoutMetadata().copy());
                ticket(id);
                expect(!Launch.remote(pad,desk,player,mission).isEmpty(),"doble orden durante la cuenta");
            }
            stationary();
            expect(pad.countdown==left&&id.equals(pad.state.getUUID("launch")),"cuenta interrumpida en T-"+left);
            if(left>0)expect(pad.flight==0&&(left%20!=0&&left!=1||before.equals(stock())),"cobro en T-"+left);
        }
        expect(pad.flight==1&&!Launch.remote(pad,desk,player,mission).isEmpty()&&pad.flight==1
            &&id.equals(pad.state.getUUID("launch")),"encendido o doble lanzamiento");
        empty();
    }
    private UUID relay(){
        var moon=player.server.getLevel(Orbital.MOON);
        expect(moon!=null&&data.getBoolean("l01")&&data.hasUUID("probe_l01"),"falta el registro de L-01");
        var id=data.getUUID("probe_l01");
        var at=Habitat.landingSite(moon,data.getInt("x")).offset(22,84,28);
        // El servidor integrado todavía no avanzó un tick. Como para RV-01, dejar
        // que se incorpore el sector al índice de entidades sin adelantar la misión.
        Worlds.track(moon,at);moon.getChunkAt(at);
        var source=moon.getChunkSource();
        long deadline=System.nanoTime()+5_000_000_000L;
        while(moon.getEntity(id)==null&&System.nanoTime()<deadline)
            if(!source.pollTask())java.util.concurrent.locks.LockSupport.parkNanos(100_000L);
        var satellites=moon.getEntitiesOfClass(Craft.class,new AABB(at).inflate(2),
            c->c.team.equals(pad.team)&&c.type().equals("orb_l01"));
        expect(satellites.size()==1&&moon.getEntity(id)==satellites.get(0)&&satellites.get(0).isAlive()
            &&satellites.get(0).isNoGravity()&&satellites.get(0).noPhysics,"L-01 ausente o duplicado en la Luna");
        return id;
    }
    private void rejectSecondRelay(CompoundTag ready){
        var id=relay();
        var recovered=pad.saveWithoutMetadata().copy();
        // Repetir el prevuelo con el Falcon ya equipado y abastecido. Así el único
        // motivo de rechazo es el satélite activo y no la revisión de la etapa.
        try{
            pad.load(ready);
            expect(Launch.remoteCheck(pad,player,"l01").contains("L-01"),"prevuelo de un segundo repetidor lunar");
            refuse("l01","L-01 en órbita");
            expect(id.equals(relay()),"se sustituyó el repetidor lunar");
            closed();
            stationary();
        }finally{pad.load(recovered);}
    }
    private void fly(String key,int fuel){
        mission=key;
        boolean relay=key.equals("l01"),falcon=key.equals("repetidor")||relay,lunar=key.equals("luna");
        if(relay)expect(!data.getBoolean("l01")&&!data.hasUUID("probe_l01"),"L-01 ya estaba desplegado");
        String stage=falcon?"f":"b";
        int uses=pad.state.getInt(stage),repeaters=data.getInt("repetidor");
        var serial=pad.state.getUUID(stage+"ID");
        assemble(falcon?"revuelo_carga":"reposicion_a");
        var payload=lunar?Map.of("filtro",1):falcon?Map.of(key,1):Map.of("red_lunar",1,"palet",1);
        expect(Launch.fuel(pad,key)*1000==fuel&&Launch.manifest(key,data).equals(payload),"presupuesto de carga");
        load(payload);
        pad.store.fluid[0]=4000;pad.store.fluid[1]=pad.store.fluid[falcon?3:2]=fuel;
        pad.store.gas[0]=lunar?6000:0;pad.store.fe=60000;
        if(key.equals("repetidor"))access();
        refuse("crew","tripulación por radio");
        if(lunar)expect(!Launch.check(pad,player,key).isEmpty(),"el operador remoto puede embarcar en forma local");
        pad.store.fe--;
        expect(!Launch.remoteCheck(pad,player,key).isEmpty(),"prevuelo sin energía");
        refuse(key,"faltó 1 FE");pad.store.fe++;
        var ready=relay?pad.saveWithoutMetadata().copy():null;
        countdown(stock());
        var id=pad.state.getUUID("launch");
        for(int tick=1;tick<=3000;tick++){
            if(tick==1000){
                pad.load(pad.saveWithoutMetadata().copy());
                ticket(id);
            }
            Launch.tick(pad);
            stationary();
            expect(pad.flight==(tick==3000?0:tick+1),"vuelo interrumpido en "+tick);
            if(tick==1800){
                if(relay)expect(data.getBoolean("l01")&&data.hasUUID("probe_l01")&&data.getInt("repetidor")==repeaters,
                    "L-01 sin servicio o contabilizado como repetidor terrestre");
                else if(falcon)expect(data.getInt("repetidor")==repeaters+1,"repetidor sin servicio");
                else if(!lunar)expect(data.getString("cargo").equals(key),"bodega lunar vacía");
                expect(data.getBoolean("receipt_"+id)&&pad.state.getBoolean("delivered"),"falta recibo");
                var delivered=data.copy();
                expect(Worlds.deliver(pad)&&delivered.equals(data),"entrega duplicada");
            }
        }
        expect(pad.mission.isEmpty()&&pad.vehicle.isEmpty()&&pad.countdown==0&&pad.service>0
            &&pad.state.getBoolean(falcon?"first":"soloB")&&!pad.state.getBoolean("away")&&!data.hasUUID("directLaunch")
            &&serial.equals(pad.state.getUUID(stage+"ID"))&&pad.state.getInt(stage)==uses+1,"recuperación de "+stage);
        closed();
        empty();
        if(relay)rejectSecondRelay(ready);
        System.out.println("ORBITAL REMOTE "+key+" distance=100 fuel="+fuel+" uses="+pad.state.getInt(stage));
    }
}
