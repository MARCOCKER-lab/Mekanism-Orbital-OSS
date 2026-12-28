package ar.orbital;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.common.ForgeMod;

/** Sólo para el mundo de prueba aislado, con los chunks de Demo.station ya recibidos. */
final class StayCheck {
    private static final List<String> ROOMS=List.of("iss_centro","iss_nodo","iss_reciclaje",
        "iss_habitat","iss_habitat","iss_esclusa","iss_radio","iss_lab","iss_cupula","muelle");
    private final ServerPlayer p;
    private final ServerLevel level;
    private final CompoundTag team;
    private final BlockPos origin;
    private final List<String> faults=new ArrayList<>();
    private final Set<String> models=new HashSet<>();
    private final Set<Integer> visited=new HashSet<>();
    private final Set<BlockPos> rails=new HashSet<>();
    private int windows,clicks,panels,holds,steps,gates,lockers,seats,bunks,exits,transits,anchors,lights,readouts;

    private StayCheck(ServerPlayer p,CompoundTag team){
        this.p=p;this.team=team;level=p.serverLevel();origin=Book.iss(team);
    }

    // Las capturas esperan ticks normales de servidor para registrar la transición.
    static void gateShot(ServerPlayer p,CompoundTag t,boolean open){
        var c=new StayCheck(p,t);var gate=OrbitalStation.gate(t,1);var dir=OrbitalStation.direction(t,1);
        var start=p.blockPosition();float yaw=p.getYRot(),pitch=p.getXRot(),head=p.getYHeadRot();
        if(open?Bulkhead.open(c.level,gate,dir):Bulkhead.closed(c.level,gate,dir))return;
        if(!open)c.walk(gate.relative(dir.getOpposite()));
        boolean clicked=c.click(open?gate.above():gate.relative(dir.getClockWise(),2).above());
        if(!open)c.walk(start);
        p.setYRot(yaw);p.setXRot(pitch);p.setYHeadRot(head);
        System.out.println("ISS SHOT gate open="+open+" click="+clicked);
    }
    static void sleepShot(ServerPlayer p,CompoundTag t,boolean sleep){
        if(sleep&&!p.isSleeping()){
            p.setShiftKeyDown(false);p.getAbilities().flying=false;p.onUpdateAbilities();
            new StayCheck(p,t).click(OrbitalStation.station(t,3));
        }else if(!sleep&&p.isSleeping())p.stopSleepInBed(true,true);
        System.out.println("ISS SHOT sleep requested="+sleep+" active="+p.isSleeping()+" pos="+p.blockPosition());
    }

