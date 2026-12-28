package ar.orbital;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Rodaje de la visita en el mundo desechable. Cada entrega pasa por el constructor de campaña. */
final class IssFilm implements Studio.Scene {
    // Las parcelas automáticas de Book crecen desde cero hacia el este.
    private static final BlockPos CORE=new BlockPos(-4096,128,0);
    private static final List<String> OPTIONAL=List.of("iss_radio","iss_lab","iss_cupula","muelle");
    private static final int[] ARRIVALS={0,13,18,23,25,27,29,31,33,35,37};
    private static final int[] CUTS={0,6,12,13,17,18,23,25,27,29,31,33,35,37,39,45,47,52,54,57,62,64,67,73,75,78,81,84,89};
    private record Cue(double time,Consumer<ServerPlayer> action){}
    private final List<Cue> actions=List.of(
        new Cue(45,p->pose(p,1.1,.09,4.45,16,3)),
        new Cue(47,this::openGate),
        new Cue(52,p->pose(p,-16,.03,-2,90,18)),
        new Cue(54,p->read(p,2,"circuito")),
        new Cue(57,p->pose(p,-32.75,.15,-.1,130,15)),
        new Cue(62,p->pose(p,-16.5,.12,-19.85,93,18)),
        // Accionar el pie de la segunda litera desde el pasillo lateral. De frente
        // la mochila quedaba justo entre el objetivo y la litera que se recarga.
        new Cue(67,p->pose(p,-18.7,.03,14.95,-139,27)),
        new Cue(69,this::bunk),
        new Cue(73,p->pose(p,16,.04,-2,90,18)),
        new Cue(75,p->read(p,5,"ver_eva")),
        new Cue(78,this::exit),
        new Cue(79.5,this::hold),
        new Cue(84,this::returnInside),
        new Cue(89,this::finish)
    );
    private String team;
    private CompoundTag data;
    private GameType previousMode;
    private ListTag inventory;
    private boolean flying;
    private int selected;
    private int deliveries=1,nextAction,phase=-1,settle,exteriorTick=-1;
    private volatile BlockPos[] sentinels;
    private volatile CompoundTag reading;
    private volatile BlockState[][] phases;
    private PanelScreen screen;
    private CompoundTag displayed;

    @Override public String name(){return "iss";}
    @Override public int seconds(){return 92;}

    @Override public void start(MinecraftServer server,ServerPlayer p){
        var book=Book.get(server);
        team=StationVisit.key(p);
        if(book.teams.contains(team))throw new IllegalStateException("ISS de visita ya ocupada");
        for(String key:book.teams.getAllKeys()){
            if(Math.abs(Book.iss(book.teams.getCompound(key)).getX()-CORE.getX())<1024)
                throw new IllegalStateException("La parcela orbital de rodaje está ocupada");
        }
        var orbit=server.getLevel(Orbital.ORBIT);
        if(orbit==null)throw new IllegalStateException("Falta la dimensión orbital");
        data=book.read(team);
        data.putInt("x",CORE.getX());
        data.putBoolean("visit",true);
        data.putBoolean("demo",true);
        deliver(orbit,0);
        if(p.isPassenger())p.stopRiding();
        p.getPersistentData().put(StationVisit.VISIT,new CompoundTag());
        previousMode=p.gameMode.getGameModeForPlayer();
        flying=p.getAbilities().flying;
        selected=p.getInventory().selected;
        inventory=p.getInventory().save(new ListTag());
        p.getInventory().clearContent();
        p.getInventory().selected=0;
        for(String key:Plans.suits){
            var piece=(Gear)Orbital.item(key);
            var stack=new ItemStack(piece);
            if(piece.getEquipmentSlot()==EquipmentSlot.CHEST){
                var n=stack.getOrCreateTag();
                n.putInt("o2",1060);n.putInt("fe",piece.energyCapacity());
                n.putInt("filter",Gear.FILTER_SECONDS);n.putBoolean("used",true);
            }
            p.setItemSlot(piece.getEquipmentSlot(),stack);
        }
        p.getInventory().setItem(5,new ItemStack(Orbital.item("ancla_eva")));
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().flying=false;
        p.onUpdateAbilities();
        p.setShiftKeyDown(false);
        pose(p,0,.04,-2.35,108,19);
        p.inventoryMenu.broadcastChanges();
    }

