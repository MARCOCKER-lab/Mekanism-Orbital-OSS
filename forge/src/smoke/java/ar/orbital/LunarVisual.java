package ar.orbital;

import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Vuelo directo en el mundo descartable de ClientSmoke. MEKORBITAL_LUNAR_VISUAL=1. */
final class LunarVisual {
    private static int scene,ticks,elapsed;
    private static volatile boolean busy;
    private static volatile Throwable failure;
    private static BlockPos pad,site;
    private static Vec3 viewpoint;
    private static CameraType original;
    private static boolean hidden;

    static boolean enabled(){return "1".equals(System.getenv("MEKORBITAL_LUNAR_VISUAL"));}
    private interface Action {void run(ServerPlayer p) throws Exception;}
    private static void require(boolean ok,String reason){
        if(!ok)throw new IllegalStateException(reason);
    }
    private static void submit(MinecraftServer server,UUID id,Action action){
        busy=true;
        server.execute(()->{
            try{
                var p=server.getPlayerList().getPlayer(id);
                require(server.isSingleplayer()&&server.getPlayerCount()==1&&p!=null&&p.isCreative(),"mundo de prueba inválido");
                action.run(p);
            }catch(Throwable error){failure=error;}
            finally{busy=false;}
        });
    }
    private static void next(Minecraft mc,CameraType camera,boolean clean){
        scene++;elapsed=0;
        mc.options.setCameraType(camera);mc.options.hideGui=clean;
        mc.gui.getChat().clearMessages(false);mc.getToasts().clear();
        System.out.println("LUNAR VISUAL scene="+scene+" camera="+camera);
    }
    private static void finish(Minecraft mc){
        System.out.println(failure==null?"ORBITAL LUNAR VISUAL PASSED":"LUNAR VISUAL FAILED scene="+scene);
        if(failure!=null)failure.printStackTrace();
        scene=-1;
        mc.options.setCameraType(original);mc.options.hideGui=hidden;
        mc.level.disconnect();mc.clearLevel();mc.stop();
    }