    static void run(ServerPlayer p,CompoundTag t){
        if(p.level().dimension()!=Orbital.ORBIT||!OrbitalStation.modern(t)||OrbitalStation.roomAt(t,p.blockPosition())!=0
            ||p.isPassenger()||p.containerMenu!=p.inventoryMenu||!p.server.isSameThread())
            throw new IllegalStateException("ISS STAY requiere un jugador en el centro de la ISS y el hilo de servidor");
        var check=new StayCheck(p,t);
        var mode=p.gameMode.getGameModeForPlayer();var start=p.position();var v=p.getDeltaMovement();
        float yaw=p.getYRot(),headYaw=p.getYHeadRot(),pitch=p.getXRot();
        boolean shift=p.isShiftKeyDown();
        var abilities=new CompoundTag();p.getAbilities().addSaveData(abilities);
        int selected=p.getInventory().selected;
        var data=p.getPersistentData();var saved=data.copy();
        try{
            p.setGameMode(GameType.SURVIVAL);p.setShiftKeyDown(false);
            data.remove("moGrip");data.remove("moAnchor");data.remove("moWallAnchor");data.remove("moOutside");
            Microgravity.clearDrift(p);
            p.setDeltaMovement(Vec3.ZERO);
            Gear.tick(p);
            check.tour();
        }finally{
            if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
            for(String key:List.of("moGrip","moAnchor","moWallAnchor","moOutside","moOrbitMayFly","moOrbitalDrift")){
                if(saved.contains(key))data.put(key,saved.get(key).copy());else data.remove(key);
            }
            p.getInventory().selected=selected;p.setShiftKeyDown(shift);
            p.setGameMode(mode);p.getAbilities().loadSaveData(abilities);p.onUpdateAbilities();
            if(p.level()==check.level)p.teleportTo(check.level,start.x,start.y,start.z,yaw,pitch);
            Microgravity.sync(p,!p.getAbilities().flying&&!p.isSpectator());
            p.setYHeadRot(headYaw);p.setDeltaMovement(v);
        }
    }
    private void test(boolean pass,String operation,BlockPos pos){
        if(!pass){
            String problem=operation+" @ "+pos.toShortString();
            faults.add(problem);System.out.println("ISS STAY FAIL "+problem);
        }
    }
    private void tour(){
        int fuel=team.getInt("ch4"),oxygen=team.getInt("lox");
        test(team.getInt("rooms")==ROOMS.size()&&team.getInt("beds")==8,"manifiesto de estancia",origin);
        test(p.gameMode.isSurvival()&&Gear.eva(p),"supervivencia con EVA",origin);
        int empty=-1,anchor=-1;
        for(int slot=0;slot<9;slot++){
            var item=p.getInventory().getItem(slot);
            if(item.isEmpty()&&empty<0)empty=slot;
            if(item.is(Orbital.item("ancla_eva")))anchor=slot;
        }
        if(empty<0||anchor<0)throw new IllegalStateException("ISS STAY falta ancla o mano libre");
        // Comparar el clic con el ancla de la demo y con la mano vacía.
        p.getInventory().selected=anchor;
        var terminal=OrbitalStation.station(team,0);
        walk(origin.north(3));
        machine(terminal,"terminal_iss",false);
        walk(origin);
        p.getInventory().selected=empty;
        visit(0);
        test(visited.size()==ROOMS.size()&&gates==ROOMS.size()-1,"pasillos incompletos",origin);
        test(transits==2*gates,"faltan cruces de ida o de vuelta",origin);
        test(seats==0&&exits==2&&holds==4,"mobiliario y sujeciones EVA",origin);
        test(anchors==ROOMS.size()&&bunks==2*team.getInt("beds"),"anclajes o pruebas de cama incompletas",origin);
        test(readouts==5,"telemetría de las tres consolas y ambas recargas",origin);
        test(windows>0,"ninguna ventana lateral",origin);
        test(p.level()==level&&OrbitalStation.roomAt(team,p.blockPosition())==0&&!p.isPassenger()
            &&!team.getBoolean("travelling")&&team.getInt("ch4")==fuel&&team.getInt("lox")==oxygen,
            "regreso al centro sin iniciar viaje ni gastar lotes",origin);
        breach();
        String summary="rooms="+visited.size()+" gates="+gates+" steps="+steps+" windows="+windows+
            " models="+models.size()+" clicks="+clicks+" panels="+panels+" holds="+holds+
            " seats="+seats+" rails="+rails.size()+" bunks="+bunks+" lockers="+lockers+
            " transits="+transits+" exits="+exits+" wallAnchors="+anchors+" glowPanels="+lights+" readouts="+readouts;
        if(!faults.isEmpty())throw new IllegalStateException("ISS STAY "+summary+" "+faults);
        System.out.println("ORBITAL ISS STAY PASSED "+summary);
    }
    // Recorremos el árbol real de la estación sin saltar de cabina en cabina.
    private void visit(int i){
        if(!visited.add(i))throw new IllegalStateException("ISS STAY circuito en la planta "+i);
        var o=OrbitalStation.center(team,i);var type=OrbitalStation.type(team,i);
        int before=faults.size();
        test(ROOMS.get(i).equals(type)&&OrbitalStation.roomAt(team,p.blockPosition())==i,"módulo "+type,o);
        test(OrbitalStation.sealed(level,team,i)&&Worlds.air(p),"presión en "+type,o);
        windows(i,o);
        if(i==0)dragonDock();
        fittings(o,i);
        var main=OrbitalStation.station(team,i);
        // El frente del banco da al sur. Las cunas ocupan sus otros tres lados.
        if(i==0)walk(o.north(3));
        else if(type.equals("iss_radio"))walk(o.north(4));
        else if(type.equals("iss_lab"))walk(o.west(3));
        else walk(o.north(2));
        if(i==0||type.equals("iss_radio")){
            var expected=i==0?o.offset(-2,0,-3):o.offset(-3,0,-4);
            test(main.equals(expected),"puesto fuera de su pared",main);
            for(var q:List.of(main.north(),main.north().above(),main.below(),main.west().north().above())){
                var panel=level.getBlockState(q);
                test(panel.isCollisionShapeFullBlock(level,q)&&!panel.is(Orbital.block("cristal_mek")),
                    "puesto sin apoyo o sobre vidrio",q);
            }
            test(level.isEmptyBlock(main.east())&&level.isEmptyBlock(main.east().above()),"frente del puesto obstruido",main);
            test(level.getBlockState(main.west()).is(Orbital.block("orb_chasis"))&&
                level.getBlockState(main.west().above()).is(Orbital.block("orb_rack_datos")),"bastidor del puesto",main);
            rack(main.west().above(),i==0);
        }
        switch(type){
            case "iss_centro"->{machine(main,"terminal_iss",true);recharge(main,true);recharge(main,false);}
            case "iss_reciclaje"->machine(main,"reciclador",true);
            case "iss_habitat"->beds(o,main);
            case "iss_esclusa"->machine(main,"esclusa",true);
            case "iss_radio"->machine(main,"puesto_radio",true);
            case "iss_lab"->machine(main,"banco",true);
            default->test(main.equals(o.offset(-4,0,3)),"posición del rack de servicio",main);
        }
        walk(o);
        if(i==0||type.equals("iss_esclusa")){
            var door=i==0?OrbitalStation.eva(team):o.east(5);
            var axis=o.east(4);
            walk(axis);if(i==0)walk(axis.south(3));
            test(level.getBlockState(door).is(Orbital.block("puerta_estanca"))&&look(door)!=null,
                "acceso a EVA desde el interior",door);
            excursion(i,door);
            if(i==0)walk(axis.south(3));
            walk(axis);walk(o);
        }
        int z=i==0?5:4;
        if(type.equals("iss_cupula")){
            walk(o.south(4));walk(o.offset(-2,0,4));
            rack(o.offset(-4,1,4),false);
            walk(o.south(4));
        }else{
            walk(o.south(i==0?z-1:z));
            if(i==0)walk(o.offset(-2,0,z-1));
            rack(o.offset(1-z,1,z),i==0);
            walk(o.south(i==0?z-1:z));
            // La bahía de carga y la consola de diagnóstico de la esclusa son independientes.
            if(type.equals("iss_esclusa"))rack(o.offset(3,0,4),false);
        }
        // Acceso lateral desde el pasillo central. Un clic no debe atravesar otro mueble.
        boolean raised=type.equals("iss_habitat")||type.equals("iss_lab");
        var data=o.offset(-z,raised?1:0,z-1);
        if(raised)test(level.getBlockState(data.below()).is(Orbital.block("orb_chasis"))
            &&level.getBlockState(data).is(Orbital.block("orb_rack_datos")),"monitor de datos sin bancada",data);
        approach(o,data,i==0);
        var air=i==0?o.offset(5,0,-2):o.offset(4,0,2);
        approach(o,air,false);
        System.out.println("ISS STAY ROOM "+(i+1)+" "+type+" "+o.toShortString()+
            " errors="+(faults.size()-before));
        for(int child=1;child<team.getInt("rooms");child++)if(OrbitalStation.parent(team,child)==i){
            var next=OrbitalStation.center(team,child);
            doorway(child);
            glide(next);transits++;
            visit(child);
            glide(o);transits++;
        }
    }
    private void dragonDock(){
        var base=origin.north(4);
        test(team.getBoolean("dragon"),"Dragon no acoplada en la demo",base);
        for(int x=-1;x<=1;x++)for(int y=0;y<=2;y++){
            var at=base.offset(x,y,0);var plate=level.getBlockState(at);
            var material=Math.abs(x)==1&&y!=1?"orb_chasis":"orb_revestido";
            test(plate.is(Orbital.block(material))&&plate.isCollisionShapeFullBlock(level,at)&&visible(at),
                "mamparo de acople opaco de 3 × 3",at);
            for(int z=1;z<=3;z++)test(level.isEmptyBlock(at.south(z)),"pasillo de Dragon ocupado",at.south(z));
        }
        for(int x=-1;x<=1;x++){
            var body=p.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(base.offset(x,0,1)));
            test(level.noCollision(p,body.expandTowards(0,0,2)),"colisión en acceso a Dragon",base.east(x));
        }
    }
    private static boolean ceiling(String kind,int x,int z){
        int ax=Math.abs(x),az=Math.abs(z);
        return switch(kind){
            case "iss_centro"->(ax==3||ax==4)&&(az==2||az==3);
            case "iss_nodo"->(ax==3||ax==4)&&(z==-1||z==0);
            case "iss_cupula"->ax==4&&az<=1||az==4&&ax<=1;
            case "iss_habitat"->(ax==2||ax==3)&&(z==-2||z==-1);
            default->(ax==2||ax==3)&&(z==-1||z==0);
        };
    }
    private void fittings(BlockPos o,int i){
        int walls=0,heads=0,feet=0,lit=0;
        var anchor=OrbitalStation.anchor(team,i);
        var panel=Block.byItem(Orbital.item("luz"));
        if(panel==Blocks.AIR)throw new IllegalStateException("ISS STAY falta el panel blanco de Mekanism Additions");
        for(var q:BlockPos.betweenClosed(o.offset(-8,-1,-8),o.offset(9,5,8))){
            var state=level.getBlockState(q);
            if(state.is(Orbital.block("orb_tobera_luz"))||state.is(Orbital.block("orb_techo_luz"))||state.is(Orbital.block("luz_cabina")))
                test(false,"luminaria antigua en la ISS",q);
            if(state.is(panel)){
                var support=level.getBlockState(q.above());
                test(q.getY()==o.getY()+4&&ceiling(ROOMS.get(i),q.getX()-o.getX(),q.getZ()-o.getZ())
                    &&state.getOptionalValue(BlockStateProperties.FACING).orElse(null)==Direction.DOWN
                    &&state.canSurvive(level,q)&&state.getLightEmission(level,q)>0&&support.isFaceSturdy(level,q.above(),Direction.DOWN)
                    &&!support.is(Orbital.block("cristal_mek")),"panel de techo sin luz, mal apoyado o fuera de posición",q);
                lit++;
            }
            if(state.is(Orbital.block("asiento"))){seats++;test(false,"asiento suelto",q);}
            if(state.is(Orbital.block("anclaje_mural"))&&OrbitalStation.roomAt(team,q)==i){
                walls++;
                var back=q.south();var support=level.getBlockState(back);
                test(anchor.equals(q)&&!support.is(Orbital.block("cristal_mek"))&&support.isFaceSturdy(level,back,Direction.NORTH),
                    "anclaje mural sin respaldo opaco",q);
                model("anclaje_mural",q);
            }
            if(state.is(Orbital.block("litera")))heads++;
            if(state.is(Orbital.block("orb_pie_litera")))feet++;
            if(!state.is(Orbital.block("pasamanos"))||!rails.add(q.immutable()))continue;
            var back=q.south();var support=level.getBlockState(back);
            test(OrbitalStation.roomAt(team,q)<0&&OrbitalStation.contains(team,q),"pasamanos dentro de cabina o sin registrar",q);
            test(!support.is(Orbital.block("cristal_mek"))&&support.isFaceSturdy(level,back,Direction.NORTH),
                "pasamanos sin apoyo macizo",q);
            model("pasamanos",q);
        }
        if(i>0)for(int x:new int[]{-4,4})
            test(rails.contains(o.offset(x,1,-6)),"falta agarre exterior de inspección",o.offset(x,1,-6));
        test(lit==(i==0?16:ROOMS.get(i).equals("iss_cupula")?12:8),"paneles de Additions instalados "+lit,o);
        lights+=lit;
        test(heads==feet&&heads==(ROOMS.get(i).equals("iss_habitat")?4:0),"cantidad de literas de dos piezas",o);
        test(walls==1,"se requiere un anclaje mural por módulo, hay "+walls,o);
        var approach=o.south(4);
        walk(approach);
        if(ROOMS.get(i).equals("iss_cupula"))walk(approach.east(2));
        wallAnchor(anchor);
        walk(approach);walk(o);
    }
    private void wallAnchor(BlockPos anchor){
        var data=p.getPersistentData();
        var armor=List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
        var equipment=armor.stream().map(p::getItemBySlot).toList();
        var start=p.position();
        try{
            for(var slot:armor)p.setItemSlot(slot,ItemStack.EMPTY);
            test(!Gear.eva(p)&&p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),"agarre interior sin equipo",anchor);
            for(boolean shift:List.of(false,true)){
                p.setDeltaMovement(Vec3.ZERO);
                click(anchor);
                for(int n=0;n<3;n++){
                    Gear.tick(p);
                    test(data.getLong("moWallAnchor")==anchor.asLong()&&data.contains("moWallAnchor")
                        &&!data.contains("moGrip")&&!data.contains("moAnchor")&&!data.contains("moOrbitalDrift")
                        &&p.position().distanceToSqr(start)<1e-10&&p.getDeltaMovement().lengthSqr()<1e-10,
                        "anclaje estable e independiente del cable EVA",anchor);
                }
                // El carrete evita la succión, pero no inmoviliza al tripulante.
                var v=Microgravity.steer(Vec3.ZERO,180,0,1,0,true);
                p.move(MoverType.SELF,v);Gear.tick(p);
                test(p.position().subtract(start).distanceToSqr(v)<1e-10&&anchor.equals(CabinInteraction.wallAnchor(p)),
                    "movimiento dentro del módulo con el carrete conectado",anchor);
                p.move(MoverType.SELF,v.reverse());
                if(shift){p.setShiftKeyDown(true);Gear.tick(p);p.setShiftKeyDown(false);}
                else click(anchor);
                Gear.tick(p);
                test(!data.contains("moWallAnchor")&&!data.contains("moGrip")&&!data.contains("moAnchor"),
                    shift?"soltar agarre con Mayús":"soltar agarre con clic",anchor);
            }
            anchors++;
        }finally{
            p.setShiftKeyDown(false);
            for(int n=0;n<armor.size();n++)p.setItemSlot(armor.get(n),equipment.get(n));
        }
    }
    private void beds(BlockPos o,BlockPos main){
        test(main.equals(o.offset(-3,0,-4)),"cabecera del dormitorio",main);
        for(int x:new int[]{-3,-1,1,3}){
            var head=o.offset(x,0,-4);
            var foot=head.south();
            var h=level.getBlockState(head);var f=level.getBlockState(foot);
            test(h.is(Orbital.block("litera"))&&f.is(Orbital.block("orb_pie_litera"))
                &&h.getValue(BedBlock.FACING)==Direction.NORTH&&f.getValue(BedBlock.FACING)==Direction.NORTH
                &&Bunk.other(h,head).equals(foot)&&Bunk.head(f,foot).equals(head),"orientación de la litera",head);
            for(var part:List.of(head,foot)){
                var shape=level.getBlockState(part).getCollisionShape(level,part);
                test(!shape.isEmpty()&&shape.min(Direction.Axis.Z)==0&&shape.max(Direction.Axis.Z)==1
                    &&shape.min(Direction.Axis.X)==0&&shape.max(Direction.Axis.X)==1,
                    "cada mitad de la litera debe ocupar una celda completa en planta",part);
            }
            walk(foot.south());
            sleep(head,false);sleep(head,true);
        }
        walk(o.north(2));
    }
    private void excursion(int i,BlockPos door){
        var data=p.getPersistentData();
        if(!click(door))return;
        Gear.tick(p);
        test(p.blockPosition().equals(door.east())&&level.noCollision(p,p.getBoundingBox())
            &&!Microgravity.cabin(p)&&!Worlds.air(p),"salida al vacío",door);
        hold(door.east().above(2),false);
        hold(door.east(3).above(2),true);
        test(data.contains("moAnchor")&&!data.contains("moGrip"),"cable antes de reingresar",door);
        click(door.above());
        Gear.tick(p);
        test(p.blockPosition().equals(door.west())&&level.noCollision(p,p.getBoundingBox())
            &&OrbitalStation.roomAt(team,p.blockPosition())==i&&Microgravity.cabin(p)&&Worlds.air(p),
            "regreso presurizado",door);
        test(!data.contains("moGrip")&&!data.contains("moAnchor")&&!data.contains("moOrbitalDrift"),
            "cable o deriva arrastrados a la cabina",door);
        exits++;
    }
    private void approach(BlockPos o,BlockPos pos,boolean flight){
        boolean air=level.getBlockState(pos).is(Orbital.block("orb_rack_aire"));
        int z=pos.getZ()+(air?(pos.getZ()<o.getZ()?1:-1):0);
        var axis=new BlockPos(o.getX(),o.getY(),z);
        if(air&&o.equals(origin)){
            walk(o);axis=o.east(5);walk(axis);walk(axis.north());
        }else{
            walk(axis);walk(air?axis.east(4):axis.west(2));
        }
        rack(pos,flight);
        if(o.equals(origin)&&air){
            int selected=p.getInventory().selected,before=team.getInt("issFilter");
            p.getInventory().selected=4;
            int count=p.getMainHandItem().getCount();
            click(pos);
            test(team.getInt("issFilter")==before+Gear.FILTER_SECONDS&&p.getMainHandItem().getCount()==count-1,
                "recambio de filtro en el rack de aire",pos);
            p.getInventory().selected=selected;
        }
        walk(axis);walk(o);
    }
    private void walk(BlockPos to){
        var here=p.blockPosition();
        if(to.getY()!=here.getY()||here.getX()!=to.getX()&&here.getZ()!=to.getZ())
            throw new IllegalStateException("ISS STAY recorrido no axial "+here+" → "+to);
        int dx=Integer.compare(to.getX(),here.getX()),dz=Integer.compare(to.getZ(),here.getZ());
        for(int i=0;i<here.distManhattan(to);i++){
            var next=p.blockPosition().offset(dx,0,dz);
            var d=Vec3.atBottomCenterOf(next).subtract(p.position());
            p.move(MoverType.SELF,new Vec3(d.x,0,d.z));
            if(!p.blockPosition().equals(next)||!level.noCollision(p,p.getBoundingBox()))
                throw new IllegalStateException("ISS STAY pasillo bloqueado "+next.toShortString()+" "+level.getBlockState(next));
            steps++;
        }
    }
    // Usar los impulsos de avance de la cabina y la caja de jugador de pie.
    // Un salto de bloque completo no detecta un freno de cable en pleno pasillo.
    private void glide(BlockPos to){
        var target=Vec3.atBottomCenterOf(to);
        var delta=target.subtract(p.position()).multiply(1,0,1);
        if(Math.abs(delta.x*delta.z)>1e-6)throw new IllegalStateException("ISS STAY vuelo no axial "+p.position()+" → "+to);
        double yaw=Math.toDegrees(Math.atan2(-delta.x,delta.z));
        p.setYRot((float)yaw);p.setYHeadRot((float)yaw);
        var data=p.getPersistentData();
        p.setDeltaMovement(Vec3.ZERO);
        for(int n=0;delta.lengthSqr()>1e-10;n++){
            Microgravity.sync(p,true);
            int room=OrbitalStation.roomAt(team,p.blockPosition());
            if(n>=180||room<0||!Breach.pressurized(team,room)||!Microgravity.cabin(p)
                ||data.contains("moGrip")||data.contains("moAnchor")||data.contains("moWallAnchor")||data.contains("moOrbitalDrift")
                ||!p.gameMode.isSurvival()||p.getAbilities().flying||p.noPhysics||p.getPose()!=Pose.STANDING
                ||p.getBoundingBox().getYsize()<1.79||Math.abs(p.getAttributeValue(ForgeMod.ENTITY_GRAVITY.get()))>1e-8)
                throw new IllegalStateException("ISS STAY tránsito sin microgravedad libre "+p.position()+" → "+to+
                    " room="+room+" pose="+p.getPose()+" cable="+data.contains("moAnchor")+" drift="+Microgravity.drift(p));
            var v=Microgravity.steer(p.getDeltaMovement(),yaw,0,1,0,true);
            if(v.lengthSqr()>delta.lengthSqr())v=delta;
            p.setDeltaMovement(v);
            var before=p.position();
            p.move(MoverType.SELF,v);
            if(v.dot(delta)<=0||p.horizontalCollision||!level.noCollision(p,p.getBoundingBox())
                ||p.position().subtract(before).distanceToSqr(v)>1e-10)
                throw new IllegalStateException("ISS STAY paso bloqueado "+before+" → "+to+" v="+v+" posición="+p.position());
            delta=target.subtract(p.position()).multiply(1,0,1);
            steps++;
        }
        p.setDeltaMovement(Vec3.ZERO);
        test(p.blockPosition().equals(to)&&Worlds.air(p),"tránsito presurizado",to);
    }
    private void windows(int index,BlockPos o){
        for(var q:BlockPos.betweenClosed(o.offset(-5,0,-4),o.offset(5,2,5))){
            var block=level.getBlockState(q).getBlock();
            if(block instanceof Orbital.Fitting fitting&&fitting.key.startsWith("orb_rack_"))model(fitting.key,q);
        }
        for(var side:Direction.Plane.HORIZONTAL){
            int out=index!=0?5:side==Direction.NORTH?4:6;
            for(int z=-3;z<=3;z++)for(int y=1;y<=3;y++){
                var pane=o.relative(side,out).relative(side.getClockWise(),z).above(y);
                if(!level.getBlockState(pane).is(Orbital.block("cristal_mek")))continue;
                boolean free=level.isEmptyBlock(pane.relative(side.getOpposite()))&&visible(pane);
                test(free,"ventana lateral tapada",pane);if(free)windows++;
            }
        }
        if(OrbitalStation.type(team,index).equals("iss_cupula")){
            for(var pos:List.of(o.above(5),o.below()))
                test(level.getBlockState(pos).is(Orbital.block("cristal_mek"))&&visible(pos),"mirador obstruido",pos);
        }
    }
    private boolean visible(BlockPos pos){
        var eye=p.getEyePosition();
        var ray=level.clip(new ClipContext(eye,Vec3.atCenterOf(pos),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return ray.getType()==HitResult.Type.BLOCK&&pos.equals(ray.getBlockPos());
    }
    private void doorway(int i){
        var gate=OrbitalStation.gate(team,i);var dir=OrbitalStation.direction(team,i);
        var right=gate.relative(dir.getClockWise(),2).above();
        var left=gate.relative(dir.getCounterClockWise(),2).above();
        for(var jamb:List.of(right,left))for(var side:List.of(dir,dir.getOpposite())){
            var q=jamb.relative(side);var wall=level.getBlockState(q);
            test(!wall.is(Orbital.block("cristal_mek"))&&wall.isCollisionShapeFullBlock(level,q),
                "lateral opaco junto al mando",q);
        }
        var near=gate.relative(dir.getOpposite());
        walk(near);
        test(Bulkhead.closed(level,gate,dir),"mamparo cerrado al llegar",gate);
        if(Bulkhead.closed(level,gate,dir))operate(gate,gate.above());
        test(Bulkhead.open(level,gate,dir),"apertura inicial",gate);
        operate(gate,right);
        test(Bulkhead.closed(level,gate,dir),"cierre desde el padre",gate);
        // Con un pulsador defectuoso aún se pueden ensayar las demás salas si hay paso.
        if(Bulkhead.open(level,gate,dir))return;
        var toward=Vec3.atLowerCornerOf(dir.getNormal());
        p.move(MoverType.SELF,toward);
        // Las hojas ocupan solo el centro de la celda, no el cubo completo.
        if(p.position().subtract(Vec3.atCenterOf(gate)).dot(toward)>=0||!level.noCollision(p,p.getBoundingBox()))
            throw new IllegalStateException("ISS STAY atravesó mamparo cerrado "+gate);
        operate(gate,gate.above());
        test(Bulkhead.open(level,gate,dir),"reapertura desde la hoja",gate);
        // Reproducir el tope de doce bloques observado en la conexión sur de
        // los guardados anteriores. El jugador ya está dentro al cargar la ISS.
        if(i==1){
            var data=p.getPersistentData();
            for(var old:List.of(origin.offset(1,0,-1),OrbitalStation.eva(team).east().above(2))){
                data.putLong("moAnchor",old.asLong());
                Gear.tick(p);
                test(!data.contains("moAnchor"),"cable heredado dentro de la cabina",old);
            }
        }
        // También debe quedar libre una trayectoria desplazada de la línea central.
        for(int lane=-1;lane<=1;lane++)for(int y=0;y<=1;y++){
            var at=gate.relative(dir.getClockWise(),lane).above(y);
            var body=p.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(at));
            test(level.noCollision(p,body.expandTowards(toward).expandTowards(toward.reverse())),
                "obstáculo en compuerta abierta",at);
        }
        glide(gate);
        if(i==1){
            // Simular el primer tick tras cambiar de módulo con el carrete del padre activo.
            var data=p.getPersistentData();
            data.putLong("moWallAnchor",OrbitalStation.anchor(team,0).asLong());
            Gear.tick(p);
            test(OrbitalStation.roomAt(team,p.blockPosition())==i&&!data.contains("moWallAnchor"),
                "carrete mural retenido al salir del módulo",gate);
        }
        operate(gate,right);
        test(Bulkhead.open(level,gate,dir)&&level.noCollision(p,p.getBoundingBox()),"protección del paso ocupado",gate);
        glide(gate.relative(dir));
        operate(gate,left);
        test(Bulkhead.closed(level,gate,dir),"cierre desde el hijo",gate);
        operate(gate,gate.above());
        test(Bulkhead.open(level,gate,dir),"reapertura desde el hijo",gate);
        gates++;
    }
    private void operate(BlockPos gate,BlockPos control){
        if(!control.equals(gate.above())){
            var hit=look(control);
            test(hit!=null&&hit.getDirection()==Direction.getNearest(gate.getX()-control.getX(),0,gate.getZ()-control.getZ()),
                "mando de cierre mirando al paso",control);
        }
        click(control);
        for(int step=0;step<6;step++)Bulkhead.advance(level,gate);
    }
    private void breach(){
        int i=ROOMS.indexOf("iss_reciclaje");
        var hole=OrbitalStation.center(team,i).above(5);
        var roof=level.getBlockState(hole);
        if(roof.isAir()||level.getBlockEntity(hole)!=null)throw new IllegalStateException("ISS STAY techo de ensayo "+hole);
        int oxygen=team.getInt("issO2"),energy=team.getInt("issFE");long now=level.getGameTime();
        try{
            level.setBlock(hole,Blocks.AIR.defaultBlockState(),3);
            Breach.inspect(team,i);simulate(now,80);
            test(!Breach.pressurized(team,i),"fuga no detectada",hole);
            for(int j=0;j<ROOMS.size();j++){
                if(j!=i)test(Breach.pressurized(team,j),"fuga fuera del sector "+j,OrbitalStation.center(team,j));
                if(j>0&&(j==i||OrbitalStation.parent(team,j)==i))
                    test(Bulkhead.closed(level,OrbitalStation.gate(team,j),OrbitalStation.direction(team,j)),
                        "mamparo de aislamiento "+j,OrbitalStation.gate(team,j));
            }
            test(team.getInt("issO2")==oxygen-400,"pérdida de 400 O₂ durante la fuga",hole);
        }finally{level.setBlock(hole,roof,3);Breach.inspect(team,i);}
        int after=team.getInt("issO2");
        simulate(now+80,120);
        test(Breach.pressurized(team,i)&&OrbitalStation.sealed(level,team,i),"represurización",hole);
        test(team.getInt("issO2")==after&&team.getInt("issFE")==energy-600,"coste de la bomba",hole);
        reopen(0,i);
        System.out.println("ISS STAY REPAIR sector="+i+" O2="+oxygen+" → "+after+" → "+team.getInt("issO2"));
    }
    private void reopen(int at,int damaged){
        // Volver a habilitar el tránsito desde el lado seguro con el pulsador real.
        for(int child=1;child<team.getInt("rooms");child++)if(OrbitalStation.parent(team,child)==at){
            var gate=OrbitalStation.gate(team,child);var dir=OrbitalStation.direction(team,child);
            if(Bulkhead.closed(level,gate,dir)){
                walk(gate.relative(dir.getOpposite()));
                operate(gate,gate.above());
                test(Bulkhead.open(level,gate,dir),"reabrir después de reparar",gate);
                walk(OrbitalStation.center(team,at));
            }
            if(at!=damaged){
                walk(OrbitalStation.center(team,child));reopen(child,damaged);walk(OrbitalStation.center(team,at));
            }
        }
    }
    private void simulate(long now,int ticks){
        for(int n=0;n<ticks;n++){
            Breach.tick(level,Worlds.team(p),team,now+n);
            if(n%3==2)for(int i=1;i<team.getInt("rooms");i++)Bulkhead.advance(level,OrbitalStation.gate(team,i));
        }
    }
    // La selección usa el alcance y el trazado de Minecraft desde los ojos del jugador.
    // Un clic contra una consola oculta no puede atravesar la pieza que está delante.
    private BlockHitResult look(BlockPos pos){return target(p,pos);}
    static BlockHitResult target(ServerPlayer p,BlockPos pos){
        var level=p.serverLevel();
        var shape=level.getBlockState(pos).getShape(level,pos);
        for(var part:shape.toAabbs())for(double y:new double[]{.5,.15,.85}){
            var d=part.move(pos).getCenter().add(0,(y-.5)*part.getYsize(),0).subtract(p.getEyePosition());
            p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
            // LivingEntity.getViewYRot(1) usa el giro de cabeza. En una secuencia
            // del mismo tick no hay interpolación que lo sincronice con el cuerpo.
            p.setYHeadRot(p.getYRot());
            p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
            if(p.pick(p.getBlockReach(),1,false) instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
                &&hit.getBlockPos().equals(pos)&&p.canReach(pos,0))return hit;
        }
        return null;
    }
    private boolean click(BlockPos pos){
        var hit=look(pos);
        if(hit==null){
            var actual=p.pick(p.getBlockReach(),1,false);
            test(false,"fuera de alcance visual "+level.getBlockState(pos)+" desde "+p.position()+
                " → "+actual.getType()+" "+BlockPos.containing(actual.getLocation()).toShortString(),pos);
            return false;
        }
        var result=p.gameMode.useItemOn(p,level,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        test(result.consumesAction(),"clic sin respuesta "+level.getBlockState(pos)+" "+result,pos);
        if(result.consumesAction())clicks++;
        return result.consumesAction();
    }
    private void recharge(BlockPos pos,boolean worn){
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);var gear=(Gear)chest.getItem();
        var tag=chest.getOrCreateTag();
        int air=team.getInt("issO2"),fe=team.getInt("issFE");
        int filters=p.getInventory().getItem(4).getCount();
        tag.putInt("o2",gear.o2Capacity()-7);tag.putInt("fe",gear.energyCapacity()-250);
        tag.putInt("filter",worn?100:0);
        if(!worn){
            p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
            p.setItemInHand(InteractionHand.MAIN_HAND,chest);
        }
        try{
            p.setShiftKeyDown(worn);click(pos);
            test(p.containerMenu==p.inventoryMenu&&tag.getInt("o2")==gear.o2Capacity()&&tag.getInt("fe")==gear.energyCapacity()
                &&team.getInt("issO2")==air-7&&team.getInt("issFE")==fe-250,
                worn?"recarga con Mayús":"recarga de pechera en mano",pos);
            test(tag.getInt("filter")==Gear.FILTER_SECONDS&&p.getInventory().getItem(4).getCount()==filters-1,
                "repuesto de pechera",pos);
            if(level.getBlockEntity(pos) instanceof Machine terminal)readout(terminal);
        }finally{
            if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
            p.setShiftKeyDown(false);
            if(!worn){
                p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                p.setItemSlot(EquipmentSlot.CHEST,chest);
            }
        }
    }
    private void sleep(BlockPos head,boolean foot){
        var pos=foot?Bunk.other(level.getBlockState(head),head):head;
        String key=foot?"orb_pie_litera":"litera";
        test(level.getBlockState(pos).is(Orbital.block(key)),key+" ausente",pos);
        model(key,pos);
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        var tag=chest.getOrCreateTag();var start=p.position();
        int capacity=((Gear)chest.getItem()).o2Capacity();
        int air=team.getInt("issO2"),fe=team.getInt("issFE");
        tag.putInt("o2",capacity-10);
        try{
            click(pos);
            test(p.isSleeping()&&p.getSleepingPos().filter(head::equals).isPresent()&&occupied(head,true),
                "dormir desde "+key,pos);
            var data=p.getPersistentData();
            test(!data.contains("moGrip")&&!data.contains("moAnchor")&&!data.contains("moWallAnchor"),"sueño sin cable",pos);
            test(tag.getInt("o2")==capacity&&team.getInt("issO2")==air-10&&team.getInt("issFE")==fe-200,
                "consumo real en litera",pos);
            if(p.isSleeping()){
                bunks++;
                test(ForgeEventFactory.fireSleepingTimeCheck(p,p.getSleepingPos()),"descanso con soporte vital",pos);
                int reserve=team.getInt("issFE");
                try{
                    team.putInt("issFE",0);
                    test(!ForgeEventFactory.fireSleepingTimeCheck(p,p.getSleepingPos()),"despertar por falta de energía",pos);
                }finally{team.putInt("issFE",reserve);}
                p.stopSleepInBed(true,true);
            }
            test(!p.isSleeping()&&occupied(head,false)&&p.level()==level&&OrbitalStation.roomAt(team,p.blockPosition())==OrbitalStation.roomAt(team,head)
                &&level.noCollision(p,p.getBoundingBox()),"salida libre de la litera",pos);
            // Volver al pasillo de prueba tras la elección de lugar de despertar de Minecraft.
            p.setPos(start);p.setDeltaMovement(Vec3.ZERO);
            p.setShiftKeyDown(true);tag.putInt("o2",capacity-1);click(pos);
            test(!p.isSleeping()&&tag.getInt("o2")==capacity&&team.getInt("issO2")==air-11&&team.getInt("issFE")==fe-220,
                "Mayús carga sin dormir",pos);
        }finally{
            p.setShiftKeyDown(false);if(p.isSleeping())p.stopSleepInBed(true,true);
            p.setPos(start);p.setDeltaMovement(Vec3.ZERO);
        }
    }
    private boolean occupied(BlockPos head,boolean expected){
        for(var part:List.of(head,Bunk.other(level.getBlockState(head),head))){
            var state=level.getBlockState(part);
            if(!state.hasProperty(BedBlock.OCCUPIED)||state.getValue(BedBlock.OCCUPIED)!=expected)return false;
        }
        return true;
    }
    private void hold(BlockPos pos,boolean reenter){
        String key="pasamanos";
        test(level.getBlockState(pos).is(Orbital.block(key)),key+" ausente",pos);
        test(rails.contains(pos)&&!Microgravity.cabin(p)&&CabinInteraction.exteriorRail(p,pos),"agarre fuera de alcance EVA",pos);
        model(key,pos);
        var n=p.getPersistentData();p.setDeltaMovement(.06,0,.02);
        if(click(pos)){
            test(p.getDeltaMovement().lengthSqr()<1e-8,"frenado de "+key,pos);
            Gear.tick(p);
            boolean held=n.contains("moGrip")&&n.getLong("moGrip")==pos.asLong()
                &&n.contains("moAnchor")&&n.getLong("moAnchor")==pos.asLong();
            test(held,"fijación de "+key+" al tick siguiente",pos);
            p.setShiftKeyDown(true);Gear.tick(p);p.setShiftKeyDown(false);
            test(!n.contains("moGrip")&&n.contains("moAnchor")&&n.getLong("moAnchor")==pos.asLong(),
                "Mayús debe mantener el cable",pos);
            if(!reenter){
                click(pos);
                test(!n.contains("moGrip")&&!n.contains("moAnchor"),"soltar "+key,pos);
            }
            if(held)holds++;
        }
        p.setDeltaMovement(Vec3.ZERO);
    }
    // Leer el paquete real, no recalcular una vista a partir del equipo: tras recargar
    // la mochila, la lectura de la red debe actualizarse incluso antes del siguiente tick.
    private void readout(Machine m){
        var pos=m.getBlockPos();var packet=m.getUpdateTag();var state=packet.getCompound("state");
        var lines=packet.getString("display").split("\n");
        int capacity=1200000*(team.getInt("powerSets")+1);
        test(state.getInt("issCapacity")==capacity&&StationView.stationEnergy(lines)==team.getInt("issFE"),
            "energía o capacidad distinta de la red de la ISS",pos);
        test(lines.length>5&&lines[5].equals(Worlds.readings(team,"co2ISS","seal","beds")+"|1"),
            "plazas o presión local en la telemetría",pos);
        if(m.kind().equals("terminal_iss")){
            test(state.getInt("rooms")==ROOMS.size()&&state.getBoolean("dragonDocked")&&!state.getBoolean("visit"),
                "módulos reales y estado de Dragon en la terminal",pos);
        }
        readouts++;
    }
    private void machine(BlockPos pos,String kind,boolean actions){
        if(!(level.getBlockEntity(pos) instanceof Machine m)||!m.kind().equals(kind)){
            test(false,"falta "+kind,pos);return;
        }
        if(kind.equals("terminal_iss")||kind.equals("puesto_radio"))model(kind,pos);
        if(!click(pos))return;
        try{
            if(!(p.containerMenu instanceof Panel panel)||panel.machine!=m||!panel.stillValid(p)){
                test(false,"menú inaccesible "+kind,pos);return;
            }
            panels++;
            if(!actions)return;
            if(kind.equals("terminal_iss")||kind.equals("reciclador")||kind.equals("esclusa"))readout(m);
            var options=Worlds.actions(m);
            if(kind.equals("terminal_iss")){
                // El único destino de salida de la estación es la Tierra en Dragon.
                test(team.getBoolean("dragon")&&options.size()==2&&options.containsAll(List.of("volver_tierra","revisar")),
                    "acciones exclusivas de la ISS con Dragon "+options,pos);
                m.press(p,"revisar");
                test(m.status.contains("ISS")||m.status.contains("filtro"),"revisión del hábitat",pos);
            }else if(kind.equals("puesto_radio")){
                test(options.contains("enlace"),"consulta de radio",pos);m.press(p,"enlace");
                test(team.getBoolean("signal")&&!m.status.isBlank()&&!m.status.contains("Sin enlace"),
                    "enlace orbital con tres repetidores y reserva de radio",pos);
                var earth=p.server.overworld();var desk=BlockPos.of(team.getLong("radioPos"));
                boolean loaded=earth.getChunkSource().hasChunk(desk.getX()>>4,desk.getZ()>>4);
                System.out.println("ISS STAY RADIO linked="+team.getBoolean("signal")+" fe="+team.getInt("radioFE")+
                    " sat="+team.getInt("satFE")+" repeaters="+team.getInt("repetidor")+" loaded="+loaded+
                    " age="+(earth.getGameTime()-team.getLong("radioTick"))+" desk="+desk.toShortString()+
                    (loaded?" block="+earth.getBlockState(desk):""));
            }else if(kind.equals("banco")){
                test(!Plans.jobs(kind).isEmpty()&&Frames.check(m,"banco",null).isEmpty(),"bastidor del laboratorio",pos);
            }else if(kind.equals("reciclador")||kind.equals("esclusa")){
                if(kind.equals("reciclador")){
                    test(options.contains("circuito"),"consulta de soporte vital",pos);
                    m.press(p,"circuito");
                    test(m.status.contains(Integer.toString(team.getInt("issO2")))&&
                        m.status.contains(Integer.toString(team.getInt("issFilter"))),"lecturas de reciclaje",pos);
                }else{
                    test(options.contains("ver_eva"),"diagnóstico de traje",pos);
                    var helmet=p.getItemBySlot(EquipmentSlot.HEAD);
                    try{
                        p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
                        m.press(p,"ver_eva");test(m.status.contains("4 piezas"),"aviso sin casco",pos);
                    }finally{p.setItemSlot(EquipmentSlot.HEAD,helmet);}
                    m.press(p,"ver_eva");test(m.status.contains("Autonomía EVA"),"autonomía en esclusa",pos);
                }
                var before=p.getInventory().getItem(1).copy();
                panel.clicked(0,1,ClickType.SWAP,p);
                test(!before.isEmpty()&&ItemStack.matches(before,m.store.inventory.getStackInSlot(0)),
                    "guardar en "+kind,pos);
                panel.clicked(0,1,ClickType.SWAP,p);
                test(ItemStack.matches(before,p.getInventory().getItem(1))&&m.store.inventory.getStackInSlot(0).isEmpty(),
                    "retiro de "+kind,pos);
            }
            System.out.println("ISS STAY PANEL "+kind+" actions="+options+" status="+m.status);
        }finally{if(p.containerMenu!=p.inventoryMenu)p.closeContainer();}
    }
    private void rack(BlockPos pos,boolean flight){
        var id=Orbital.key(level.getBlockState(pos).getBlock());
        if(!id.startsWith("orb_rack_")&&!id.equals("orb_ranura")){test(false,"falta rack "+id,pos);return;}
        model(id,pos);
        if(!click(pos))return;
        try{
            int room=OrbitalStation.roomAt(team,pos);
            if(id.equals("orb_ranura"))test(p.containerMenu instanceof ChestMenu,"bahía sin armario de carga",pos);
            if(id.equals("orb_rack_datos")&&room>=0&&OrbitalStation.type(team,room).equals("iss_lab")){
                test(p.containerMenu instanceof Panel menu&&menu.machine.kind().equals("banco")
                    &&menu.machine==level.getBlockEntity(OrbitalStation.station(team,room)),
                    "monitor sin enlace al banco del laboratorio",pos);
            }
            if(p.containerMenu instanceof Panel panel){
                test(panel.stillValid(p)&&(!flight||panel.machine.kind().equals("terminal_iss")),"destino de "+id,pos);
                panels++;
            }else if(p.containerMenu instanceof ChestMenu menu)locker(pos,menu);
            else if(flight||id.equals("orb_rack_viveres"))test(false,"pantalla sin menú "+id,pos);
        }finally{if(p.containerMenu!=p.inventoryMenu)p.closeContainer();}
    }
    private void locker(BlockPos pos,ChestMenu menu){
        if(!menu.stillValid(p)||menu.getContainer().getContainerSize()!=9||menu.getSlot(0).hasItem()){
            test(false,"armario de nueve plazas",pos);return;
        }
        // Guardar el manual de la demo y recuperarlo tras cerrar y volver a abrir.
        var manual=p.getInventory().getItem(1).copy();
        menu.clicked(0,1,ClickType.SWAP,p);
        test(!manual.isEmpty()&&p.getInventory().getItem(1).isEmpty(),"depositar manual",pos);
        p.closeContainer();click(pos);
        if(!(p.containerMenu instanceof ChestMenu again)){
            test(false,"reabrir armario",pos);return;
        }
        test(ItemStack.matches(manual,again.getSlot(0).getItem()),"persistencia del armario",pos);
        again.clicked(0,1,ClickType.SWAP,p);
        test(ItemStack.matches(manual,p.getInventory().getItem(1))&&!again.getSlot(0).hasItem(),
            "recuperar manual sin duplicación",pos);
        lockers++;
    }
    // Un bloque de vidrio libre puede quedar tapado si el modelo vecino invade su celda.
    private void model(String id,BlockPos pos){
        if(!models.add(id))return;
        var resources=Minecraft.getInstance().getResourceManager();
        try(var reader=resources.openAsReader(Orbital.id("models/block/"+id+".json"))){
            var elements=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("elements");
            test(elements!=null&&elements.size()>0,"modelo vacío "+id,pos);
            if(elements==null)return;
            for(var item:elements)for(String side:List.of("from","to")){
                var xyz=item.getAsJsonObject().getAsJsonArray(side);
                for(int axis=0;axis<3;axis++){
                    double v=xyz.get(axis).getAsDouble();
                    if(v<0||v>16){test(false,"modelo "+id+" invade otra celda "+side+"="+xyz,pos);return;}
                }
            }
        }catch(IOException e){test(false,"recurso de "+id+" "+e.getMessage(),pos);}
    }
}
