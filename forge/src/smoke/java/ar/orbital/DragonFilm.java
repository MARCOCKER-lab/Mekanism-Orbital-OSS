package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static java.lang.Math.*;

/** Misión tripulada resumida. Las entidades de rodaje sólo existen en el cliente de prueba.
 * El mundo contiene la línea Falcon, los módulos de la ISS y una costa para la recuperación. */
final class DragonFilm implements Studio.Scene {
    private static final String TEAM="studio_dragon";
    private static final int EARTH_X=1024, ORBIT_X=8192, DISH_X=39;
    private static final BlockPos ISS=new BlockPos(ORBIT_X,128,0);
    private static final Vec3 HUB=Vec3.atBottomCenterOf(ISS), PORT=HUB.add(0,0,-7);
    private BlockPos control,terminal;
    private Vec3 pad,site,top,shore;
    private CompoundTag returnPanel;
    private PanelScreen terminalScreen;
    private Craft craft;
    private ArmorStand pilot;
    private boolean station,home,rider;
    private int emitted=-1,warmPad,warmLake;

    public String name(){return "dragon";}
    public int seconds(){return 84;}

    private static void observer(ServerPlayer p,ServerLevel l,Vec3 anchor){
        p.getAbilities().flying=true;p.onUpdateAbilities();
        p.teleportTo(l,anchor.x,l.getMaxBuildHeight()-12,anchor.z,0,30);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }

