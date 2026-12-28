package ar.orbital;

import java.util.Map;
import java.util.UUID;
import mekanism.common.registries.MekanismBlocks;
import mekanism.generators.common.registries.GeneratorsBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/** Solo MEKORBITAL_TRACKS=1 y el mundo nuevo y descartable de ClientSmoke.
 * El recorrido usa el RV-01 real. La galería de menas es una muestra preparada
 * para comparar las seis texturas, no un ejemplo de densidad de generación. */
final class TrackVisual {
    private static final String[] SAMPLES={"lunar_ilmenite","lunar_bauxite","lunar_osmium",
        "lunar_copper","lunar_tin","lunar_gold"};
    private static int scene,elapsed,total,steps,roverId,oldFov,drift,corrections;
    private static boolean graded;
    private static CameraType oldCamera;
    private static boolean hide;
    private static volatile boolean busy;
    private static volatile Throwable failure;
    private static BlockPos base,lane,display,port,panel;
    private static final CompoundTag drive=new CompoundTag();
    private static Vec3 eye;
    private interface Action {void accept(ServerPlayer p);}
    private static void check(boolean ok,String reason){
        if(!ok)throw new IllegalStateException(reason);
    }
    private static void submit(MinecraftServer server,UUID id,Action action){
        busy=true;
        server.execute(()->{
            try{
                var p=server.getPlayerList().getPlayer(id);
                check(server.isSingleplayer()&&server.getPlayerCount()==1&&p!=null&&p.isCreative()
                    &&server.getWorldData().getLevelName().matches("Orbital-[0-9]+"),"El mundo no corresponde a ClientSmoke");
                action.accept(p);
            }catch(Throwable e){failure=e;}
            finally{busy=false;}
        });
    }
    private static void view(ServerPlayer p,ServerLevel level,BlockPos o,double x,double y,double z,double tx,double ty,double tz){
        eye=Vec3.atBottomCenterOf(o).add(x,y,z);
        float yaw=(float)Math.toDegrees(Math.atan2(x-tx,tz-z));
        float pitch=(float)Math.toDegrees(Math.atan2(y-ty,Math.hypot(tx-x,tz-z)));
        p.getAbilities().flying=true;p.onUpdateAbilities();
        p.teleportTo(level,eye.x,eye.y-p.getEyeHeight(),eye.z,yaw,pitch);
        p.getAbilities().flying=true;p.onUpdateAbilities();p.setDeltaMovement(Vec3.ZERO);
    }
    private static void camp(ServerPlayer p){
        var level=p.server.getLevel(Orbital.MOON);
        String team=Worlds.team(p);
        var data=Book.get(p.server).read(team);
        var site=Habitat.landingSite(level,0);
        base=site.north(12);
        data.putLong("site",site.asLong());data.putBoolean("auto",true);
        check(!data.getBoolean("camp")&&Habitat.addLunar(level,data,"m01",team),"M-01 · "+data.getString("obstruction"));
        var pad=base.offset(7,0,3);
        var buggy=level.getEntitiesOfClass(Craft.class,new AABB(pad).inflate(2),c->c.type().equals("r01"));
        check(buggy.size()==1&&buggy.get(0).blockPosition().equals(pad),"R-01 descentrado en la plaza");
        int terminals=0,bays=0;
        for(var q:BlockPos.betweenClosed(base.offset(-3,-1,-3),base.offset(9,3,6))){
            var state=level.getBlockState(q);
            if(state.is(Orbital.block("terminal_lunar")))terminals++;
            if(state.is(Orbital.block("orb_base_rover")))bays++;
            check(!state.is(Orbital.block("orb_toma_rover")),"Toma aislada en "+q);
        }
        var panel=base.north(2);
        check(terminals==1&&level.getBlockState(panel).is(Orbital.block("terminal_lunar"))
            &&level.getBlockState(panel).getValue(Orient.FACE)==Direction.SOUTH,"Disposición de la terminal");
        check(bays==12,"Plaza R-01 · "+bays+" bloques");
        System.out.println("TRACKS CAMP base="+base+" terminal="+panel+" terminals="+terminals+" bay="+bays+" R-01="+pad);
        for(String key:Plans.suits){
            Gear gear=(Gear)Orbital.item(key);
            var suit=new net.minecraft.world.item.ItemStack(gear);
            if(gear.getEquipmentSlot()==net.minecraft.world.entity.EquipmentSlot.CHEST){
                var tag=suit.getOrCreateTag();
                tag.putInt("o2",960);tag.putInt("fe",21360);tag.putInt("filter",1560);tag.putBoolean("used",true);
            }
            p.setItemSlot(gear.getEquipmentSlot(),suit);
        }
        view(p,level,base,10.9,6.2,11.3,3.3,2.6,2.2);
    }