    private void deliver(ServerLevel orbit,int index){
        String key=index<Book.station.size()?Book.station.get(index):OPTIONAL.get(index-Book.station.size());
        if(!Habitat.addISS(orbit,data,key,team))
            throw new IllegalStateException("ISS · entrega "+key+" bloqueada en "+data.getString("obstruction"));
        data.putInt("visitDeliveries",index+1);
        if(key.equals("iss_energia")){
            sentinels=new BlockPos[]{CORE.offset(-53,10,-35),CORE.offset(53,10,-35),
                CORE.offset(-53,10,29),CORE.offset(53,10,29)};
        }else{
            int i=data.getInt("rooms")-1;
            var o=OrbitalStation.center(data,i);
            sentinels=new BlockPos[]{o.below(),o.above(5),i==0?OrbitalStation.station(data,0):OrbitalStation.gate(data,i)};
        }
        if(key.equals("iss_radio")){
            // Mismo enlace de demostración que la visita libre.
            data.putInt("repetidor",3);data.putInt("satFE",660000);
            data.putBoolean("signal",true);data.putBoolean("radio",true);
        }
        if(index+1==ARRIVALS.length){
            if(!Book.station(data)||data.getInt("rooms")!=10||data.getInt("beds")!=8)
                throw new IllegalStateException("ISS incompleta");
            for(int i=0;i<10;i++)if(!OrbitalStation.sealed(orbit,data,i))
                throw new IllegalStateException("ISS · módulo sin presión "+i);
        }
        Book.get(orbit.getServer()).setDirty();
        System.out.println("ISS FILM +"+ARRIVALS[index]+" s · "+key+" · módulos "+data.getInt("rooms"));
    }

