package ar.orbital;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static java.lang.Math.*;

/** Sonidos internos y respuesta del asiento. Sólo existe una mezcla para el pasajero local. */
@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class FlightFeedback {
    private static FlightFeedback active;
    private final Craft craft;
    private Loop fan,frame;
    private SoundInstance cue;
    private int lastAge,mode,elapsed;
    private double previous,shake;

    private FlightFeedback(Craft craft){
        this.craft=craft;
        lastAge=craft.getEntityData().get(Craft.TIME);
        mode=craft.getEntityData().get(Craft.NAV);
    }

    // Las dos fuentes viajan con el oído, incluso con F5. Nunca se emiten desde el mundo.
    private static final class Loop extends AbstractTickableSoundInstance {
        Loop(String name,double pitch){
            super(Orbital.sounds.get(name).get(),SoundSource.PLAYERS,SoundInstance.createUnseededRandom());
            relative=true;attenuation=Attenuation.NONE;looping=true;
            this.pitch=(float)pitch;volume=.001f;
        }
        void tune(double gain,double speed){
            volume+=(float)((gain-volume)*.38);
            pitch+=(float)((speed-pitch)*.21);
        }
        @Override public void tick(){
            if(active==null||(active.fan!=this&&active.frame!=this))stop();
        }
        void end(SoundManager manager){stop();manager.stop(this);}
    }

    private static Craft passenger(Minecraft mc){
        if(mc.level==null||mc.player==null||mc.getCameraEntity()!=mc.player||mc.isPaused()||mc.getOverlay()!=null
            ||!mc.player.isAlive()||mc.player.isSpectator())return null;
        return mc.player.getVehicle() instanceof Craft c&&c.level()==mc.level&&c.isAlive()&&c.sealed()?c:null;
    }
    private void silence(SoundManager manager){
        if(fan!=null)fan.end(manager);
        if(frame!=null)frame.end(manager);
        if(cue!=null)manager.stop(cue);
        fan=frame=null;cue=null;
    }
    private static void reset(){
        if(active==null)return;
        active.silence(Minecraft.getInstance().getSoundManager());
        active=null;
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event){
        if(event.getLevel().isClientSide()&&active!=null&&active.craft.level()==event.getLevel())reset();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){reset();}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        var c=passenger(mc);
        if(active!=null&&active.craft!=c)reset();
        if(c==null)return;
        if(active==null)active=new FlightFeedback(c);
        active.update(mc);
    }

    private void playCue(SoundManager manager,String name,float volume,float pitch){
        if(cue!=null)manager.stop(cue);
        cue=new SimpleSoundInstance(Orbital.sounds.get(name).get().getLocation(),SoundSource.PLAYERS,
            volume,pitch,SoundInstance.createUnseededRandom(),false,0,SoundInstance.Attenuation.NONE,0,0,0,true);
        manager.play(cue);
    }
    private boolean crossed(int nav,int age,int milestone){
        return mode==nav&&lastAge<milestone&&age>=milestone&&age-lastAge<=20;
    }
    private void update(Minecraft mc){
        var manager=mc.getSoundManager();
        var data=craft.getEntityData();
        int age=data.get(Craft.TIME),nav=data.get(Craft.NAV);
        // Sólo cruzar el hito con datos del servidor. Reanudar una partida o volver
        // a la ventana después del contacto no debe repetir el golpe de las patas.
        boolean touch=nav==Craft.DESCENT&&moon(craft.type())&&crossed(nav,age,LunarDescent.TOUCH);
        boolean outbound=nav==Craft.DEPARTURE&&craft.type().equals("luna_down");
        boolean separate=outbound&&crossed(nav,age,StarshipFlight.SPLIT);
        boolean ignite=outbound&&crossed(nav,age,StarshipFlight.IGNITION);
        boolean returnLift=nav==Craft.DEPARTURE&&LunarAscent.active(craft)&&age>=0;
        boolean winch=returnLift&&crossed(nav,age,20);
        boolean latch=returnLift&&crossed(nav,age,120);
        boolean pods=returnLift&&crossed(nav,age,LunarAscent.IGNITION);
        boolean central=returnLift&&crossed(nav,age,200);
        elapsed=age==lastAge&&mode==nav?elapsed+1:0;
        lastAge=age;mode=nav;
        // Los datos de navegación llegan cada cinco ticks. No anticipar un cambio de fase.
        int t=age+(age<0?0:min(4,elapsed));
        if(outbound){
            if(age<StarshipFlight.SPLIT)t=min(t,StarshipFlight.SPLIT-1);
            else if(age<StarshipFlight.IGNITION)t=min(t,StarshipFlight.IGNITION-1);
        }
        if(returnLift){
            if(age<LunarAscent.IGNITION)t=min(t,LunarAscent.IGNITION-1);
            else if(age<200)t=min(t,199);
        }
        var mix=nav==Craft.BLOCKED||elapsed>12?IDLE:returnLift?lunarAscent(t):profile(craft.type(),nav,t);
        previous=shake;
        shake=mix.shake;
        if(mc.options.getSoundSourceVolume(SoundSource.PLAYERS)<=0||mc.options.getSoundSourceVolume(SoundSource.MASTER)<=0){
            silence(manager);return;
        }
        // Si se recargó el dispositivo, volver a crear sólo las fuentes perdidas.
        boolean check=craft.tickCount%20==0;
        if(fan==null||check&&!manager.isActive(fan)){
            fan=new Loop("cabin",1);manager.play(fan);
        }
        double boarding=returnLift?rise(t,LunarAscent.ENTER,25):age>=0?1:switch(craft.type()){
            case "luna_down" -> rise(t,-385,25);
            case "dragon_up" -> rise(t,-345,40);
            default -> rise(t,-120,65);
        };
        fan.tune((.15+.25*boarding)*(1-.45*mix.drive),.92+.09*boarding+.03*mix.drive);
        if(mix.drive>0){
            if(frame==null||check&&!manager.isActive(frame)){
                frame=new Loop("thrust",mix.pitch);manager.play(frame);
            }
            frame.tune(.81*mix.drive,mix.pitch);
        }else if(frame!=null){
            frame.end(manager);frame=null;
        }
        if(touch)playCue(manager,"settle",.95f,.82f);
        // El actuador libera las etapas en menos de dos segundos. No usar
        // "lock", que anuncia el cierre de las sujeciones en los subtítulos.
        else if(separate)playCue(manager,"motor",.61f,1.20f);
        else if(ignite)playCue(manager,"start",.31f,1.10f);
        else if(winch)playCue(manager,"winch",.51f,1);
        else if(latch)playCue(manager,"lock",.53f,1.15f);
        else if(pods)playCue(manager,"start",.34f,1.68f);
        else if(central)playCue(manager,"start",.42f,.93f);
    }

    private record Mix(double drive,double pitch,double shake){}
    private static final Mix IDLE=new Mix(0,1,0);
    private static boolean moon(String type){return type.equals("lander_down")||type.equals("luna_down");}
    private static double rise(int t,int start,int length){
        double x=max(0,min(1,(t-start)/(double)length));
        return x*x*(3-2*x);
    }
    private static double kick(int t,int at){
        return t<at?0:1-rise(t,at,13);
    }
    private static Mix starship(int t){
        // Se atenúa la vibración transmitida por Super Heavy al salir de la
        // atmósfera. Entre el corte y el encendido sólo queda la ventilación.
        if(t<StarshipFlight.SPLIT){
            double air=1-rise(t,400,StarshipFlight.EARTH_END-400);
            double boost=StarshipFlight.boost(t);
            return new Mix(boost*(.63+.32*air),1.01+.12*air,boost*(.31+.55*air));
        }
        if(t<StarshipFlight.IGNITION)return new Mix(0,1,.68*kick(t,StarshipFlight.SPLIT));
        double thrust=StarshipFlight.thrust(t);
        double load=1-rise(t,StarshipFlight.IGNITION+25,100);
        return new Mix(thrust*(.62+.17*load),1.19-.20*load,
            thrust*(.24+.27*load)+.39*kick(t,StarshipFlight.IGNITION));
    }
    private static Mix lunarAscent(int t){
        if(t<LunarAscent.IGNITION)return new Mix(0,1,.1*kick(t,20)+.14*kick(t,92)+.19*kick(t,120));
        // Los dos grupos comparten un único bucle de casco. El empuje central
        // baja el tono y toma el relevo cuando se repliegan los laterales.
        double side=LunarAscent.power(t),main=LunarAscent.main(t);
        double drive=.63*side+(.74-.4*side)*main;
        double shake=.39*side+.26*main+.28*kick(t,LunarAscent.IGNITION)
            +.25*kick(t,LunarAscent.LIFTOFF)+.34*kick(t,200);
        return new Mix(drive,1.18-.28*main,shake);
    }
    private static Mix profile(String type,int nav,int t){
        if(t<0){
            if(type.equals("dragon_down"))return new Mix(0,1,.21*kick(t,-44));
            if(type.equals("luna_down"))return new Mix(0,1,.16*kick(t,-360));
            double lift=rise(t,-530,12)*(1-rise(t,-430,15));
            return new Mix(.21*lift,1.3,.16*lift+.23*kick(t,-415)+.28*kick(t,-205));
        }
        if(nav==Craft.APPROACH){
            // Hay tres esperas sin empuje y dos cierres mecánicos en el puerto.
            int leg=Craft.dockLeg(t);
            if(leg>=7)return new Mix(0,1,.55*kick(t,1640)+.33*kick(t,1730));
            if((leg&1)!=0)return IDLE;
            int start=leg==0?0:Craft.nextTick(leg-1);
            double pulse=rise(t,start,7)*(1-rise(t,Craft.nextTick(leg)-16,16));
            double load=pulse*(.16+.20*(1-rise(t,start+12,32)));
            return new Mix(load,1.23,.46*load);
        }
        if(type.equals("dragon_down")){
            if(nav==Craft.DEPARTURE){
                double burn=rise(t,DragonReturn.BURN,15)*(1-rise(t,DragonReturn.BURN_END-12,12));
                double push=rise(t,14,10)*(1-rise(t,DragonReturn.UNDOCK,30));
                return new Mix(.61*burn+.26*push,1.12,.49*burn+.16*push+.47*kick(t,DragonReturn.TRUNK)
                    +.18*kick(t,DragonReturn.CONE+44));
            }
            double heat=rise(t,0,126)*(1-rise(t,215,DragonReturn.DROGUES-215));
            double air=(1-.55*rise(t,DragonReturn.MAINS,90))*(1-rise(t,DragonReturn.TOUCH-35,35));
            return new Mix(.65*heat+.22*air,1.27+.29*heat,.64*heat+.09*air
                +.55*kick(t,DragonReturn.DROGUES)+.78*kick(t,DragonReturn.MAINS)+.87*kick(t,DragonReturn.TOUCH));
        }
        if(nav==Craft.DESCENT){
            if(moon(type)){
                // Frenado, aproximación lateral y reducción de potencia al apoyar las patas.
                double approach=rise(t,LunarDescent.APPROACH-70,110);
                double vertical=rise(t,LunarDescent.VERTICAL-35,75);
                double throttle=(.83-.41*approach+.24*vertical-.32*rise(t,965,155))
                    *(1-rise(t,LunarDescent.TOUCH-9,9));
                return new Mix(throttle,1.02-.23*approach+.31*vertical,
                    .69*throttle+.92*kick(t,LunarDescent.TOUCH));
            }
            // Regreso al pórtico terrestre. Captura y apoyo ya tienen sonido exterior.
            double brake=rise(t,120,108),burn=(.62+.29*brake)*(1-rise(t,360,40));
            return new Mix(burn,1.32-.54*brake,.78*burn+.78*kick(t,400)+.41*kick(t,520));
        }
        if(type.equals("luna_down")&&nav==Craft.DEPARTURE&&t>=400)return starship(t);
        if(nav==Craft.DEPARTURE&&(type.equals("luna_up")||type.equals("lander_up"))){
            // El servomotor de la plataforma se oye hasta cerrar el elevador.
            // Seguir el mismo régimen que las toberas de LunarVehicle.surface.
            double burn=rise(t,44,16)*(1-rise(t,450,90));
            return new Mix(.66*burn,.79+.34*rise(t,60,275),.52*burn+.10*kick(t,60));
        }
        boolean ground=type.equals("dragon_up")||type.equals("luna_down");
        double ignition=rise(t,0,ground?48:25),cruise=rise(t,450,90);
        double thrust=ignition*(1-cruise);
        // Al despegar de la Tierra se oyen primero las fuentes existentes de la
        // plataforma. El casco cobra protagonismo a medida que nos alejamos.
        double load=thrust*(ground?.28+.67*rise(t,90,84):.66)+.15*cruise;
        return new Mix(load,.79+.34*rise(t,60,275)-.25*cruise,
            thrust*(ground?.86:.52)+.10*kick(t,60)+.25*kick(t,540)+.035*cruise);
    }

    @SubscribeEvent public static void view(ViewportEvent.ComputeCameraAngles event){
        var mc=Minecraft.getInstance();
        if(active==null||event.getCamera()!=mc.gameRenderer.getMainCamera()||event.getCamera().getEntity()!=mc.player
            ||passenger(mc)!=active.craft||mc.screen!=null||mc.player.isScoping()||!mc.options.bobView().get())return;
        double scale=min(mc.options.screenEffectScale().get(),mc.options.damageTiltStrength().get());
        double u=event.getPartialTick(),t=active.craft.tickCount+u;
        double amp=scale*(active.previous+(active.shake-active.previous)*u);
        if(!mc.options.getCameraType().isFirstPerson())amp*=.67;
        if(amp<=0)return;
        // Desplazamiento angular acotado. No mover la cámara ni girar la entidad.
        event.setPitch(event.getPitch()+(float)(amp*(.16*sin(1.24*t)+.075*sin(2.31*t))));
        event.setYaw(event.getYaw()+(float)(amp*(.068*sin(1.61*t)+.035*cos(.93*t))));
        event.setRoll(event.getRoll()+(float)(amp*(.19*sin(.76*t)+.081*cos(1.93*t))));
    }
}