    private static void flatten(ServerLevel level,BlockPos q){
        var soil=Orbital.block("lunar_regolith").defaultBlockState();
        int top=Habitat.surface(level,q.getX(),q.getZ()).getY();
        for(int y=top-1;y>=q.getY();y--){
            check(Habitat.natural(level,q.atY(y)),"Obstáculo en la prueba");
            level.setBlock(q.atY(y),Blocks.AIR.defaultBlockState(),2);
        }
        for(int y=Math.min(top,q.getY()-1);y<q.getY();y++)level.setBlock(q.atY(y),soil,2);
    }
    private static void route(ServerPlayer p){
        var level=p.serverLevel();
        lane=Habitat.surface(level,base.getX()+28,base.getZ()+12);
        for(int x=-6;x<=7;x++)for(int z=-17;z<=6;z++){
            int edge=Math.max(Math.abs(x)-2,Math.max(-z-13,z-2));
            var q=lane.offset(x,0,z);
            if(edge<=0)flatten(level,q);
            else {
                var surface=Habitat.surface(level,q.getX(),q.getZ());
                int cap=Math.min(edge,2);
                if(surface.getY()>q.getY()+cap)flatten(level,q.above(cap));
                if(surface.getY()<q.getY()-edge)flatten(level,q.below(edge));
            }
        }
        var start=lane.north(12);
        var rv=Craft.spawn(level,Worlds.team(p),"rv01",start);
        roverId=rv.getId();
        drive.putUUID("rv",rv.getUUID());drive.putLong("rvPos",start.asLong());
        drive.putString("move","muestra1");drive.putLong("rvGoal",lane.south(3).asLong());
        view(p,level,lane,5.4,3.2,1.9,0,1.32,-1.65);
    }
    private static void roll(ServerPlayer p){
        var level=p.serverLevel();
        Worlds.rover(level,drive,level.getGameTime(),p.server,Worlds.team(p));
        check(BlockPos.of(drive.getLong("rvPos")).equals(lane.north(12-steps)),"Pasada RV-01 · "+drive.getString("rvStatus"));
        for(int x=-2;x<=2;x++)for(int z=-12;z<=0;z++)
            check(level.isEmptyBlock(lane.offset(x,0,z)),"Una marca alteró el suelo en "+x+", "+z);
    }
    private static void gallery(ServerPlayer p){
        var level=p.serverLevel();
        display=Habitat.surface(level,-63,28);
        for(int x=-6;x<=6;x++)for(int z=-3;z<=6;z++){
            var q=display.offset(x,0,z);
            flatten(level,q);
            if(z<0||z==0&&x>=-3&&x<=2){
                String k=z<0?((x+z)%3==0?"impact_breccia":"lunar_regolith"):SAMPLES[x+3];
                level.setBlock(q,Orbital.block(k).defaultBlockState(),2);
            }
        }
        // Focos de estudio de Minecraft sólo en la galería descartable. Las
        // caras reciben luz comparable aunque la muestra esté en noche lunar.
        for(int x=-3;x<=2;x++){
            level.setBlock(display.offset(x,0,1),Blocks.LIGHT.defaultBlockState(),2);
            level.setBlock(display.offset(x,1,0),Blocks.LIGHT.defaultBlockState(),2);
        }
        view(p,level,display,-.5,2.16,3.94,-.5,.91,0);
        System.out.println("TRACKS SAMPLE left-to-right="+String.join(",",SAMPLES));
    }
    private static void approach(ServerPlayer p){
        var level=p.serverLevel();
        port=base.offset(2,0,-3);
        check(level.getBlockEntity(port) instanceof Machine inlet&&inlet.kind().equals("puerto_fe")
            &&inlet.getBlockState().getValue(Orient.FACE)==Direction.EAST,"Falta el puerto FE de la cara nordeste");
        check(level.getBlockEntity(port).getCapability(ForgeCapabilities.ENERGY,Direction.EAST).isPresent(),
            "El puerto no expone energía por la cara este");
        // Antes de nivelar la zona, el encuadre final puede quedar dentro del
        // relieve. Esperar en altura a que el cliente reciba la esquina de M-01.
        var feet=Vec3.atBottomCenterOf(port).add(3.55,2.42-p.getEyeHeight(),-3.83);
        boolean clear=level.noCollision(p,p.getBoundingBox().move(feet.subtract(p.position())));
        System.out.println("TRACKS APPROACH clearBeforeGrading="+clear+" at="+feet);
        view(p,level,port,3.55,10,-3.83,1.30,.94,.24);
    }
    private static void prepare(ServerPlayer p){
        var level=p.serverLevel();
        for(int x=1;x<=5;x++)for(int z=-5;z<=1;z++)flatten(level,port.offset(x,0,z));
        p.server.overworld().setDayTime(6000);
        graded=true;
    }
    private static void framePort(ServerPlayer p){
        view(p,p.serverLevel(),port,3.55,2.42,-3.83,1.30,.94,.24);
    }
    private static void connect(ServerPlayer p){
        var level=p.serverLevel();
        panel=LunarPortTests.connect(level,port,Direction.EAST);
        check(panel.equals(port.east(3).above()),"El panel no tiene salida inferior");
        framePort(p);
        System.out.println("TRACKS POWER port="+port+" face=EAST cables=3 solar="+panel);
    }
    private static void click(PanelScreen screen,int x,int y){
        int left=screen.getGuiLeft()+x,top=screen.getGuiTop()+y;
        screen.mouseClicked(left,top,0);
        screen.mouseReleased(left,top,0);
    }
    private static void finish(Minecraft mc){
        if(failure!=null){
            System.out.println("ORBITAL TRACKS FAILED scene="+scene+" steps="+steps);
            failure.printStackTrace();
        }else System.out.println("ORBITAL TRACKS PASSED RV-01=12m M-01=1 bay=3x4 samples=6 FE=EAST solar=true project=night");
        scene=-1;
        mc.options.setCameraType(oldCamera);mc.options.hideGui=hide;mc.options.fov().set(oldFov);
        mc.level.disconnect();mc.clearLevel();mc.stop();
    }
    static void run(Minecraft mc,MinecraftServer server,UUID id){
        if(scene<0)return;
        try{
            if(++total>1350)throw new IllegalStateException("Tiempo agotado en "+scene+" cámara "+mc.player.getEyePosition()+" esperada "+eye);
            if(busy)return;
            if(failure!=null){finish(mc);return;}
            if(mc.screen!=null&&!(scene>=7&&mc.screen instanceof PanelScreen))return;
            if(scene>0&&mc.level.dimension()!=Orbital.MOON)return;
            if(scene>0&&mc.player.getEyePosition().distanceTo(eye)>.18){
                if(scene==5&&panel!=null&&++drift>=16){
                    check(++corrections<=3,"La cámara del puerto vuelve a desplazarse · "+mc.player.getEyePosition());
                    System.out.println("TRACKS CORRECTION camera="+mc.player.getEyePosition()+" expected="+eye);
                    drift=elapsed=0;submit(server,id,TrackVisual::framePort);
                }
                return;
            }
            drift=0;
            mc.gui.getChat().clearMessages(false);mc.getToasts().clear();
            elapsed++;
            switch(scene){
                case 0->{
                    oldCamera=mc.options.getCameraType();hide=mc.options.hideGui;oldFov=mc.options.fov().get();
                    mc.options.hideGui=true;mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(60);
                    submit(server,id,TrackVisual::camp);
                }
                case 1->{
                    if(elapsed<78||mc.level.getBlockEntity(base.north(2))==null)return;
                    if(elapsed<98){
                        mc.options.hideGui=false;mc.getToasts().clear();mc.gui.getChat().clearMessages(false);return;
                    }
                    if(elapsed==98){
                        ClientSmoke.shot(mc,"14-eva");mc.options.hideGui=true;
                        submit(server,id,p->{
                            for(String key:Plans.suits)p.setItemSlot(((Gear)Orbital.item(key)).getEquipmentSlot(),
                                net.minecraft.world.item.ItemStack.EMPTY);
                        });
                        return;
                    }
                    if(elapsed<114)return;
                    ClientSmoke.shot(mc,"65-aparcamiento");
                    submit(server,id,p->view(p,p.serverLevel(),base,.08,1.53,1.84,0,1.11,-1.46));
                }
                case 2->{
                    if(elapsed<34)return;
                    ClientSmoke.shot(mc,"64-colonia");
                    submit(server,id,TrackVisual::route);
                }
                case 3->{
                    if(elapsed<34||!(mc.level.getEntity(roverId) instanceof Craft car))return;
                    if(steps<12){
                        if((elapsed-34)%5==0){steps++;submit(server,id,TrackVisual::roll);}
                        return;
                    }
                    if(elapsed<94||!car.blockPosition().equals(lane))return;
                    var field=RoverTracks.class.getDeclaredField("tiles");
                    field.setAccessible(true);
                    int tiles=((Map<?,?>)field.get(null)).size();
                    System.out.println("TRACKS RV-01 end="+car.position()+" markedFaces="+tiles);
                    check(tiles>=20,"No se observaron ambas rodadas");
                    ClientSmoke.shot(mc,"63-rover");
                    submit(server,id,TrackVisual::gallery);
                }
                case 4->{
                    if(elapsed<52)return;
                    for(int i=0;i<SAMPLES.length;i++)check(mc.level.getBlockState(display.offset(i-3,0,0)).is(Orbital.block(SAMPLES[i])),SAMPLES[i]);
                    ClientSmoke.shot(mc,"66-menas");
                    submit(server,id,TrackVisual::approach);
                }
                case 5->{
                    if(!mc.level.hasChunkAt(port)||!mc.level.hasChunkAt(port.east(3))
                        ||!(mc.level.getBlockEntity(port) instanceof Machine))return;
                    if(!graded){
                        if(elapsed<22)return;
                        elapsed=0;submit(server,id,TrackVisual::prepare);return;
                    }
                    if(panel==null){
                        if(elapsed<18)return;
                        // Confirmar en el cliente ambos bloques que roza el cuerpo,
                        // no sólo el que contiene el centro de la cámara.
                        for(var q:BlockPos.betweenClosed(port.offset(3,0,-4),port.offset(4,2,-4)))
                            if(!mc.level.isEmptyBlock(q))return;
                        for(int i=1;i<=3;i++)if(!mc.level.isEmptyBlock(port.east(i)))return;
                        System.out.println("TRACKS STAGING ready for generators");
                        elapsed=0;submit(server,id,TrackVisual::connect);return;
                    }
                    if(elapsed<58||!mc.level.getBlockState(panel).is(GeneratorsBlocks.SOLAR_GENERATOR.getBlock()))return;
                    for(int i=1;i<=3;i++)check(mc.level.getBlockState(port.east(i)).is(MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock()),"Cable "+i);
                    ClientSmoke.shot(mc,"67-puerto-fe");
                    submit(server,id,p->view(p,p.serverLevel(),base,0,1.66,1.01,0,.62,-1.5));
                }
                case 6->{
                    if(elapsed<24||mc.gameMode==null||mc.level.getBlockEntity(base.north(2))==null)return;
                    mc.options.hideGui=false;
                    var pos=base.north(2);
                    var hit=new BlockHitResult(Vec3.atCenterOf(pos).add(0,0,.5),Direction.SOUTH,pos,false);
                    check(mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit).consumesAction(),"No se pudo abrir la terminal");
                }
                case 7->{
                    if(elapsed<18||!(mc.screen instanceof PanelScreen screen))return;
                    check(screen.m.kind().equals("terminal_lunar")&&screen.m.getBlockPos().equals(base.north(2))&&screen.projects.available(),"Sin proyectos de M-01");
                    click(screen,34,13);
                    check(screen.projects.visible(),"La terminal no abrió Proyectos");
                }
                case 8->{
                    if(elapsed<17||!(mc.screen instanceof PanelScreen screen))return;
                    check(screen.projects.visible()&&screen.getMenu().project==null,"Se esperaba el catálogo de proyectos");
                    ClientSmoke.shot(mc,"68-proyectos");
                    click(screen,80,60);
                }
                case 9->{
                    if(elapsed<22||!(mc.screen instanceof PanelScreen screen))return;
                    var report=screen.getMenu().project;
                    if(report==null)return;
                    // El primer renglón es la telemetría. Los siguientes son los eventos del historial.
                    var entries=report.detail().split("\n",9);
                    System.out.println("TRACKS GUI menu="+report.menu()+" project="+report.id()+" chars="+report.detail().length()+" history="+(entries.length-1));
                    check(report.menu()==screen.getMenu().containerId&&report.id().equals("night")&&!report.detail().isBlank()
                        &&LunarReport.Snapshot.decode(entries[0])!=null,"Pronóstico de red inválido · "+report.status());
                    for(int i=1;i<entries.length;i++)check(entries[i].indexOf('|')>0,"Incidente inválido en historial");
                    ClientSmoke.shot(mc,"69-pronostico");
                }
                case 10->{
                    if(elapsed<30)return;
                    mc.player.closeContainer();finish(mc);return;
                }
            }
            scene++;elapsed=0;
        }catch(Throwable e){failure=e;finish(mc);}
    }
}