    public void start(MinecraftServer server,ServerPlayer p){
        var l=server.overworld();
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
        l.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,server);
        l.setDayTime(2200);
        var agency=Book.get(server).read(TEAM);
        agency.putInt("x",ORBIT_X);
        // El jugador aún está en el origen. getHeight devuelve el mínimo
        // de la dimensión si no se generó antes el chunk de la plataforma.
        l.getChunk(EARTH_X>>4,0);
        var o=new BlockPos(EARTH_X,l.getHeight(Heightmap.Types.MOTION_BLOCKING,EARTH_X,0),0);
        control=o.south(7);pad=Vec3.atBottomCenterOf(o.above());
        agency.putLong("dragonHome",control.asLong());
        for(int z=-11;z<=46;z++)for(int x=-12;x<=13;x++){
            int r=max(abs(x),abs(z));
            if(r<=7||z>12&&abs(x)>5)continue;
            var slab=r==8||abs(x)==5&&z>=12?Blocks.YELLOW_CONCRETE:
                z%6==0||x%6==0?Blocks.GRAY_CONCRETE:Blocks.LIGHT_GRAY_CONCRETE;
            l.setBlock(o.offset(x,-1,z),slab.defaultBlockState(),2);
        }
        // La red permite montar la antena a distancia. Apartarla hacia el
        // este deja libre la línea de visión del vapor y de las cuatro toberas.
        var dish=o.offset(DISH_X,1,6);
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)
            l.setBlock(dish.offset(x,-2,z),Blocks.GRAY_CONCRETE.defaultBlockState(),2);
        for(String group:List.of("base","linea","radio"))Frames.shapes.get(group).forEach((relative,kind)->{
            var q=o.offset(relative);
            if(group.equals("radio")&&relative.getX()>=8)q=q.east(DISH_X-9);
            if(kind.equals("aire"))l.setBlock(q,Blocks.AIR.defaultBlockState(),2);
            else Habitat.place(l,q,kind,TEAM);
        });
        for(var q:List.of(dish,o.offset(0,1,6))){
            var tile=(Machine)l.getBlockEntity(q);
            Volumes.install(tile.kind(),l,q,tile.getBlockState());
        }
        var m=(Machine)l.getBlockEntity(control);
        String radio=Frequencies.sync(m,null,1);
        if(!radio.isEmpty())throw new IllegalStateException("Dragon · radio de la plataforma · "+radio);
        m.recipe=m.vehicle="falcon_dragon";m.mission="crew";m.sync();
        // El preset plano no tiene mar. Preparar la orilla y dejar que el juego
        // elija el agua con profundidad y los dos sitios de desembarco.
        for(int x=-77;x<=-14;x++)for(int z=-48;z<=4;z++){
            double dx=(x+45)/28.0,dz=(z+22)/21.0;
            double d=dx*dx+dz*dz+.08*sin(x*.44)+.055*sin(z*.81+x*.15);
            if(d>1.24)continue;
            var q=o.offset(x,-1,z);
            if(d>1){
                l.setBlock(q,Blocks.SAND.defaultBlockState(),2);
                continue;
            }
            l.setBlock(q.below(2),Blocks.GRAVEL.defaultBlockState(),2);
            l.setBlock(q.below(),Blocks.WATER.defaultBlockState(),2);
            l.setBlock(q,Blocks.WATER.defaultBlockState(),2);
        }
        var landing=Craft.returnSite(l,agency);
        if(landing==null||!l.getBlockState(landing.below()).is(Blocks.WATER))
            throw new IllegalStateException("Dragon · no se encontró una costa segura");
        var beach=Craft.shore(l,landing,null);
        if(beach==null)throw new IllegalStateException("Dragon · falta un punto de desembarco");
        site=Vec3.atBottomCenterOf(landing);top=site.add(0,125,5);
        shore=Vec3.atBottomCenterOf(beach);
        System.out.println("STUDIO DRAGON recovery="+landing.toShortString()+" shore="+beach.toShortString());
        observer(p,l,pad);
    }

    private void enterOrbit(ServerPlayer p){
        var level=p.server.getLevel(Orbital.ORBIT);
        var team=Book.get(p.server).read(TEAM);
        for(var kind:Book.station)add(level,team,kind);
        for(var kind:List.of("iss_radio","iss_lab","iss_cupula","muelle"))add(level,team,kind);
        terminal=OrbitalStation.station(team,0);
        if(!Book.station(team)||!Book.iss(team).equals(ISS)||!(level.getBlockEntity(terminal) instanceof Machine m))
            throw new IllegalStateException("Dragon · terminal de acople no disponible");
        // Preparar la lectura de la terminal con una Dragon ya acoplada. La toma
        // de aproximación utiliza el casco móvil hasta el contacto en el segundo 48.
        team.putBoolean("dragon",true);
        m.refresh(p);
        returnPanel=m.getUpdateTag().copy();
        if(!returnPanel.getCompound("state").getBoolean("dragonDocked")||m.display.length<6)
            throw new IllegalStateException("Dragon · sin telemetría en el núcleo de la ISS");
        observer(p,level,HUB.add(0,0,-30));
    }
    private static void add(ServerLevel l,net.minecraft.nbt.CompoundTag t,String k){
        if(!Habitat.addISS(l,t,k,TEAM))
            throw new IllegalStateException("Dragon · módulo "+k+" · "+t.getString("obstruction"));
    }
    private void returnHome(ServerPlayer p){
        var l=p.server.overworld();
        var m=(Machine)l.getBlockEntity(control);
        m.vehicle="";m.mission="";m.state.putBoolean("first",true);m.sync();
        observer(p,l,site);
    }

    private static void view(Studio s,Vec3 o,double x,double y,double z,double tx,double ty,double tz){
        s.view(o.x+x,o.y+y,o.z+z,o.x+tx,o.y+ty,o.z+tz);
    }
    private static double smooth(double t,double a,double b){return Hull.ease((t-a)/(b-a));}
    private static void place(Entity e,Vec3 at){
        e.setPos(at);e.setOldPosAndRot();
    }

    // La cámara de Studio es independiente del pasajero. El renderer de juego
    // decide qué mostrar con el mismo asiento, tipo de vehículo y reloj que en F1.
    private void vehicle(Studio s,String route,int nav,double tick,float partial,Vec3 where,boolean aboard){
        if(craft==null){
            craft=new Craft(Orbital.CRAFT.get(),s.mc.level);
            craft.noPhysics=true;craft.canUpdate(false);
            place(craft,where);
            s.mc.level.putNonPlayerEntity(craft.getId(),craft);
        }
        var data=craft.getEntityData();
        data.set(Craft.TYPE,route);data.set(Craft.NAV,nav);
        int sample=(int)round(tick-partial);
        if(route.equals("dragon_up")&&nav==Craft.DEPARTURE&&Client.detached(tick))
            sample=max(sample,(int)floor(tick));
        if(route.equals("dragon_down")&&nav==Craft.DEPARTURE)
            sample=tick<0?max((int)floor(tick),sample):max(0,sample);
        data.set(Craft.TIME,nav==Craft.LANDED?DragonReturn.END:sample);
        data.set(Craft.WATER,nav==Craft.DESCENT||nav==Craft.LANDED);
        place(craft,where);
        if(aboard){
            rider=s.mc.player.startRiding(craft,true);
            if(!rider)throw new IllegalStateException("Dragon · falta el asiento de cámara");
        }
    }
    public void afterRender(Studio s){
        if(!rider)return;
        if(s.mc.player!=null&&s.mc.player.getVehicle()==craft)s.mc.player.stopRiding();
        rider=false;
    }
    private void clearVehicle(){
        if(craft!=null){craft.discard();craft=null;}
    }

    // No basta con que esté el controlador. Los planos altos revelan el borde
    // del terreno si empieza la captura mientras llegan los chunks del fondo.
    private static boolean horizon(Studio s,Vec3 center){
        int x=((int)floor(center.x))>>4,z=((int)floor(center.z))>>4;
        for(int i=-7;i<=7;i++)for(int j=-7;j<=7;j++)
            if(i*i+j*j<=49&&!s.mc.level.hasChunk(x+i,z+j))return false;
        return true;
    }

    public boolean shot(Studio s,double t,float partial){
        var l=s.mc.level;
        if(t<37){
            if(l.dimension()!=Level.OVERWORLD||!(l.getBlockEntity(control) instanceof Machine m)
                ||!l.hasChunkAt(control.south(38)))return false;
            launch(s,m,t,partial);
            if(t==0&&(!horizon(s,pad)||warmPad++<46))return false;
        }else if(t<67){
            if(!station){
                clearVehicle();station=true;s.command(this::enterOrbit);return false;
            }
            if(l.dimension()!=Orbital.ORBIT||!(l.getBlockEntity(terminal) instanceof Machine console))return false;
            for(int x:new int[]{-54,54})for(int z:new int[]{-36,38})
                if(!l.hasChunkAt(ISS.offset(x,0,z)))return false;
            orbital(s,console,t,partial);
        }else{
            if(!home){
                clearVehicle();home=true;s.command(this::returnHome);return false;
            }
            if(l.dimension()!=Level.OVERWORLD||!(l.getBlockEntity(control) instanceof Machine)
                ||!l.hasChunkAt(BlockPos.containing(site)))return false;
            descent(s,t,partial);
            if(t==71&&(!horizon(s,site)||warmLake++<46))return false;
        }
        return true;
    }

    private ArmorStand astronaut(Studio s,Vec3 origin){
        // Piloto local sin perfil ni etiqueta. Las articulaciones y los cuatro
        // componentes del traje usan los mismos modelos de armadura que el jugador.
        if(pilot==null){
            pilot=new ArmorStand(s.mc.level,origin.x,origin.y,origin.z);
            pilot.setShowArms(true);pilot.setNoBasePlate(true);pilot.setInvisible(true);
            pilot.setNoGravity(true);pilot.canUpdate(false);
            for(var id:Plans.cabin){
                var part=(Gear)Orbital.item(id);
                pilot.setItemSlot(part.getEquipmentSlot(),new ItemStack(part));
            }
            s.mc.level.putNonPlayerEntity(pilot.getId(),pilot);
        }
        return pilot;
    }

    private void crew(Studio s,double tick){
        var pilot=astronaut(s,pad);
        double walk=smooth(tick,-600,-555),enter=smooth(tick,-555,-530);
        double cross=smooth(tick,-415,-335);
        double x=2.1+4.4*walk-4.95*cross,z=5.2*(1-enter);
        float yaw=(float)(-90-90*smooth(tick,-568,-546)-90*smooth(tick,-445,-414));
        pilot.setYRot(yaw);pilot.yRotO=pilot.yBodyRot=pilot.yBodyRotO=pilot.yHeadRot=pilot.yHeadRotO=yaw;
        double gait=sin((walk*4.4+enter*5.2+cross*4.95)*3.65);
        float step=(float)(gait*28*(1-smooth(tick,-540,-530)+smooth(tick,-415,-404)));
        pilot.setLeftLegPose(new Rotations(step,0,0));pilot.setRightLegPose(new Rotations(-step,0,0));
        pilot.setLeftArmPose(new Rotations(-step*.69f-4,0,-5));pilot.setRightArmPose(new Rotations(step*.69f-4,0,5));
        place(pilot,pad.add(x,DragonTower.car(tick)+.028+.0016*abs(step),z));
    }

    private void launch(Studio s,Machine m,double t,float partial){
        m.live=m.paused=false;m.work=m.progress=0;
        m.vehicle=m.recipe="falcon_dragon";m.mission="crew";
        m.receivedAt=m.getLevel().getGameTime();
        double tick=t<4?-600:t<7?-600+70*(t-4)/3:t<11?-530+115*(t-7)/4:
            t<15?-415+110*(t-11)/4:t<19?-305+25*(t-15):t<22?-205+85*(t-19)/3:
            t<25?1+20*(t-22):t<31?61+283*(t-25)/6:t<32?344+20*(t-31):
            t<34?364+56*(t-32):490+140*(t-34)/3;
        m.countdown=t<22?max(1,(int)round(-tick+partial)):0;
        m.flight=t<22?0:max(1,(int)round(tick-partial));
        if(t>=32)m.flight=max(364,m.flight);
        if(t<12.5)crew(s,tick);
        else if(pilot!=null){pilot.discard();pilot=null;}
        if(t<4){
            s.cut(0);
            double u=smooth(t,0,4);
            view(s,pad,19-11*u,16-9*u,-21-2*u,2,9,1);
        }else if(t<7){
            s.cut(4);
            double u=smooth(t,4,7);
            var target=pilot.position().subtract(pad);
            view(s,pad,4.29-.66*u,1.48+.72*u,9.15-4.4*u,
                target.x+.45*(1-u),1.01,target.z-.17);
        }else if(t<11){
            s.cut(7);
            double u=smooth(t,7,11),y=DragonTower.car(tick);
            view(s,pad,5.35-1.7*u,y+1.26+1.7*u,4.7+1.3*u,6.28-1.85*u,y+1.18,0);
        }else if(t<12.5){
            s.cut(11);
            double u=smooth(t,11,12.5);
            view(s,pad,3.5-u,16.49+.23*u,4.5,5.93-1.43*u,16.35,0);
        }else if(t<15){
            s.cut(12);
            double u=smooth(t,12.5,15);
            view(s,pad,5.17-3.21*u,16.68-.59*u,.035,0,15.73,0);
        }else if(t<19){
            s.cut(15);
            var seat=pad.add(0,14,0);
            vehicle(s,"dragon_up",Craft.DEPARTURE,tick,partial,seat,true);
            double a=toRadians(84*(1-smooth(t,15.65,18.8)));
            view(s,seat,-.38,1.82,0,-.38+sin(a),1.74+.28*smooth(t,16,19),cos(a));
        }else if(t<22){
            clearVehicle();s.cut(19);
            double u=smooth(t,19,22);
            view(s,pad,-.3+2.8*u,20.5+1.9*u,8.5-1.8*u,3,16.1,-1.55*u);
        }else if(t<25){
            s.cut(22);
            double u=smooth(t,22,25);
            view(s,pad,-6+2*u,1.8+.26*u,-7+u,0,1.42,0);
        }else if(t<31){
            s.cut(25);
            double u=(t-25)/6;
            double h=Launch.rise(m.flight)+partial*(Launch.rise(m.flight+1)-Launch.rise(m.flight));
            view(s,pad,8+14*u,5+h*.94,-27-8*u,1,8+h,0);
        }else{
            double height=t<32?min(184,Launch.rise(m.flight)+partial*(Launch.rise(m.flight+1)-Launch.rise(m.flight))):184;
            var capsule=pad.add(0,14+height,0);
            if(t>=32)vehicle(s,"dragon_up",Craft.DEPARTURE,tick,partial,capsule,false);
            if(t<34){
                s.cut(31);
                double u=smooth(t,31,34);
                view(s,capsule,12+9*u,2.9-1.9*u,3.5+8.1*u,0,-.85-3.4*u,4.8*u);
            }else{
                s.cut(34);
                double u=smooth(t,34,37);
                view(s,capsule,6.1-2.3*u,4.5+1.4*u,1.3+2.1*u,0,2.26,0);
            }
        }
    }

    private void boarding(Studio s,Machine console,double t,float partial){
        if(t<50.5){
            clearVehicle();s.cut(48);
            if(terminalScreen==null){
                var mc=s.mc;
                var terminalView=new Machine(terminal,console.getBlockState());
                terminalView.load(returnPanel);terminalView.setLevel(mc.level);
                var inv=mc.player.getInventory();
                terminalScreen=new PanelScreen(new Panel(1,inv,terminalView),inv,terminalView.getDisplayName());
                terminalScreen.init(mc,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());
            }
            view(s,HUB,.45,1.58,-1.6,-1.9,1.17,-2.86);
            s.panel(terminalScreen);
            return;
        }
        // Sólo se abre el acceso. El reloj de la nave no arranca al usar la terminal.
        console.state.putLong("dragonHatch",s.mc.level.getGameTime()-(long)((t-50.5)*20));
        if(t<52.5){
            s.cut(50);
            double u=smooth(t,50.5,52.5);
            view(s,HUB,.69*(1-u),1.57-.42*u,-.74-1.86*u,-.15*(1-u),1.15,-3.5);
            return;
        }
        double tick;
        if(t<53.5){
            // Entrada voluntaria en el eje del túnel. El clic es a los 52,5 s.
            s.cut(52);
            tick=-DragonBoarding.COUNTDOWN-DragonBoarding.TRANSIT*(53.5-t);
            var seat=PORT.add(0,-.67,4.4).lerp(PORT,DragonPort.crossing(tick));
            vehicle(s,"dragon_down",Craft.DEPARTURE,tick,partial,seat,true);
            view(s,seat,0,1.82,0,0,1.82,-1);
        }else{
            // Quince segundos de juego en 2,5 s. Mostrar el HUD real de cancelación.
            s.cut(53);
            tick=DragonBoarding.COUNTDOWN*(t-56)/2.5;
            vehicle(s,"dragon_down",Craft.DEPARTURE,tick,partial,PORT,true);
            double u=smooth(t,53.5,56);
            view(s,PORT,-Craft.SEAT_X,1.82,0,-Craft.SEAT_X+.14*u,1.84+.09*u,1);
            s.mc.options.hideGui=false;
        }
    }

    private void orbital(Studio s,Machine console,double t,float partial){
        console.state.putBoolean("dragonDocked",t>=48&&t<56);
        if(t<50.5||t>=56)console.state.remove("dragonHatch");
        if(t<48){
            // El plan de aproximación de Craft tiene esperas a 200, 30 y 5 m.
            // Leer las escalas y la tasa de cada tramo de la propia tabla de vuelo.
            double tick=t<40?655+200*(t-37)/3:t<44?855+595*(t-40)/4:
                t<46.5?1450+76*(t-44):1640+100*(t-46.5);
            int leg=Craft.dockLeg((int)tick),start=leg==0?0:Craft.nextTick(leg-1);
            int metres=leg==0?220:Craft.nextRange(leg-1);
            double rate=(metres-Craft.nextRange(leg))/(double)(Craft.nextTick(leg)-start);
            double distance=metres-rate*(tick-start);
            var pos=PORT.add(0,0,-distance);
            vehicle(s,"dragon_up",Craft.APPROACH,tick,partial,pos,t>=40&&t<44);
            craft.getEntityData().set(Craft.RANGE,(float)distance);
            craft.getEntityData().set(Craft.RATE,(float)(20*rate));
            if(t<40){
                s.cut(37);
                double u=smooth(t,37,40);
                view(s,pos,5.18-2.1*u,3.75-.73*u,-6.25-2.45*u,0,1.97,4.91+2.1*u);
            }else if(t<44){
                s.cut(40);
                double u=smooth(t,40,44);
                view(s,pos,-.38,1.82,0,-.19-.17*u,2.01-.095*u,1.1);
            }else{
                s.cut(44);
                double u=smooth(t,44,48);
                view(s,PORT,8.25-2.76*u,3.88-1.95*u,-2.21+3.7*u,
                    0,1.29,1.52-.53*distance+.22*u);
            }
        }else if(t<56){
            boarding(s,console,t,partial);
        }else{
            double tick=t<60?50*(t-56):t<61?510+50*(t-60):
                t<64?560+140*(t-61)/3:t<65.5?700+380*(t-64)/1.5:1080+320*(t-65.5)/1.5;
            var pos=trajectory(tick,false);
            vehicle(s,"dragon_down",Craft.DEPARTURE,tick,partial,pos,false);
            if(t<60){
                s.cut(56);
                double u=smooth(t,56,60);
                // Mantener la cámara por dentro de la arista del muelle oriental.
                view(s,pos,6.8+1.53*u,2.4+1.53*u,-1.65-1.48*u,0,1.12,.48+2.38*u);
            }else if(t<64){
                s.cut(60);
                double u=smooth(t,60,64);
                // La cámara se retira por el este, del mismo lado que el plano
                // anterior. El tronco deriva hacia ella y se recorta sobre la Tierra.
                view(s,pos,7.1+12.7*u,2.86+1.29*u,-2.6-5.24*u,2.87*u,1.07-.86*u,-.79-5.16*u);
            }else{
                s.cut(64);
                double u=smooth(t,64,67);
                view(s,pos,6.64-3.4*u,3.45-3.54*u,-1.17-3*u,0,1.21,.33-.62*u);
            }
        }
    }

    private Vec3 trajectory(double tick,boolean entry){
        int age=(int)floor(tick);
        Vec3 origin=entry?top:PORT;
        return DragonReturn.position(origin,site,age,entry,entry)
            .lerp(DragonReturn.position(origin,site,age+1,entry,entry),tick-age);
    }

    private void descent(Studio s,double t,float partial){
        final double ashore=82.25;
        double tick=t<71?100*(t-67):t<74?DragonReturn.DROGUES+60*(t-71):
            t<78?DragonReturn.MAINS+80*(t-74):t<80?900+100*(t-78):
            DragonReturn.TOUCH+(DragonReturn.END-DragonReturn.TOUCH)*min(1,(t-80)/(ashore-80));
        var pos=trajectory(tick,true);
        vehicle(s,"dragon_down",t<ashore?Craft.DESCENT:Craft.LANDED,tick,partial,pos,false);
        if(t<71){
            s.cut(67);
            double u=smooth(t,67,71);
            view(s,pos,4.63+.32*u,-1.29+3.12*u,-3.59+5.41*u,0,.77,0);
        }else if(t<74){
            s.cut(71);
            double u=smooth(t,71,74);
            view(s,pos,4.35-5.86*u,6.41-1.12*u,-10.96-2.66*u,0,3.9,.09);
        }else if(t<78){
            s.cut(74);
            double u=smooth(t,74,78);
            view(s,pos,16.15-8.52*u,13.5+6.92*u,-14.43-4.3*u,0,7.36,0);
        }else if(t<80){
            s.cut(78);
            double u=smooth(t,78,80);
            view(s,site,-14.01+.66*u,1.76,-16.6+.76*u,0,pos.y-site.y+8.08,0);
        }else if(t<ashore){
            boolean ready=s.cut(80);
            double u=smooth(t,80,ashore);
            view(s,site,4.77+1.2*u,1.24+1.14*u,-8.1+1.65*u,0,1.06-.21*u,0);
            // El contacto ocurre una sola vez, incluso si el corte tiene que
            // esperar varios renders antes de enviar el primer cuadro al codificador.
            if(ready&&emitted<0){
                emitted=s.frame;
                for(int i=0;i<36;i++){
                    double a=i*PI/18,x=cos(a),z=sin(a);
                    for(int n=0;n<3;n++)s.mc.level.addParticle(ParticleTypes.SPLASH,true,
                        site.x+1.55*x,site.y+.12,site.z+1.55*z,.11*x,.11+n*.04,.11*z);
                    if(i%3==0)s.mc.level.addParticle(ParticleTypes.CLOUD,true,
                        site.x+1.68*x,site.y+.1,site.z+1.68*z,.17*x,.11,.17*z);
                }
            }
        }else{
            // Cambio de plano después del desembarco. La misma entidad sigue
            // a flote y el tripulante pisa el terreno elegido por el servidor.
            s.cut(82);
            var actor=astronaut(s,shore);
            var offset=shore.subtract(site);
            var out=new Vec3(offset.x,0,offset.z).normalize();
            double u=smooth(t,ashore,84);
            float yaw=(float)toDegrees(atan2(out.x,-out.z));
            actor.setYRot(yaw);
            actor.yRotO=actor.yBodyRot=actor.yBodyRotO=actor.yHeadRot=actor.yHeadRotO=yaw;
            actor.setHeadPose(new Rotations((float)(-5+5*u),(float)(16*(1-u)),0));
            actor.setLeftArmPose(new Rotations(-7,0,-5));
            actor.setRightArmPose(new Rotations(-7,0,5));
            place(actor,shore);
            var mid=site.lerp(shore,.44);
            var eye=mid.add(out.scale(3.7+.88*u)).add(out.z*6.05,2.28+.42*u,-out.x*6.05);
            s.view(eye.x,eye.y,eye.z,mid.x,mid.y+.88,mid.z);
        }
    }
}