    private static void pose(ServerPlayer p,double x,double y,double z,float yaw,float pitch){
        var orbit=p.server.getLevel(Orbital.ORBIT);
        p.teleportTo(orbit,CORE.getX()+.5+x,CORE.getY()+y,CORE.getZ()+.5+z,yaw,pitch);
        p.setYHeadRot(yaw);p.setYBodyRot(yaw);
        Microgravity.stop(p);
    }
    private static void use(ServerPlayer p,BlockPos pos){
        var hit=StayCheck.target(p,pos);
        if(hit==null||!p.gameMode.useItemOn(p,p.serverLevel(),p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction())
            throw new IllegalStateException("ISS · no se pudo accionar "+pos+" desde "+p.position());
        p.swing(InteractionHand.MAIN_HAND,true);
    }

    // Registrar los seis pasos reales en el servidor. El vídeo puede correr más rápido o más
    // lento que sus ticks. La copia de cliente conserva los 3 ticks de cada paso de corredera.
    private void openGate(ServerPlayer p){
        var gate=OrbitalStation.gate(data,1);
        var orbit=p.serverLevel();
        if(!Bulkhead.closed(orbit,gate,Direction.SOUTH))throw new IllegalStateException("Mamparo inicial abierto");
        var steps=new BlockState[6][15];
        use(p,gate.above());
        for(int i=0;i<steps.length;i++){
            if(i!=0)Bulkhead.advance(orbit,gate);
            for(int n=0;n<15;n++)steps[i][n]=orbit.getBlockState(gate.offset(n%5-2,n/5,0));
        }
        if(!Bulkhead.open(orbit,gate,Direction.SOUTH))throw new IllegalStateException("ISS · mamparo trabado");
        phases=steps;
        System.out.println("ISS FILM · compuerta sur abierta desde el núcleo");
    }
    private boolean replay(Studio s,double t){
        var gate=CORE.south(8);
        var level=s.mc.level;
        int step=Math.min(5,(int)Math.floor((t-47)*20/3+1e-6));
        if(phase<0&&(phases==null||!Bulkhead.open(level,gate,Direction.SOUTH)))return false;
        if(phase!=step){
            for(int n=0;n<15;n++)level.setBlock(gate.offset(n%5-2,n/5,0),phases[step][n],
                Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_IMMEDIATE);
            phase=step;settle=2;
        }
        if(settle>0){settle--;return false;}
        return true;
    }

    private void read(ServerPlayer p,int room,String action){
        var pos=OrbitalStation.station(data,room);
        if(!(p.serverLevel().getBlockEntity(pos) instanceof Machine m)||!m.allowed(p)||!p.canReach(pos,0))
            throw new IllegalStateException("Consola fuera de alcance "+pos);
        m.refresh(p);m.press(p,action);
        if(m.display.length<6||m.status.isBlank())throw new IllegalStateException("Falta telemetría de "+m.kind());
        // Usar el mismo estado de la red orbital que recibe la pantalla del jugador.
        reading=m.getUpdateTag().copy();
        System.out.println("ISS FILM · "+m.kind()+" · "+m.status);
    }
    private void panel(Studio s,BlockPos pos){
        if(displayed!=reading){
            var mc=s.mc;
            var m=new Machine(pos,mc.level.getBlockState(pos));
            m.load(reading);m.setLevel(mc.level);
            var inv=mc.player.getInventory();
            screen=new PanelScreen(new Panel(1,inv,m),inv,m.getDisplayName());
            screen.init(mc,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());
            displayed=reading;
        }
        s.panel(screen);
    }

    private void bunk(ServerPlayer p){
        // Mayús + clic recarga sin abrir la pantalla de sueño ni cambiar la hora del mundo.
        var chest=p.getItemBySlot(EquipmentSlot.CHEST).getOrCreateTag();
        int before=chest.getInt("o2");
        p.setShiftKeyDown(true);
        try{use(p,OrbitalStation.center(data,3).offset(-1,0,-3));}
        finally{p.setShiftKeyDown(false);}
        if(chest.getInt("o2")<=before)throw new IllegalStateException("ISS · litera sin recarga");
        System.out.println("ISS FILM · litera O2 "+before+" → "+chest.getInt("o2"));
    }
    private void exit(ServerPlayer p){
        var door=OrbitalStation.center(data,5).east(5);
        pose(p,20,.02,0,-90,0);
        use(p,door);
        if(!p.blockPosition().equals(door.east()))throw new IllegalStateException("ISS · salida EVA bloqueada");
        Gear.tick(p);
    }
    private void hold(ServerPlayer p){
        var rail=OrbitalStation.center(data,5).offset(8,2,0);
        use(p,rail);
        Gear.tick(p);
        if(p.getPersistentData().getLong("moAnchor")!=rail.asLong()||p.getPersistentData().getLong("moGrip")!=rail.asLong())
            throw new IllegalStateException("ISS · cable EVA sin fijar");
        p.teleportTo(p.serverLevel(),p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());
        System.out.println("ISS FILM · EVA sujeto al pasamanos "+rail);
    }
    private void returnInside(ServerPlayer p){
        var door=OrbitalStation.center(data,5).east(5);
        use(p,door.above());
        if(!p.blockPosition().equals(door.west())||p.getPersistentData().contains("moAnchor"))
            throw new IllegalStateException("ISS · reingreso EVA incompleto");
        pose(p,2.4,.34,34.2,26,23);
    }
    private void finish(ServerPlayer p){
        Microgravity.release(p);
        p.getPersistentData().remove(StationVisit.VISIT);
        p.getInventory().load(inventory);p.getInventory().selected=selected;
        p.setGameMode(previousMode);p.getAbilities().flying=flying;
        p.onUpdateAbilities();p.inventoryMenu.broadcastChanges();
        System.out.println("ISS FILM · visita completada");
    }

    // Coordenadas locales en bloques. El origen coincide con el centro de la guía de piso.
    private static void view(Studio s,double x,double y,double z,double tx,double ty,double tz){
        double ox=CORE.getX()+.5,oy=CORE.getY(),oz=CORE.getZ()+.5;
        s.view(ox+x,oy+y,oz+z,ox+tx,oy+ty,oz+tz);
    }
    private static double smooth(double t){
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }
    @Override public boolean shot(Studio s,double t,float partial){
        if(s.mc.level==null||s.mc.level.dimension()!=Orbital.ORBIT)return false;
        if(deliveries<ARRIVALS.length&&t>=ARRIVALS[deliveries]){
            int i=deliveries++;
            s.command(p->deliver(p.serverLevel(),i));
            return false;
        }
        if(nextAction<actions.size()&&t>=actions.get(nextAction).time){
            s.command(actions.get(nextAction++).action);
            return false;
        }
        if(sentinels==null)return false;
        for(var pos:sentinels)if(!s.mc.level.hasChunk(pos.getX()>>4,pos.getZ()>>4)||s.mc.level.isEmptyBlock(pos))return false;
        int cut=0;
        for(int second:CUTS)if(t>=second)cut=second;
        int fov=cut==84?68:54;
        if(s.mc.options.fov().get()!=fov)s.mc.options.fov().set(fov);
        s.cut(cut);
        if(t<6){
            double a=-.53+.84*t/6,r=25-t*.6;
            view(s,r*Math.sin(a),6+t*.95,-r*Math.cos(a),0,2.6,.6);
        }else if(t<12){
            double q=(t-6)/6;
            view(s,2.4-2.9*q,3.12-1.5*q,3.25-1.95*q,-.88,1.22,-2.48);
        }else if(t<17){
            double q=(t-12)/5;
            view(s,27+5*q,14+5*q,-2+14*q,0,2.3,6+3*q);
        }else if(t<23){
            double q=(t-17)/6;
            view(s,7-14*q,77-5*q,58+3*q,0,6,-1);
        }else if(t<31){
            // Desde el sur y por debajo de los radiadores se ven los dos dormitorios
            // y las dos conexiones laterales, incluso en la etapa de energía ya montada.
            double q=(t-23)/8;
            view(s,5-8*q,-29-11*q,40-5*q,-2+2*q,1,8);
        }else if(t<35){
            // Pasada por el flanco oeste. La antena queda a la izquierda del laboratorio.
            double q=(t-31)/4;
            view(s,-39+11*q,-7+6*q,-44-2*q,-22,4,-6);
        }else if(t<39){
            double q=(t-35)/4;
            // El extremo sur de la cúpula y la grúa del muelle deben quedar
            // simultáneamente a la vista por encima del rótulo inferior.
            view(s,-4+3*q,-90-3*q,22-2*q,-3.58+3*q,1,3);
        }else if(t<45){
            double q=(t-39)/6;
            view(s,5+19*q,59-12*q,-80-6*q,0,6,-1);
        }else if(t<47){
            double q=(t-45)/2;
            view(s,-2.62+1.42*q,2.39-.46*q,.22+1.36*q,.38,1.46,6.4);
        }else if(t<52){
            double q=smooth((t-47.79)/4.21),z=4.64+9.97*q;
            view(s,0,1.65+.4*q,z,0,1.4-.94*q,z+8);
            if(!replay(s,t))return false;
        }else if(t<57){
            double q=Math.min(1,(t-52)/2);
            view(s,-15.4-1.2*q,2.48-.72*q,2.06-1.1*q,-18,1.03,-2);
            if(t>=54)panel(s,CORE.offset(-19,0,-2));
        }else if(t<62){
            double q=(t-57)/5;
            // Travelling desde el sur, con el operario a la derecha del banco.
            view(s,-32.2-1.4*q,2.93-.95*q,3.8-.95*q,-34.2,1.2,-1.35);
        }else if(t<64){
            double q=(t-62)/2;
            // El dipolo de radio sobresale del revestimiento sobre su montante.
            view(s,-16.65-1.25*q,10.08-.36*q,-18.5+.07*q,-18,8.85,-16);
        }else if(t<67){
            double q=(t-64)/3;
            view(s,-15.2-1.71*q,2.26-.59*q,-15.08-.92*q,-17.95,1.05,-19.8);
        }else if(t<73){
            double q=(t-67)/6;
            view(s,-14.8-1.1*q,3.68-.31*q,18.98-.93*q,-16.45,.92,13.1);
        }else if(t<78){
            double q=Math.min(1,(t-73)/2);
            view(s,16.5-1.22*q,1.89+.4*q,2.32-.76*q,14,1.04,-2);
            if(t>=75)panel(s,CORE.offset(13,0,-2));
        }else if(t<81){
            if(exteriorTick<0)exteriorTick=s.mc.player.tickCount;
            double q=(t-78)/3;
            view(s,26.65-2.1*q,2.14-.9*q,-5.03+1.8*q,22.33,1.47,0);
        }else if(t<84){
            s.player(CameraType.FIRST_PERSON,true);
            // La lectura del traje se publica una vez por segundo, incluso en la previa de 2 fps.
            if(s.mc.player.tickCount-exteriorTick<24)return false;
        }else if(t<89){
            double q=(t-84)/5;
            // Eje del disco terrestre en SpaceSky. La panorámica acaba entre piso y ventanal.
            view(s,1.6-1.65*q,2.5-.86*q,30.16+2.76*q,-1.3-1.6*q,-.29-.7*q,37);
        }else{
            double q=(t-89)/3;
            view(s,-3+6*q,94+11*q,26+2*q,0,6,2.5);
        }
        return true;
    }
}
