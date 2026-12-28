package ar.orbital;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static java.lang.Math.*;

/** Órbita de F5 alrededor del casco. El asiento y los controles del piloto quedan intactos. */
@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class FlightCamera {
    private FlightCamera(){}

    // En órbita no hay suelo que limite la inclinación.
    private static final double SPACE=Double.POSITIVE_INFINITY;

    // Sólo interpolar las correcciones de cámara. La rotación normal del ratón
    // debe responder en el mismo fotograma. No conservar entidades entre mundos.
    private record Orbit(int id,boolean front,double tick,float inputYaw,float offset,float tilt){}
    private static Orbit previous;

    // Centro respecto de la entidad, radio de la esfera que contiene el modelo y
    // altura del centro respecto del suelo. Los tres se interpolan al separar etapas.
    private record Frame(double center,double radius,double height){
        double distance(double fov,double aspect){
            // Usar el lado más estrecho también en una ventana vertical. El margen
            // deja lugar para los instrumentos, el movimiento de las aletas y el HUD.
            double tangent=tan(toRadians(fov*.5))*.81*min(1,aspect);
            return radius*max(1.5,hypot(1,1/max(.08,tangent)));
        }
    }

    private static double step(double t,double a,double b){
        double x=Mth.clamp((t-a)/(b-a),0,1);
        return x*x*(3-2*x);
    }

    private static Frame frame(String type,boolean earth,boolean moon,double t,double altitude){
        if(type.equals("dragon_up")&&earth){
            // Durante el embarque el asiento sube con el ascensor de la torre.
            double deck=15.15*step(t,-530,-415)-.52*step(t,-354,-335)-.63*step(t,-335,-305);
            double free=step(t,364,425);
            return new Frame(8.5-deck+6.5*free,10.6+6*(1-step(t,-530,-305))-6.4*free,8.5+altitude);
        }
        if(type.equals("dragon_down")&&earth){
            // Abrir el plano antes de que se tensen las líneas, conservar el ancho
            // de las cuatro velas mientras se pliegan a ambos lados de la cápsula.
            double small=step(t,DragonReturn.DROGUES-30,DragonReturn.DROGUES+10);
            double large=step(t,DragonReturn.MAINS-32,DragonReturn.MAINS+16);
            double fall=step(t,DragonReturn.TOUCH+12,DragonReturn.TOUCH+94);
            double center=1.8+(2.4*small+2.6*large)*(1-fall);
            return new Frame(center,3.9+2.7*small+4.9*large-2*fall,center+altitude);
        }
        if(type.startsWith("dragon_"))return new Frame(1.15,4.4+3*(1-DragonPort.crossing(t)),SPACE);
        if(type.startsWith("ship_"))return new Frame(-6,14.3,SPACE);
        if(type.equals("luna_down")&&!moon){
            // El origen sigue el asiento. El conjunto ocupa de -44 a +10 m.
            // Dejar espacio al chorro y al propulsor libre hasta el reencendido.
            double lift=43*(1-step(t,-540,-400));
            double access=3*(1-step(t,-555,-395));
            double plume=5*step(t,25,130)+5*step(t,StarshipFlight.HANDOFF,StarshipFlight.HANDOFF+410);
            double gap=3*step(t,StarshipFlight.SPLIT-15,StarshipFlight.IGNITION+10);
            double focus=step(t,StarshipFlight.IGNITION+10,StarshipFlight.IGNITION+140);
            double tail=Mth.lerp(focus,plume+gap,-13+7*StarshipFlight.thrust(t));
            return new Frame(-17-tail+lift,29+tail+access,earth?27-tail+altitude:SPACE);
        }
        if(earth)return new Frame(-6,14.5,12+altitude);
        // En la superficie lunar la entidad coincide con el plano de las patas.
        if(moon&&type.equals("luna_up")){
            // Conservar elevador, patas y punta dentro del plano al embarcar.
            // Abrir hacia abajo antes de que arranquen los motores centrales.
            double gear=1-step(t,245,520);
            // En StarshipPlasma la longitud cae con la raíz del empuje.
            // Esperar al final de la estela antes de volver al plano corto.
            double plume=13.5*step(t,170,295)*(1-step(t,1020,1185));
            double center=14+1.9*gear-plume;
            return new Frame(center,16+2*gear+plume,center+altitude);
        }
        double gear=moon?(type.endsWith("_down")?step(t,575,795):1-step(t,255,460)):0;
        if(type.startsWith("lander_"))return new Frame(1.7+.8*gear,3.3+gear,1.7+.8*gear+altitude);
        return new Frame(12+1.9*gear,14.8+1.2*gear,12+1.9*gear+altitude);
    }

    private static double altitude(Craft c,double t){
        var data=c.getEntityData();
        if(c.level().dimension()==Orbital.ORBIT)return SPACE;
        if(data.get(Craft.NAV)!=Craft.DEPARTURE)return max(0,data.get(Craft.RANGE));
        if(LunarAscent.active(c))return LunarAscent.rise(t);
        if(c.level().dimension()==Level.OVERWORLD){
            if(c.type().equals("luna_down"))return StarshipFlight.rise(t);
            int tick=(int)floor(t);
            return min(184,Mth.lerp(t-tick,Launch.rise(tick),Launch.rise(tick+1)));
        }
        double u=max(0,(t-60)/(Craft.duration(c.type(),false)-60));
        return 140*u*u;
    }

    // En el embarque la entidad acompaña al jugador. Compensar el recorrido
    // de la pasarela para que el centro del encuadre siga en el vehículo.
    private static Vec3 boarding(Vec3 center,Craft craft,double t){
        if(t>=0)return center;
        return switch(craft.type()){
            case "luna_down" -> center.add(0,0,-6*(step(t,-600,-540)-step(t,-400,-360)));
            case "dragon_up" -> center.add(-6.5*step(t,-600,-555)+4.95*step(t,-415,-335)+1.55*step(t,-335,-305),0,0);
            case "dragon_down" -> {
                var port=craft.getEntityData().get(Craft.DRAGON_DOCK);
                if(port.isPresent())yield Vec3.atBottomCenterOf(port.get()).add(0,1.15,0);
                // Primer paquete de posición o cámara de la guía sin servidor.
                double remaining=1-DragonPort.crossing(t);
                yield center.add(0,.55*remaining,-4.4*remaining);
            }
            default -> center;
        };
    }

    private static boolean visible(Craft c,Vec3 center,double distance,float pitch,float yaw){
        var eye=center.add(Vec3.directionFromRotation(pitch,yaw).scale(-distance-.25));
        if(min(eye.y,center.y)>c.level().getMaxBuildHeight())return true;
        var hit=c.level().clip(new ClipContext(center,eye,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,c));
        return hit.getType()==HitResult.Type.MISS;
    }

    // Elevar la vista por encima de una ladera en lugar de meter la cámara en
    // el casco. Afinar el primer ángulo libre evita escalones al girar el ratón.
    private static float clear(Craft c,Vec3 center,double distance,float pitch,float yaw){
        if(visible(c,center,distance,pitch,yaw))return pitch;
        float low=pitch;
        for(float delta=5;low<89;delta*=1.7f){
            float high=min(89,low+delta);
            if(visible(c,center,distance,high,yaw)){
                for(int i=0;i<6;i++){
                    float middle=(low+high)/2;
                    if(visible(c,center,distance,middle,yaw))high=middle;
                    else low=middle;
                }
                return high;
            }
            low=high;
        }
        // En el túnel de embarque puede haber techo y paredes en todas las direcciones.
        return pitch;
    }

    // La cabina tiene su propia escala. Al pasar la escotilla el modelo vertical de
    // Minecraft atravesaría el cono inclinado si también se dibujase por fuera.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void crew(RenderPlayerEvent.Pre event){
        var player=event.getEntity();
        if(!(player.getVehicle() instanceof Craft c)||!c.hasPassenger(player))return;
        int t=c.getEntityData().get(Craft.TIME);
        boolean aboard=switch(c.type()){
            case "luna_down" -> t>=-360;
            case "luna_up" -> t>=-360&&!LunarAscent.outside(c);
            case "dragon_up" -> t>=-335;
            case "dragon_down" -> {
                if(t>=-DragonBoarding.COUNTDOWN)yield true;
                var port=c.getEntityData().get(Craft.DRAGON_DOCK);
                // Cortar al ras de la pared, antes de que la visera entre en ella.
                if(port.isPresent())yield Mth.lerp(event.getPartialTick(),c.zOld,c.getZ())<=port.get().getZ()+4.35;
                yield 4.4*DragonPort.crossing(t+event.getPartialTick())>=.9;
            }
            default -> false;
        };
        if(!aboard)return;
        var mc=Minecraft.getInstance();
        // Conservar la previsualización ortográfica del inventario y al copiloto
        // visto desde el otro asiento. El estado del jugador nunca se modifica.
        if(mc.screen!=null&&com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m33()==1f)return;
        var camera=mc.gameRenderer.getMainCamera();
        if(mc.player!=null&&mc.player.getVehicle()==c&&camera.getEntity()==mc.player&&!camera.isDetached()
            &&mc.options.getCameraType().isFirstPerson()
            &&(c.type().startsWith("luna_")||(c.type().equals("dragon_down")?t>=-DragonBoarding.COUNTDOWN:t>=-305)))return;
        event.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void view(ViewportEvent.ComputeCameraAngles event){
        var mc=Minecraft.getInstance();
        var camera=event.getCamera();
        if(camera!=mc.gameRenderer.getMainCamera())return;
        if(mc.player==null||mc.level==null||mc.options.getCameraType().isFirstPerson()
            ||!camera.isDetached()||camera.getEntity()!=mc.player
            ||!mc.player.isAlive()||mc.player.isSpectator()||!(mc.player.getVehicle() instanceof Craft c)
            ||c.level()!=mc.level||!c.isAlive()||!c.sealed()){
            previous=null;
            return;
        }

        float partial=(float)event.getPartialTick();
        double t=DragonDisplay.clock(c,partial);
        var dim=c.level().dimension();
        Frame frame=frame(c.type(),dim==Level.OVERWORLD,dim==Orbital.MOON,t,altitude(c,t));
        var window=mc.getWindow();
        double aspect=window.getWidth()/(double)max(1,window.getHeight());
        double distance=frame.distance(mc.options.fov().get(),aspect);
        // Girar el centro de la nave con el mismo pivote que el casco. Un giro
        // lateral progresivo permite ver el desacople sin bloquear el ratón.
        boolean orbit=dim==Orbital.ORBIT&&c.type().equals("luna_down");
        double inclination=orbit?StarshipFlight.pitch(t):0;
        double angle=toRadians(inclination);
        Vec3 center=new Vec3(Mth.lerp(partial,c.xOld,c.getX()),
            Mth.lerp(partial,c.yOld,c.getY())+frame.center*cos(angle),
            Mth.lerp(partial,c.zOld,c.getZ())+frame.center*sin(angle));
        center=boarding(center,c,t);
        // Camera.setup ya invirtió los ángulos de la vista frontal. Aplicar la
        // misma dirección al desplazamiento y al objetivo también en esa vista.
        boolean front=mc.options.getCameraType().isMirrored();
        double tick=c.tickCount+(double)partial;
        double dt=previous==null?0:tick-previous.tick;
        boolean follow=previous!=null&&previous.id==c.getId()&&previous.front==front&&dt>=0&&dt<3;
        float offset=0;
        if(follow&&t<0){
            // El servidor orienta al pasajero 180° al entrar y salir del ascensor.
            float turn=Mth.wrapDegrees(previous.inputYaw-event.getYaw());
            offset=(previous.offset+(abs(turn)>75?turn:0))*(float)exp(-dt/3);
        }
        float yaw=event.getYaw()+offset-(float)(inclination*65/90);
        if(orbit){
            // Aprovechar el ancho sólo cuando el eje longitudinal es horizontal
            // en pantalla. Al mirar de frente se conserva el margen del morro.
            double horizontal=sin(angle)*sin(toRadians(yaw));
            distance*=1-Mth.clamp(1-1/aspect,0,.33)*horizontal*horizontal;
        }
        float floor=(float)toDegrees(asin(Mth.clamp((2-frame.height)/distance,-1,1)));
        float base=max(floor,event.getPitch());
        float tilt=clear(c,center,distance,base,yaw)-base;
        if(follow)tilt=Mth.lerp((float)exp(-dt/2),tilt,previous.tilt);
        previous=new Orbit(c.getId(),front,tick,event.getYaw(),offset,tilt);
        float pitch=min(90,base+tilt);
        event.setYaw(yaw);
        event.setPitch(pitch);
        camera.setPosition(center.add(Vec3.directionFromRotation(pitch,yaw).scale(-distance)));
    }
}