    // Ejecutar los ticks intermedios de la nave y de la plataforma sin editar sus relojes.
    private static void advance(ServerPlayer p,int end){
        var c=(Craft)p.getVehicle();
        var control=p.level().dimension()==Level.OVERWORLD?(Machine)p.serverLevel().getBlockEntity(pad):null;
        for(int t=c.age;t<end;t++){
            if(c.level().dimension()==Level.OVERWORLD)Launch.tick(control);
            if(t>=0)c.advance();
            if(c.isRemoved()){
                boolean toOrbit=t+1==StarshipFlight.EARTH_END;
                require((toOrbit||t+1==StarshipFlight.END)&&p.getVehicle() instanceof Craft,
                    "cabina perdida en "+(t+1));
                var next=(Craft)p.getVehicle();
                require(next!=c&&next.level()==p.serverLevel()&&next.hasPassenger(p)&&next.team.equals(c.team)
                    &&next.type().equals("luna_down")&&next.extra.getUUID("flight").equals(c.extra.getUUID("flight"))
                    &&next.getUUID().equals(p.getPersistentData().getUUID("moRide"))
                    &&next.getEntityData().get(Craft.NAV)==(toOrbit?Craft.DEPARTURE:Craft.DESCENT)
                    &&p.level().dimension()==(toOrbit?Orbital.ORBIT:Orbital.MOON),"transbordo inválido en "+(t+1));
                if(!toOrbit){
                    require(next.age==0,"reloj de descenso inválido");
                    next.positionRider(p);
                    return;
                }
                require(c.getY()-c.from.y>1100,"transferencia a baja altura");
                c=next;
            }
            require(c.age==t+1&&p.getVehicle()==c,"vuelo interrumpido en "+t);
            c.positionRider(p);
        }
    }
    private static void ignite(ServerPlayer p){
        var m=(Machine)p.serverLevel().getBlockEntity(pad);
        Launch.request(m,p,"luna");
        require(m.countdown==600&&p.getVehicle() instanceof Craft,"prevuelo · "+m.status);
        advance(p,95);
        require(m.flight>0&&p.isPassenger(),"encendido · "+m.status);
    }
    private static Machine checkExit(ServerPlayer p,Vec3 client){
        var moon=p.serverLevel();
        var ramp=site.south(8);
        var panel=site.south(7);
        var floor=moon.getBlockState(ramp.below());
        int height=moon.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,ramp.getX(),ramp.getZ());
        var m=moon.getBlockEntity(panel) instanceof Machine terminal?terminal:null;
        var data=Book.get(p.server).teams.getCompound(Worlds.team(p));
        boolean safe=height==ramp.getY()&&floor.isFaceSturdy(moon,ramp.below(),Direction.UP)
            &&moon.getFluidState(ramp).isEmpty()&&moon.noCollision(p)&&LunarSite.clear(moon,site);
        boolean landed=m!=null&&m.kind().equals("terminal_nave")&&m.team.equals(Worlds.team(p))
            &&m.state.getBoolean("directLanded")&&m.state.getLong("directSite")==site.asLong()
            &&data.getBoolean("directLanded")&&data.getBoolean("landed")&&data.getLong("directSite")==site.asLong();
        System.out.println("LUNAR VISUAL exit tick="+moon.getGameTime()+" dim="+moon.dimension().location()
            +" site="+site+" terminal="+panel+" state="+(m==null?"missing":m.state)
            +" expected="+ramp+" height="+height+" floor="+floor+" feet="+moon.getBlockState(ramp)
            +" head="+moon.getBlockState(ramp.above())+" safe="+safe+" landed="+landed
            +" client="+client+" server="+p.position()+" delta="+p.getDeltaMovement()
            +" block="+p.blockPosition()+" grounded="+p.onGround()+" passenger="+p.isPassenger()
            +" ride="+p.getPersistentData().contains("moRide")+" flight="+data.hasUUID("flight_luna_craft"));
        require(moon.dimension()==Orbital.MOON&&landed&&safe&&!p.isPassenger()&&!p.getPersistentData().contains("moRide")
            &&!data.hasUUID("flight_luna_craft")&&p.blockPosition().equals(ramp)&&BlockPos.containing(client).equals(ramp),
            "desembarco · esperada "+ramp+" servidor "+p.position()+" cliente "+client);
        return m;
    }
    private static void surface(ServerPlayer p,Vec3 client){
        var moon=p.serverLevel();
        var m=checkExit(p,client);
        m.press(p,"desplegar");
        require(Book.data(m).getBoolean("camp"),"despliegue M-01 · "+m.status);
        p.getAbilities().flying=true;p.onUpdateAbilities();p.setDeltaMovement(Vec3.ZERO);
        viewpoint=Vec3.atBottomCenterOf(site).add(18,8,21);
        p.teleportTo(moon,viewpoint.x,viewpoint.y,viewpoint.z,139.4f,-7);
    }
    static void run(Minecraft mc,MinecraftServer server,UUID id){
        if(scene<0)return;
        if(++ticks>1800)failure=new IllegalStateException("timeout");
        if(failure!=null){finish(mc);return;}
        if(busy||mc.screen!=null)return;
        elapsed++;
        var player=mc.player;
        var c=player.getVehicle() instanceof Craft rider&&rider.type().equals("luna_down")?rider:null;
        int age=c==null?-601:c.getEntityData().get(Craft.TIME);
        boolean moon=mc.level.dimension()==Orbital.MOON;
        boolean orbit=mc.level.dimension()==Orbital.ORBIT;
        if(scene>=2&&scene<=11&&c!=null){
            boolean cabin=mc.options.getCameraType().isFirstPerson();
            player.setYRot(cabin?-9:moon?140:orbit?(scene==7?35:10):154);
            player.setXRot(cabin?13:scene==3?-10:orbit?(scene==7?13:11):scene>=10?19:12);
            mc.getToasts().clear();
        }
        switch(scene){
            case 0 -> {
                original=mc.options.getCameraType();hidden=mc.options.hideGui;
                next(mc,CameraType.FIRST_PERSON,false);
                submit(server,id,p->{
                    server.overworld().setDayTime(4000);
                    TestPad.summon(p,false);
                    pad=p.blockPosition().north(2);
                });
            }
            case 1 -> {
                if(elapsed<25||!(mc.level.getBlockEntity(pad) instanceof Machine m)||!m.state.getBoolean("compact"))return;
                next(mc,CameraType.THIRD_PERSON_BACK,true);
                submit(server,id,LunarVisual::ignite);
            }
            case 2,3,4 -> {
                if(elapsed<18||moon||age<(scene==2?120:scene==3?155:190))return;
                if(age>=StarshipFlight.EARTH_END){failure=new IllegalStateException("despegue fuera de cuadro");return;}
                if(scene==2){
                    ClientSmoke.shot(mc,"47-f5-trasera");
                    next(mc,CameraType.THIRD_PERSON_FRONT,true);
                }else if(scene==3){
                    ClientSmoke.shot(mc,"48-f5-frontal");
                    next(mc,CameraType.FIRST_PERSON,false);
                }else{
                    ClientSmoke.shot(mc,"49-cabina");
                    next(mc,CameraType.THIRD_PERSON_BACK,true);
                    submit(server,id,p->{
                        advance(p,StarshipFlight.EARTH_END+70);
                        require(p.level().dimension()==Orbital.ORBIT&&p.isPassenger(),"sin transferencia orbital");
                    });
                }
            }
            case 5,6,7 -> {
                if(!orbit||c==null||elapsed<12||c.getEntityData().get(Craft.NAV)!=Craft.DEPARTURE)return;
                int target=scene==5?StarshipFlight.SPLIT-40:scene==6?StarshipFlight.SPLIT+25:StarshipFlight.IGNITION+60;
                if(age<target)return;
                if((scene==5&&age>=StarshipFlight.SPLIT)||(scene==6&&age>=StarshipFlight.IGNITION)
                    ||(scene==7&&StarshipFlight.thrust(age)<.95)){
                    failure=new IllegalStateException("fase orbital fuera de cuadro en "+age);
                    return;
                }
                System.out.println("LUNAR VISUAL orbit tick="+age+" position="+c.position());
                if(scene<7){
                    ClientSmoke.shot(mc,scene==5?"61-acoplada":"61b-separacion");
                    next(mc,CameraType.THIRD_PERSON_BACK,true);
                }else{
                    ClientSmoke.shot(mc,"62-orbita");
                    next(mc,CameraType.FIRST_PERSON,false);
                    submit(server,id,p->{
                        advance(p,StarshipFlight.END);
                        require(p.level().dimension()==Orbital.MOON&&p.isPassenger(),"sin transferencia lunar");
                        site=BlockPos.of(Book.get(server).read(Worlds.team(p)).getLong("directSite"));
                    });
                }
            }
            case 8 -> {
                if(!moon||elapsed<45||c==null||c.getEntityData().get(Craft.NAV)!=Craft.DESCENT)return;
                next(mc,CameraType.FIRST_PERSON,false);
                submit(server,id,p->advance(p,LunarDescent.VERTICAL));
            }
            case 9,10,11 -> {
                if(!moon||c==null||c.getEntityData().get(Craft.NAV)!=Craft.DESCENT||elapsed<15)return;
                float h=c.getEntityData().get(Craft.RANGE),v=c.getEntityData().get(Craft.RATE);
                if(scene==9&&age>=890&&h>0&&h<12&&v>0){
                    ClientSmoke.shot(mc,"50-cabina-lunar");
                    next(mc,CameraType.THIRD_PERSON_BACK,false);
                }else if(scene==10&&age>=1010&&h>0&&h<5&&v>0){
                    System.out.println("LUNAR VISUAL vertical tick="+age+" h="+h+" v="+v);
                    ClientSmoke.shot(mc,"51-descenso-lunar");
                    next(mc,CameraType.THIRD_PERSON_BACK,false);
                }else if(scene==11&&age>=LunarDescent.TOUCH+10&&h==0&&v==0){
                    ClientSmoke.shot(mc,"52-contacto");
                    next(mc,CameraType.FIRST_PERSON,true);
                }
            }
            case 12 -> {
                if(!moon||player.isPassenger()||!(mc.level.getBlockEntity(site.south(7)) instanceof Machine m)
                    ||!m.state.getBoolean("directLanded"))return;
                var client=player.position();
                next(mc,CameraType.FIRST_PERSON,true);
                submit(server,id,p->checkExit(p,client));
            }
            case 13 -> {
                // Repetir después de que hayan llegado los paquetes de movimiento de a pie.
                if(elapsed<20)return;
                var client=player.position();
                next(mc,CameraType.FIRST_PERSON,true);
                submit(server,id,p->surface(p,client));
            }
            case 14 -> {
                if(elapsed<65||!moon||player.distanceToSqr(viewpoint)>1)return;
                ClientSmoke.shot(mc,"53-starship-lunar");
                next(mc,CameraType.FIRST_PERSON,true);
            }
            case 15 -> {if(elapsed>=35)finish(mc);}
        }
    }
}
