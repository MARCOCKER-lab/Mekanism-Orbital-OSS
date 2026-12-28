package ar.orbital;


import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Orbital.MOD,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class Client {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->MenuScreens.register(Orbital.MENU.get(),PanelScreen::new));
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){
        e.registerBlockEntityRenderer(Orbital.MACHINE.get(),Gantry::new);
        e.registerEntityRenderer(Orbital.CRAFT.get(),VehicleRenderer::new);
    }
    static final int STARSHIP_SPLIT=StarshipFlight.SPLIT, DRAGON_SPLIT=364;

    private static Craft passenger(){
        var mc=Minecraft.getInstance();
        return mc.player!=null&&mc.options.getCameraType().isFirstPerson()
            &&mc.player.getVehicle() instanceof Craft c?c:null;
    }
    private static boolean onAxis(Machine pad,Craft c,double reach){
        var center=Frames.axis(pad);
        return pad.getLevel()==c.level()&&Math.abs(c.getX()-center.getX()-.5)<1
            &&Math.abs(c.getZ()-center.getZ()-.5)<reach;
    }
    static boolean insideDragon(Machine pad){
        Craft c=passenger();
        return c!=null&&c.type().equals("dragon_up")&&c.getEntityData().get(Craft.TIME)>=-305&&onAxis(pad,c,1);
    }
    static boolean insideStarship(Machine pad){
        Craft c=passenger();
        // Ocultar el casco opaco al abrir el paso entre el ascensor y el puente.
        return c!=null&&(c.type().equals("luna_down")&&c.getEntityData().get(Craft.TIME)>=-400
            ||c.type().equals("luna_up"))&&onAxis(pad,c,6.5);
    }
    // Craft.advance termina el tramo común a esta altura. Al separarse,
    // el exterior de Dragon pasa del conjunto en ascenso a la entidad tripulada.
    static boolean detached(double time){return time>=DRAGON_SPLIT;}
    // Solo el Falcon se separa sobre la torre. La Starship con Super Heavy
    // conserva el mismo origen para el casco y los motores hasta salir a órbita.
    static void stagePose(PoseStack pose,Machine m,double time,double rise){
        if(time<=0||!Launch.dragon(m.vehicle)){
            pose.translate(0,rise,0);return;
        }
        double ceiling=m.getLevel()==null?184:Mth.clamp(m.getLevel().getMaxBuildHeight()-4-Frames.axis(m).getY()-15,0,184);
        double free=Math.max(0,time-DRAGON_SPLIT);
        double drop=Math.min(ceiling*.45,free*(.095+.0006*free));
        pose.translate(0,Math.min(ceiling,rise)-drop,.0024*free*free);
        double angle=48*Hull.ease((free-8)/108);
        if(angle>0)pose.mulPose(Axis.XP.rotationDegrees((float)angle));
    }
    static final class Gantry implements BlockEntityRenderer<Machine> {
        Gantry(BlockEntityRendererProvider.Context ignored){}
        public boolean shouldRenderOffScreen(Machine m){
            return switch(m.kind()){
                case "controlador","banco","parabola","terminal_iss","terminal_nave" -> true;
                default -> false;
            };
        }
        public int getViewDistance(){return 240;}
        // La orientación del teclado se puede cambiar. El muelle y la nave
        // estacionada conservan siempre su posición en el mundo.
        private static void terminal(Machine m,float partial,PoseStack pose,MultiBufferSource buf,int light){
            var level=m.getLevel();
            var pos=m.getBlockPos();
            if(level==null)return;
            if(m.kind().equals("terminal_iss")&&level.dimension()==Orbital.ORBIT){
                if(m.state.contains("yardView")||m.state.contains("yardPlot"))
                    YardVisual.render(new Hull(pose,buf,Math.max(light,0xb00090)),m,partial);
                var wall=pos.offset(2,1,-1);
                if(!level.hasChunkAt(wall)||!level.getBlockState(wall).is(Orbital.block("orb_revestido")))return;
                // Durante el embarque la entidad sigue al pasajero a través de
                // la esclusa. El casco se queda en el collar hasta T+0, aun en F5.
                Craft boarding=null;
                var area=new AABB(pos.offset(2,0,3)).inflate(8,4,9);
                for(Craft c:level.getEntitiesOfClass(Craft.class,area)){
                    if(c.type().equals("dragon_down")){boarding=c;break;}
                }
                boolean docked=boarding==null?m.state.getBoolean("dragonDocked"):boarding.getEntityData().get(Craft.TIME)<0;
                double time=boarding==null?0:boarding.getEntityData().get(Craft.TIME)+partial;
                double opening=boarding!=null?Hull.clip((-time-32)/(DragonBoarding.CLOSE-32)):
                    m.state.contains("dragonHatch")?Hull.clip((level.getGameTime()+partial-m.state.getLong("dragonHatch"))/DragonBoarding.OPEN):0;
                Hull h=new Hull(pose,buf,Math.max(light,0xb00090));
                h.at(2.5,0,3.5);
                DragonPort.draw(h,docked,opening);
                if(docked&&(boarding==null||boarding!=passenger()||!Minecraft.getInstance().options.getCameraType().isFirstPerson()||time< -DragonBoarding.COUNTDOWN)){
                    h.at(0,0,-7);DragonDisplay.moored(h);h.back();
                }
                h.back();
            }else if(m.kind().equals("terminal_nave")&&level.dimension()==Orbital.MOON
                &&m.state.getBoolean("directLanded")&&m.state.contains("directSite")
                &&pos.equals(BlockPos.of(m.state.getLong("directSite")).south(7))){
                Hull h=new Hull(pose,buf,Math.max(light,0xa00080));
                h.at(.5,0,-6.5);LunarVehicle.parked(h);h.back();
            }
        }
        private static void machine(Machine m,float partial,PoseStack pose,MultiBufferSource buf,int light){
            if(m.kind().equals("parabola")){
                Hull array=new Hull(pose,buf,Math.max(light,0xb00080));
                array.at(.5,1,.5);
                if(m.getLevel()!=null){
                    if(m.live)array.turn(8*Math.sin((m.getLevel().getGameTime()+partial)*.005));
                }
                array.dish();array.back();return;
            }
            if(m.kind().equals("laminador")||m.kind().equals("banco")){WorkshopDisplay.workshop(m,partial,pose,buf,light);return;}
            WorkshopDisplay.render(m,partial,pose,buf,light);
        }
        public void render(Machine m,float partial,PoseStack pose,MultiBufferSource buf,int light,int overlay){
            // El taller gira sobre el centro del bloque. El cohete conserva el eje de la plataforma.
            if(!m.kind().equals("controlador")){
                if(m.kind().equals("terminal_lunar"))CargoDockVisual.draw(m,partial,pose,buf,light);
                if(m.kind().equals("terminal_iss")||m.kind().equals("terminal_nave"))terminal(m,partial,pose,buf,light);
                int steps=Orient.steps(m.getBlockState());
                if(steps==0){machine(m,partial,pose,buf,light);return;}
                pose.pushPose();
                try{
                    pose.translate(.5,0,.5);
                    pose.mulPose(Axis.YP.rotationDegrees(-90*steps));
                    pose.translate(-.5,0,-.5);
                    machine(m,partial,pose,buf,light);
                }finally{pose.popPose();}
                return;
            }
            if(m.work<=0&&m.vehicle.isEmpty()&&!Portico.recovered(m))return;
            Hull h=new Hull(pose,buf,Math.max(light,0xa00080));
            var offset=Frames.axis(m).subtract(m.getBlockPos());
            h.at(offset.getX()+.5,offset.getY()+1,offset.getZ()+.5);
            int f=m.flight;
            double age=m.getLevel()==null?0:Math.min(9,Math.max(0,m.getLevel().getGameTime()-m.receivedAt))+partial;
            double tick=m.progress+(m.live&&!m.paused?age:0);
            boolean lightRocket=Portico.falcon(m),thrust=f>0&&f<540;
            double flight=f>0?f+age:0;
            double rise=thrust?Launch.rise(f)+age*(Launch.rise(f+1)-Launch.rise(f)):0;
            boolean lunar=m.mission.equals("luna"),crew=lunar&&!m.state.getBoolean("autoFlight");
            if(lunar&&thrust){
                StarshipExterior.Departure launch=StarshipExterior.launch(m,flight,partial,crew);
                flight=launch.time();
                rise=launch.rise();
            }
            boolean transferred=crew&&flight>=StarshipFlight.HANDOFF;
            Portico.draw(h,buf,m,lightRocket,tick,flight,rise,transferred,age);
            if(crew&&m.countdown>0)Lift.draw(h,m,partial);
            if(thrust&&(!transferred||flight<=245)){
                stagePose(pose,m,flight,rise);
                Plume plume=new Plume(pose,buf,flight,lightRocket);
                if(!transferred)plume.flames();
                plume.vapor(rise);
            }
            h.back();
        }
    }
    // Elevador telescópico de tripulación. DirectFlight.lift parte un metro
    // sobre la base y deja el piso de la cabina a 26 + 18 m, sobre el eje Z=6.
    private static final class Lift {
        private static final int STEEL=0x697b85, EDGE=0x364650, READY=0x73ffd2, AMBER=0xffd377, LAMP=0xfff9eb;
        private static double step(double time,double start,double end){return Hull.ease((time-start)/(end-start));}
        private static void draw(Hull h,Machine m,float partial){
            double t=DragonTower.clock(m,0);
            Craft rider=passenger();
            boolean aboard=rider!=null&&rider.type().equals("luna_down")&&onAxis(m,rider,6.5);
            if(aboard)t=rider.getEntityData().get(Craft.TIME)+partial;
            double ascent=step(t,-540,-400)-step(t,-325,-185);
            double height=1+43*ascent;
            // Seguir al pasajero incluso si la interpolación local de la entidad
            // llega un fotograma más tarde que el paquete del controlador.
            if(aboard&&t>=-540&&t< -360)
                height=Mth.clamp(Mth.lerp(partial,rider.yOld,rider.getY())-Frames.axis(m).getY()-1,1,44);
            double gate=step(t,-413,-400)-step(t,-356,-344);
            double bridge=step(t,-420,-400)-step(t,-348,-327);
            int lamp=gate>.99||t< -540?READY:AMBER;
            h.at(0,0,6);
            for(int side=-1;side<=1;side+=2){
                h.box(.81*side,.11,0,.47,.22,1.32,EDGE);
                h.box(.81*side,.235,0,.39,.064,1.21,Hull.SAFETY);
                // Nueve camisas encastradas, con un collar y una guía por sección.
                for(int i=0;i<9;i++){
                    double y=(height-.28)/9,w=.37-i*.025;
                    h.box(.81*side,.22+y*(i+.5),0,w,y+.035,w,i%2==0?STEEL:Hull.AL);
                    h.box(.81*side,.22+y*(i+1),0,w+.045,.075,w+.045,EDGE);
                    if(y>.28)h.box(.81*side,.22+y*(i+1)-.11,w*.5,.087,.105,.018,Hull.SAFETY);
                }
            }
            h.at(0,height,0);
            h.box(0,-.062,0,2.06,.153,1.25,EDGE);
            h.box(0,.022,0,1.94,.034,1.19,STEEL);
            h.box(0,2.405,0,2.04,.14,1.23,EDGE);
            h.box(0,2.322,0,1.32,.03,.53,LAMP);
            h.box(0,2.392,.622,.84,.066,.036,lamp);
            for(int side=-1;side<=1;side+=2){
                double x=side*.921;
                for(int end=-1;end<=1;end+=2)h.box(x,1.18,end*.55,.129,2.36,.114,EDGE);
                h.box(x,.44,0,.114,.88,1.09,Hull.AL);
                h.box(x,.893,0,.16,.095,1.14,Hull.SAFETY);
                h.box(x,2.243,0,.148,.23,1.15,STEEL);
                h.box(side*.822,2.201,0,.062,.057,.82,LAMP);
                h.box(side*.675,.047,0,.048,.022,1.09,lamp);
                barrier(h,side,.561,step(t,-542,-528)-step(t,-185,-166));
                barrier(h,side,-.56,1-gate);
                // Indicador de altura, visible desde ambos lados del ascensor.
                h.box(side*.78,1.252,-.547,.168,.631,.155,Hull.DARK);
                for(int i=0;i<6;i++)
                    h.box(side*.78,1.04+.087*i,-.462,.117,.054,.025,ascent*6>i?READY:STEEL);
            }
            h.back();h.back();
            if(bridge>.001){
                h.at(0,44,5.39);
                h.box(0,-.054,-bridge*.42,1.8,.14,bridge*.86,STEEL);
                for(int side=-1;side<=1;side+=2){
                    h.box(side*.869,.5,-bridge*.42,.095,1.02,bridge*.86,EDGE);
                    h.box(side*.869,1.03,-bridge*.42,.114,.09,bridge*.86,Hull.SAFETY);
                    h.box(side*.677,.033,-bridge*.42,.036,.041,bridge*.86,lamp);
                }
                h.back();
            }
            if(aboard&&t>=-400&&t< -360)passage(h);
        }
        private static void barrier(Hull h,int side,double z,double closure){
            if(closure<=.001)return;
            double span=.863*closure;
            h.box(side*(.87-span*.5),.982,z,span,.11,.052,Hull.SAFETY);
            h.box(side*(.87-span*.5),.589,z,span,.07,.052,STEEL);
            h.box(side*(.87-span),.78,z,.055,.479,.086,EDGE);
        }
        private static void passage(Hull h){
            h.at(0,44,0);
            h.box(0,-.071,1.65,2.41,.153,5.86,EDGE);
            h.box(0,2.49,1.65,2.41,.16,5.86,Hull.WHITE);
            h.box(0,1.2,-1.24,2.41,2.41,.15,Hull.WHITE);
            h.box(0,1.43,-1.145,1.86,1.34,.115,STEEL);
            h.box(0,1.43,-1.083,1.69,1.18,.036,EDGE);
            for(int side=-1;side<=1;side+=2){
                h.box(side*1.15,1.21,1.65,.16,2.42,5.86,Hull.WHITE);
                h.box(side*1.032,.94,1.65,.109,.084,5.86,STEEL);
                h.box(side*.69,.021,1.65,.034,.03,5.86,READY);
                h.box(side*.413,1.43,-1.059,.745,1.04,.058,Hull.AL);
                h.box(side*.413,1.77,-1.017,.496,.069,.032,READY);
                for(int i=0;i<4;i++){
                    double z=4.43-1.51*i;
                    h.box(side*.985,1.21,z,.103,2.42,.14,STEEL);
                    h.box(side*.709,2.38,z,.474,.085,.134,LAMP);
                    h.box(side*.935,1.83,z,.034,.48,.069,READY);
                }
            }
            h.back();
        }
    }

    static final class VehicleRenderer extends EntityRenderer<Craft>{
        VehicleRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=.75f;}
        public ResourceLocation getTextureLocation(Craft c){return Hull.TEXTURE;}
        public boolean shouldRender(Craft c,Frustum f,double x,double y,double z){return c.sealed()||c.payload()||super.shouldRender(c,f,x,y,z);}
        public void render(Craft c,float yaw,float partial,PoseStack pose,MultiBufferSource buf,int light){
            boolean launch=c.type().equals("luna_down")&&(c.level().dimension()==Level.OVERWORLD||c.level().dimension()==Orbital.ORBIT);
            Hull h=new Hull(pose,buf,launch?Math.max(light,0xa00080):light);h.at(0,0,0);
            if(c.payload()){
                h.turn(-yaw);
                YardVisual.free(h,c,partial);
            }else if(!c.sealed()){h.turn(-yaw);h.ground(c,partial);}
            else if(c==passenger()&&!LunarAscent.outside(c))interior(new Hull(pose,buf,LightTexture.pack(10,9)),c,yaw,partial);
            else{
                if(!launch)h.turn(-yaw);
                exterior(h,c,partial,buf);
                if(c.type().equals("dragon_down"))DragonDisplay.entryGlow(h,c,partial,buf);
            }
            h.back();super.render(c,yaw,partial,pose,buf,light);
        }

        private static void interior(Hull h,Craft c,float yaw,float partial){
            int time=c.getEntityData().get(Craft.TIME);
            String type=c.type();
            if(type.equals("dragon_up")&&time< -305||type.equals("luna_down")&&time< -360)return;
            var mc=Minecraft.getInstance();
            // El pasajero y la entidad pueden recibir posiciones en ticks diferentes.
            // Anclar el interior al ojo evita que el mamparo cruce la cámara al atracar.
            var eye=mc.gameRenderer.getMainCamera().getPosition();
            h.pose.translate(eye.x-Mth.lerp(partial,c.xOld,c.getX()),
                             eye.y-Mth.lerp(partial,c.yOld,c.getY()),
                             eye.z-Mth.lerp(partial,c.zOld,c.getZ()));
            h.turn(-yaw);
            if(type.equals("dragon_down")&&time< -DragonBoarding.COUNTDOWN){
                DragonPort.tunnel(h,time+partial);return;
            }
            // El origen exterior de Dragon se desplaza al escudo en reentrada.
            // El ojo sigue en la misma posición respecto del asiento y la consola.
            h.pose.translate(-c.seatX(mc.player),-Craft.CABIN_FLOOR-mc.player.getEyeHeight(),0);
            if(type.startsWith("dragon_"))DragonCabin.draw(h,c,partial);
            else if(type.startsWith("luna_")||type.startsWith("ship_"))starship(h,c,partial);
            else cockpit(h,c);
        }

        private static void exterior(Hull h,Craft c,float partial,MultiBufferSource buf){
            boolean earth=c.level().dimension()==Level.OVERWORLD;
            double time=DragonDisplay.clock(c,partial);
            switch(c.type()){
                case "dragon_up" -> {
                    if(!earth||detached(time))DragonDisplay.render(h,c,partial);
                }
                case "dragon_down" -> {
                    if(c.getEntityData().get(Craft.TIME)>=0)DragonDisplay.render(h,c,partial);
                }
                case "luna_down","luna_up" -> {
                    if(c.level().dimension()==Orbital.MOON){
                        LunarVehicle.render(h,c,partial);
                        LunarVehicle.plasma(h,c,partial,buf);
                    }else if(c.type().equals("luna_down")){
                        boolean orbit=c.level().dimension()==Orbital.ORBIT;
                        if(orbit||earth&&time>=StarshipFlight.HANDOFF)
                            StarshipExterior.render(h,buf,time,orbit);
                    }
                    // El regreso a la Tierra usa los brazos y el origen de la torre.
                }
                case "ship_out","ship_back" -> {h.pose.translate(0,-18,0);h.heavy(true,1800,false);}
                case "lander_down","lander_up" -> {
                    LunarVehicle.lander(h,c,partial);
                    if(c.level().dimension()==Orbital.MOON)LunarVehicle.plasma(h,c,partial,buf);
                }
            }
        }

        private static final int STEEL=0x637277, RIM=0x384448, GRAPHITE=0x161f22, LCD=0x0a181b,
            UNLIT=0x244247, TEAL=0x73ffd2, CYAN=0x82faff, AMBER=0xffd377, RED=Hull.EMISSIVE|0xff6749;

        // Puente de Starship. La consola baja deja ver el horizonte por delante
        // y las ventanas laterales llegan al suelo para comprobar el descenso.
        private static void starship(Hull h,Craft c,float partial){
            int nav=c.getEntityData().get(Craft.NAV);
            double t=DragonDisplay.clock(c,partial);
            boolean preparing=t<0;
            int signal=nav==Craft.BLOCKED?RED:preparing?AMBER:TEAL;
            double lock=Hull.ease((t+351)/37);
            h.box(0,-.084,0,4.4,.19,3.84,RIM);
            h.box(0,.014,0,3.91,.032,3.52,STEEL);
            h.box(0,2.81,0,4.4,.18,3.84,Hull.WHITE);
            h.box(0,1.362,-1.86,4.4,2.74,.16,Hull.WHITE);
            h.box(0,1.35,-1.758,2.61,2.7,.129,STEEL);
            h.box(0,1.35,-1.689,2.4,2.57,.037,GRAPHITE);
            h.box(0,.516,1.841,4.38,1.041,.154,Hull.AL);
            h.box(0,1.02,1.78,4.33,.143,.193,GRAPHITE);
            h.box(0,2.653,1.781,4.33,.181,.234,STEEL);
            h.box(0,2.538,1.72,4.14,.069,.149,GRAPHITE);
            h.box(0,2.492,1.667,2.67,.034,.041,0xfff9eb);
            for(int side=-1;side<=1;side+=2){
                double x=side*.38;
                h.box(side*.57,1.343,-1.645,1.097,2.45,.063,Hull.AL);
                h.box(side*.57,1.867,-1.59,.648,.41,.068,GRAPHITE);
                h.box(side*.57,1.867,-1.543,.558,.32,.041,Hull.GLASS);
                h.box(side*.24,1.381,-1.581,.23,.044,.078,signal);
                h.box(2.108*side,1.33,-1.339,.163,2.73,1.034,Hull.WHITE);
                h.box(2.11*side,.2,.48,.176,.41,2.77,STEEL);
                h.box(2.11*side,.42,.48,.195,.084,2.77,GRAPHITE);
                h.box(2.11*side,2.587,.48,.176,.27,2.77,Hull.AL);
                h.box(2.019*side,2.434,.48,.135,.096,2.77,GRAPHITE);
                h.box(1.712*side,2.705,.024,.102,.088,3.23,0xfff9eb);
                for(int i=0;i<2;i++){
                    double post=side*(1.384+i*.708);
                    h.box(post,1.807,1.769,.113,1.614,.156,GRAPHITE);
                    h.box(post,1.807,1.657,.061,1.568,.103,Hull.AL);
                }
                h.box(side*1.266,.689,1.442,.718,1.19,.481,RIM);
                h.box(side*1.266,1.197,1.381,.706,.124,.545,Hull.AL);
                h.box(side*1.439,1.271,1.271,.263,.031,.109,signal);
                // Los arneses se cierran sobre los dos puestos después del acceso.
                h.box(x,.286,.01,.693,.486,.71,GRAPHITE);
                h.box(x,1.061,-.451,.692,1.636,.271,RIM);
                h.box(x,1.683,-.322,.491,.436,.152,GRAPHITE);
                for(int belt=-1;belt<=1;belt+=2){
                    h.at(x+.246*belt,1.49,-.28);
                    h.pitch(-48*(1-lock));
                    h.box(0,-.451,.068,.075,.94,.077,GRAPHITE);
                    h.box(0,-.812,.118,.097,.14,.042,lock<1?AMBER:STEEL);
                    h.back();
                }
            }
            h.box(0,.559,1.54,2.12,1.107,.47,RIM);
            h.at(0,1.126,1.356);h.pitch(24);
            h.box(0,0,0,2.657,.42,.135,STEEL);
            h.box(0,0,-.052,2.577,.353,.054,GRAPHITE);
            h.box(0,.201,-.039,2.71,.046,.137,Hull.AL);
            instruments(h,c);
            h.back();
        }

        private static void cockpit(Hull h,Craft c){
            // Ventanilla corrida. El cono frontal incluye el eje de los paneles
            // solares de la ISS, también desde la plaza del acompañante.
            h.box(0,2.71,0,3.22,.14,2.94,Hull.WHITE);
            h.box(0,-.13,0,3.22,.22,2.94,Hull.DARK);
            h.box(0,2.59,1.31,3.1,.17,.23,STEEL);
            h.box(0,2.51,1.22,2.92,.045,.11,GRAPHITE);
            h.box(0,2.566,1.184,2.56,.036,.034,Hull.AL);
            for(int s=-1;s<=1;s+=2){
                h.box(s*1.56,1.3,0,.12,2.71,2.88,Hull.WHITE);
                h.box(s*1.478,1.83,1.248,.22,1.52,.216,STEEL);
                h.box(s*1.342,1.86,1.171,.066,1.37,.11,GRAPHITE);
                h.box(s*1.446,1.86,1.125,.073,1.19,.051,Hull.AL);
                h.box(s*1.17,1.23,-1.47,.76,2.8,.15,Hull.AL);
                h.box(s*1.29,.7,1.22,.52,1.36,.39,RIM);
                h.box(s*1.26,1.295,1.205,.43,.083,.39,STEEL);
            }
            h.box(0,.39,-1.47,1.58,.98,.15,Hull.AL);
            h.box(0,2.44,-1.47,1.58,.43,.15,Hull.DARK);
            h.box(0,.56,1.37,2.43,1.28,.29,GRAPHITE);
            h.at(0,1.208,1.323);h.pitch(21);
            h.box(0,0,0,2.45,.272,.11,STEEL);
            h.box(0,0,-.044,2.39,.244,.053,RIM);
            h.box(0,.135,-.017,2.51,.034,.144,Hull.DARK);
            h.box(0,.128,-.092,2.29,.014,.012,Hull.AL);
            instruments(h,c);
            h.back();
        }

        // Las cifras y los nombres quedan en CabinHud. Los instrumentos
        // físicos muestran alcance, velocidad y avance del tramo activo.
        private static void instruments(Hull h,Craft c){
            var data=c.getEntityData();
            int nav=data.get(Craft.NAV),age=data.get(Craft.TIME);
            double range=data.get(Craft.RANGE),rate=data.get(Craft.RATE);
            boolean dock=nav==Craft.APPROACH,stop=nav==Craft.BLOCKED;
            int leg=dock?Craft.dockLeg(age):0;
            boolean hold=leg==1||leg==3||leg==5;
            int light=stop?RED:hold?AMBER:leg==8?TEAL:CYAN;
            int total=Craft.duration(c.type(),nav!=Craft.DEPARTURE);
            double route=Hull.clip((double)age/total);
            int from=dock&&leg>0?Craft.nextTick(leg-1):0;
            int to=dock?Craft.nextTick(leg):total;
            double phase=Hull.clip((double)(age-from)/(to-from));
            double reach=range<0?route:1-Hull.clip(Math.log1p(range)/Math.log1p(dock?220:125));
            // En contacto y durante la igualación el cierre ya mide cero.
            // La barra derecha pasa a indicar tiempo cumplido de esa maniobra.
            double value=nav==Craft.DEPARTURE||leg>=7?phase:Hull.clip(Math.sqrt(Math.max(0,rate)/8));
            gauge(h,.51,stop?0:reach,route,light);
            gauge(h,-.51,stop?0:value,phase,leg==7?AMBER:light);
            h.box(0,0,-.077,.225,.199,.031,GRAPHITE);
            h.box(0,0,-.096,.197,.172,.012,LCD);
            double gap=dock?.053*Hull.clip(range/5)+.014*(leg>=8?0:leg==7?1-phase:1):.057;
            for(int s=-1;s<=1;s+=2){
                h.box(s*(gap+.023),0,-.108,.013,.084,.01,light);
                h.box(s*(gap+.014), .042,-.108,.031,.012,.01,light);
                h.box(s*(gap+.014),-.042,-.108,.031,.012,.01,light);
            }
            h.box(0,0,-.109,.018,.018,.014,stop?RED:leg>=7?TEAL:Hull.WHITE);
            // Una hilera por puesto. El segmento activo sigue las lecturas
            // del servidor incluso durante las esperas a 200, 30 y 5 metros.
            int stage=dock?leg:Math.min(8,(int)(route*9));
            for(int s=-1;s<=1;s+=2){
                double x=s*1.032;
                h.box(x,0,-.078,.25,.198,.025,GRAPHITE);
                for(int i=0;i<9;i++){
                    int color=stop?RED:i<stage?TEAL:i==stage?(age/10%2==0?0xfff9eb:light):UNLIT;
                    h.box(x-.068*(i%3-1),.054*(1-i/3),-.096,.052,.031,.016,color);
                }
            }
        }

        private static void gauge(Hull h,double x,double value,double progress,int color){
            h.at(x,0,-.086);
            h.box(0,0,0,.733,.202,.033,GRAPHITE);
            h.box(0,0,-.019,.695,.168,.012,LCD);
            for(int i=0;i<14;i++){
                int section=value*14>i?color:UNLIT;
                h.box((6.5-i)*.046,.023,-.03,.038,.049,.008,section);
            }
            h.box(0,-.045,-.03,.642,.016,.008,UNLIT);
            if(progress>0)h.box(.321*(1-progress),-.045,-.036,.642*progress,.016,.006,color);
            for(int s=-1;s<=1;s+=2)h.box(s*.358,.068,-.022,.013,.014,.01,Hull.AL);
            h.back();
        }
    }
}
