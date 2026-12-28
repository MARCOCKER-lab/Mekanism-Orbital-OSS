package ar.orbital;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import static java.lang.Math.*;

/** Viaje de ida y vuelta en el mundo descartable de Studio. Sólo se compila con -Psmoke. */
final class LunaFilm implements Studio.Scene {
    private BlockPos pad,site,base;
    private String team;
    private int action,cloud=-1,dust=-1,steam=-1;
    private int warming=-1,warmFrames,cabinFrames;
    private long warmStarted;
    private int ship,rv,buggy,arm;
    private Vec3 digger;
    private ListTag inventory;
    private int selected;
    private final List<Craft> props=new ArrayList<>();
    private record Sample(Vec3 pos,float yaw,float range,float rate,float lateral){}
    private Sample[] path,roverPath,drivePath;
    private int firstTick;

    public String name(){return "luna";}
    public int seconds(){return 136;}

    private static void check(boolean ok,String reason){
        if(!ok)throw new IllegalStateException("LUNA FILM · "+reason);
    }
    private static Vec3 at(BlockPos p){return Vec3.atBottomCenterOf(p);}
    private static double ease(double u){u=max(0,min(1,u));return u*u*(3-2*u);}
    private static double mix(double a,double b,double u){return a+(b-a)*u;}
    private static Sample read(Craft c){
        var data=c.getEntityData();
        return new Sample(c.position(),c.getYRot(),data.get(Craft.RANGE),data.get(Craft.RATE),data.get(Craft.LATERAL));
    }
    private static Sample sample(Sample[] track,double tick){
        tick=max(0,min(track.length-1,tick));
        int i=(int)floor(tick);
        Sample a=track[i],b=track[min(i+1,track.length-1)];
        double f=tick-i;
        return new Sample(a.pos.lerp(b.pos,f),(float)mix(a.yaw,b.yaw,f),(float)mix(a.range,b.range,f),
            (float)mix(a.rate,b.rate,f),(float)mix(a.lateral,b.lateral,f));
    }
    private static void place(Entity e,Vec3 position,float yaw,float pitch){
        e.setPos(position);e.xo=e.xOld=position.x;e.yo=e.yOld=position.y;e.zo=e.zOld=position.z;
        e.setYRot(yaw);e.yRotO=yaw;e.setXRot(pitch);e.xRotO=pitch;
    }
    private static void go(ServerPlayer p,Vec3 v,float yaw){
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        p.teleportTo(p.serverLevel(),v.x,v.y,v.z,yaw,0);
    }
    private CompoundTag data(ServerPlayer p){return Book.get(p.server).read(team);}
    private Machine terminal(ServerPlayer p){return (Machine)p.serverLevel().getBlockEntity(site.south(7));}

    public void start(MinecraftServer server,ServerPlayer p) throws Exception {
        check(server.isSameThread()&&server.isSingleplayer()&&server.getPlayerCount()==1&&p.isCreative(),"mundo de estudio");
        var earth=server.overworld();
        p.stopRiding();p.closeContainer();
        for(int x=127;x<=129;x++)for(int z=-1;z<=1;z++)earth.getChunk(x,z);
        int y=earth.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,2048,0);
        p.teleportTo(earth,2048.5,y+.05,.5,180,0);
        p.getAbilities().flying=false;p.onUpdateAbilities();p.setDeltaMovement(Vec3.ZERO);
        earth.setDayTime(4000);
        selected=p.getInventory().selected;
        inventory=p.getInventory().save(new ListTag());
        p.getInventory().clearContent();p.getInventory().selected=0;
        for(String key:Plans.suits){
            var piece=(Gear)Orbital.item(key);var stack=new ItemStack(piece);
            if(piece.getEquipmentSlot()==EquipmentSlot.CHEST){
                var n=stack.getOrCreateTag();n.putInt("o2",960);n.putInt("fe",21360);
                n.putInt("filter",1560);n.putBoolean("used",true);
            }
            p.setItemSlot(piece.getEquipmentSlot(),stack);
        }
        TestPad.summon(p,false);
        var m=(Machine)earth.getBlockEntity(p.blockPosition().north(2));
        // El biplaza que se conduce en la superficie viaja en esta misma nave.
        check(m.store.inventory.getStackInSlot(2).isEmpty(),"ranura para R-01");
        m.store.inventory.setStackInSlot(2,new ItemStack(Orbital.item("r01")));
        pad=Frames.axis(m);team=m.team;
        System.out.println("LUNA FILM · plataforma "+pad);
    }

    // El servidor usa sus propios ticks de lanzamiento, navegación, cambio de mundo y
    // desembarco. Sólo detenemos el tick automático de la entidad entre tomas. La pista
    // conserva tanto la posición como las lecturas enviadas al HUD cada cinco ticks.
    private void record(ServerPlayer p,int last){
        record(p,0,last);
    }
    private void record(ServerPlayer p,int first,int last){
        var c=(Craft)p.getVehicle();
        check(c!=null&&c.age==first&&first<=last,"inicio del tramo "+first);
        c.canUpdate(false);ship=c.getId();
        firstTick=first;
        path=new Sample[last-first+1];path[0]=read(c);
        var m=c.type().equals("luna_down")&&p.level().dimension()==Level.OVERWORLD?
            (Machine)p.serverLevel().getBlockEntity(pad.south(7)):null;
        for(int i=first+1;i<=last;i++){
            if(m!=null)Launch.tick(m);
            c.advance();
            check(c.age==i&&!c.isRemoved()&&c.getEntityData().get(Craft.NAV)!=Craft.BLOCKED,c.type()+" detenido en "+i);
            path[i-first]=read(c);
        }
        c.positionRider(p);
        System.out.println("LUNA FILM · "+c.type()+" "+first+"–"+last+" ticks · "+path[0].pos+" → "+path[last-first].pos);
    }
    private void launch(ServerPlayer p){
        var m=(Machine)p.serverLevel().getBlockEntity(pad.south(7));
        Launch.request(m,p,"luna");
        check(m.countdown==600&&p.getVehicle() instanceof Craft,m.status);
        for(int i=0;i<600;i++){
            Launch.tick(m);
            check(p.isPassenger(),m.status);
            p.getVehicle().positionRider(p);
        }
        check(m.flight==1,m.status);
        record(p,StarshipFlight.EARTH_END-1);
    }
    private void enterOrbit(ServerPlayer p){
        var launch=(Craft)p.getVehicle();
        launch.advance();
        check(launch.isRemoved()&&p.level().dimension()==Orbital.ORBIT&&p.getVehicle() instanceof Craft,
            "transferencia a órbita terrestre");
        record(p,StarshipFlight.EARTH_END,StarshipFlight.EARTH_END+64);
    }
    private void approach(ServerPlayer p){
        var c=(Craft)p.getVehicle();
        boolean toMoon=c.type().equals("luna_down");
        int end=Craft.duration(c.type(),false);
        for(int i=c.age;i<end;i++)c.advance();
        check(c.isRemoved()&&p.level().dimension()==(toMoon?Orbital.MOON:Level.OVERWORLD)&&p.isPassenger(),"transferencia");
        if(toMoon){
            var t=data(p);
            site=BlockPos.of(t.getLong("directSite"));base=Book.site(t).north(12);
            System.out.println("LUNA FILM · sitio "+site+" · base "+base);
        }
        record(p,1199);
    }
    private void disembark(ServerPlayer p){
        var c=(Craft)p.getVehicle();c.advance();
        check(c.isRemoved()&&!p.isPassenger(),"desembarco");
        if(p.level().dimension()==Orbital.MOON){
            check(terminal(p).state.getBoolean("directLanded"),"terminal lunar");
            go(p,at(site.south(8)), -32);
        }else{
            var m=(Machine)p.serverLevel().getBlockEntity(pad.south(7));
            check(m.flight==0&&m.state.getBoolean("soloB")&&m.service>0,"recuperación");
            p.getInventory().load(inventory);p.getInventory().selected=selected;
            System.out.println("LUNA FILM PASSED · M-01, esclusa, RV-01, R-01 y captura de B");
        }
    }
    private void deploy(ServerPlayer p){
        var m=terminal(p);m.press(p,"desplegar");
        check(data(p).getBoolean("camp"),"M-01 · "+m.status);
        var cars=p.serverLevel().getEntitiesOfClass(Craft.class,
            new net.minecraft.world.phys.AABB(Habitat.buggy(base)).inflate(2),
            c->c.team.equals(team)&&c.type().equals("r01"));
        check(cars.size()==1,"despliegue del R-01");
        var car=cars.get(0);
        car.canUpdate(false);props.add(car);buggy=car.getId();
    }
    // El capturador puede tardar más de 8 s de tiempo real en rodar 1 s. Entre
    // marcas pausamos sólo la secuencia de esta esclusa en el mundo de prueba.
    private void gate(ServerPlayer p,int second){
        var t=data(p);var l=p.serverLevel();
        t.putBoolean("airlock",true);
        switch(second){
            case 63 -> {
                go(p,at(base.south(9)),180);
                check(Airlock.enter(p,t,true),"apertura exterior");
            }
            case 64 -> {
                go(p,at(base).add(0,0,5.05),180);
                Airlock.tick(l,t);check(t.getInt("gate")==2,"cierre exterior");
            }
            case 69 -> {
                // Los pulsos anteriores ya se vieron durante los cinco segundos del plano.
                t.putInt("gateTicks",Airlock.CYCLE-Airlock.STEP);
                Airlock.tick(l,t);
                check(t.getInt("gate")==3,"apertura interior");
            }
            case 71 -> {
                go(p,at(base.south(2)),180);
                for(int n=0;n<Airlock.EXIT_HOLD;n+=Airlock.STEP)Airlock.tick(l,t);
                check(t.getInt("gate")==0&&Airlock.sealed(l,base),"cierre interior");
                go(p,at(base.east(4).south(3)),0);
            }
        }
        if(second!=71)t.putBoolean("airlock",false);
    }
    private Craft vehicle(ServerPlayer p,String type,BlockPos pos){
        Craft c=Craft.spawn(p.serverLevel(),team,type,pos);
        c.canUpdate(false);props.add(c);
        return c;
    }
    // Dos explanadas en el mundo de rodaje. Respetar los cimientos del campamento,
    // el terreno de la Starship y todo bloque que ya pertenezca a una estructura.
    private void yard(ServerLevel l,int side,int width,int front){
        var soil=Orbital.block("lunar_regolith").defaultBlockState();
        for(int i=5;i<=width;i++)for(int z=-1;z<=front;z++){
            var feet=base.offset(i*side,0,z);
            if(abs(feet.getX()-site.getX())<=7&&abs(feet.getZ()-site.getZ())<=10)continue;
            if(!Habitat.natural(l,feet.below())||!Habitat.natural(l,feet))continue;
            int high=Habitat.surface(l,feet.getX(),feet.getZ()).getY();
            for(int y=high-1;y>=feet.getY();y--){
                var q=feet.atY(y);
                if(Habitat.natural(l,q))l.setBlock(q,Blocks.AIR.defaultBlockState(),2);
            }
            for(int y=high;y<feet.getY();y++)
                if(l.isEmptyBlock(feet.atY(y)))l.setBlock(feet.atY(y),soil,2);
            if(!l.getBlockState(feet.below()).is(soil.getBlock()))l.setBlock(feet.below(),soil,2);
        }
    }
    // Cargas de otros vuelos, presentadas en un capítulo diferenciado de la visita
    // directa. Cada módulo se instala por el método normal de la colonia.
    private void expand(ServerPlayer p){
        var moon=p.serverLevel();var t=data(p);
        yard(moon,1,19,27);
        yard(moon,site.getX()>=base.getX()?-1:1,24,12);
        for(String key:List.of("nodo_lunar","garaje","taller_lunar","huerta","red_lunar"))
            check(Habitat.addLunar(moon,t,key,team),key+" · "+t.getString("obstruction"));
        go(p,at(base.south(9)),180);
        var home=Book.site(t);
        var rover=vehicle(p,"rv01",Habitat.surface(moon,home.getX()+10,home.getZ()));
        rv=rover.getId();
        t.putBoolean("rover",true);t.putUUID("rv",rover.getUUID());
        t.putLong("rvPos",rover.blockPosition().asLong());t.putBoolean("signal",true);
        Worlds.operate(terminal(p),p,"muestra1",t,moon.getGameTime());
        roverPath=new Sample[9];roverPath[0]=read(rover);
        for(int i=1;i<=8;i++){
            Worlds.rover(moon,t,moon.getGameTime()+20L*i,p.server,team);
            roverPath[i]=read(rover);
        }
        check(t.getBoolean("muestra1"),"RV-01 · "+t.getString("rvStatus"));
    }
    private void drive(ServerPlayer p){
        var car=(Craft)p.serverLevel().getEntity(buggy);
        check(car!=null&&car.isAlive()&&car.blockPosition().equals(Habitat.buggy(base)),"plaza del R-01");
        go(p,car.position(),0);check(p.startRiding(car,true),"R-01");
        drivePath=new Sample[91];drivePath[0]=read(car);
        for(int i=1;i<drivePath.length;i++){
            p.zza=(float)(.66*ease(i/16d)*(1-ease((i-68)/22d)));
            p.setYRot((float)(-16*ease((i-19)/38d)));
            car.tick();car.positionRider(p);drivePath[i]=read(car);
        }
        p.zza=0;
        check(car.battery()<100000&&car.position().distanceTo(drivePath[0].pos)>2,"marcha del R-01");
    }
    private void fleet(ServerPlayer p){
        p.stopRiding();
        int side=site.getX()>=base.getX()?-1:1;
        var moon=p.serverLevel();int i=0;
        for(String model:List.of("tractor","camion","excavadora","prospector")){
            var pos=Habitat.surface(moon,base.getX()+side*(7+4*i++),base.getZ()+2);
            var car=vehicle(p,model,pos);
            if(model.equals("excavadora")){
                arm=car.getId();digger=car.position();
                go(p,digger,0);check(p.startRiding(car,true),"excavadora");
            }
        }
    }
    private void depart(ServerPlayer p){
        p.stopRiding();
        for(var c:props)c.discard();
        data(p).remove("rvPos");data(p).remove("rv");
        go(p,at(site.south(8)),180);
        var m=terminal(p);m.press(p,"regreso_directo");
        check(p.isPassenger(),"vuelta · "+m.status);
        record(p,1110);
    }

    private boolean cue(Studio s,int second,Consumer<ServerPlayer> command){
        if(action>=second)return false;
        action=second;s.command(command);return true;
    }

    // La carga de una dimensión termina antes de construir las mallas de sus chunks.
    // Mirar al terreno desde arriba para que se prepare también el borde de la toma.
    private boolean ready(Studio s,int scene,BlockPos center){
        if(warming!=scene){warming=scene;warmFrames=0;warmStarted=System.nanoTime();}
        if(warmFrames<0)return true;
        warmFrames++;
        double elapsed=(System.nanoTime()-warmStarted)*1e-9;
        int missing=0;
        for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
            var q=center.offset(16*x,-1,16*z);
            if(!s.mc.level.hasChunkAt(q)||!s.mc.levelRenderer.isChunkCompiled(q))missing++;
        }
        if(elapsed>=8||warmFrames>=64&&elapsed>=2.5&&missing<=3){
            System.out.println("LUNA FILM · precarga "+scene+" · "+warmFrames+" renders · pendientes "+missing);
            warmFrames=-1;return true;
        }
        view(s,at(center),0,133,15,0,0,0);
        return false;
    }

    public boolean shot(Studio s,double t,float partial) throws Exception {
        if(action==0){
            if(s.mc.level.dimension()!=Level.OVERWORLD||!(s.mc.level.getBlockEntity(pad.south(7)) instanceof Machine))return false;
            cue(s,1,this::launch);return false;
        }
        if(t>=13&&cue(s,13,this::enterOrbit)||t>=26&&cue(s,26,this::approach)||t>=53&&cue(s,53,this::disembark)||
            t>=58&&cue(s,58,this::deploy)||t>=63&&cue(s,63,p->gate(p,63))||
            t>=64&&cue(s,64,p->gate(p,64))||t>=69&&cue(s,69,p->gate(p,69))||
            t>=71&&cue(s,71,p->gate(p,71))||t>=77&&cue(s,77,this::expand)||
            t>=90&&cue(s,90,this::drive)||
            t>=97&&cue(s,97,this::fleet)||t>=106&&cue(s,106,this::depart)||
            t>=118&&cue(s,118,this::approach)||t>=135.5&&cue(s,135,this::disembark))return false;
        boolean earth=t<13||t>=118;
        if(s.mc.level.dimension()!=(earth?Level.OVERWORLD:t<26?Orbital.ORBIT:Orbital.MOON))return false;
        var craft=s.mc.player.getVehicle() instanceof Craft c?c:null;
        if((t<53||t>=106&&t<135.5)&&(craft==null||craft.getId()!=ship))return false;
        if(t==0&&!ready(s,0,pad)||t==26&&!ready(s,26,site)||t==118&&!ready(s,118,pad))return false;
        if(earth){
            if(!(s.mc.level.getBlockEntity(pad.south(7)) instanceof Machine control))return false;
            return earth(s,t,partial,craft,control);
        }
        if(t<26)return orbit(s,t,partial,craft);
        if(t<53)return descent(s,t,partial,craft);
        if(t>=106)return climb(s,t,partial,craft);
        return surface(s,t,partial);
    }

    private static void view(Studio s,Vec3 o,double x,double y,double z,double tx,double ty,double tz){
        s.view(o.x+x,o.y+y,o.z+z,o.x+tx,o.y+ty,o.z+tz);
        // Client.VehicleRenderer reconoce la vista exterior por CameraType.
        if(s.mc.player.getVehicle() instanceof Craft c&&c.sealed())s.mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }
    private static void arc(Studio s,Vec3 o,double radius,double degrees,double y,double focus){
        double a=toRadians(degrees);
        view(s,o,radius*sin(a),y,radius*cos(a),0,focus,0);
    }
    private Vec3 replay(Studio s,Craft craft,double time,float partial,boolean inside,double yaw,double pitch){
        var a=sample(path,time-firstTick);var d=craft.getEntityData();
        int tick=(int)round(time-partial);
        d.set(Craft.TIME,max(0,tick));d.set(Craft.RANGE,a.range);d.set(Craft.RATE,a.rate);d.set(Craft.LATERAL,a.lateral);
        place(craft,a.pos,a.yaw,0);
        var p=s.mc.player;
        double seat=!inside&&s.mc.level.dimension()==Orbital.MOON?14:craft.getPassengersRidingOffset();
        Vec3 offset=LunarAscent.active(craft)?LunarAscent.feet(time,-Craft.SEAT_X):new Vec3(-.38,seat,0);
        place(p,a.pos.add(offset),(float)yaw,(float)pitch);
        p.yHeadRot=p.yHeadRotO=(float)yaw;
        if(inside){
            s.player(CameraType.FIRST_PERSON,true);
            s.mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(),false);
        }
        return a.pos;
    }

    private boolean earth(Studio s,double t,float partial,Craft c,Machine m){
        Vec3 o=at(pad);
        if(t<13){
            double accel=max(0,(t-7)/6);
            double clock=20*t+(StarshipFlight.EARTH_END-260)*accel*accel;
            var v=replay(s,c,clock,partial,t>=7&&t<10,-14+17*ease((t-7)/3),12+3*sin((t-7)*.83));
            m.mission="luna";m.vehicle="pesada";m.work=m.countdown=0;
            m.receivedAt=s.mc.level.getGameTime()+1;m.flight=max(1,(int)round(clock-partial));
            if(t<3){
                double u=t/3;
                view(s,o,32-10*u,15-4*u,63+3*u,0,23.3,0);
            }else if(t<4.5){
                double u=(t-3)/1.5;
                arc(s,o,21+3*u,-25+10*u,3.8+.7*u,5.3+.6*Launch.rise((int)clock));
            }else if(t<7){
                double u=(t-3)/4,rise=Launch.rise((int)clock);
                view(s,o,18+10*u,12+.55*rise,73-4*u,0,24+.81*rise,0);
            }else if(t>=10){
                double u=(t-10)/3;
                arc(s,v,52+17*u,96+30*u,48-42*u,-19);
            }
            if(t<7&&cloud<(int)clock/4){
                cloud=(int)clock/4;
                for(int side:new int[]{-1,1})for(int k=0;k<14;k++){
                    double a=2*PI*(k*.618+cloud*.312);
                    s.mc.level.addParticle(ParticleTypes.CLOUD,true,o.x+side*(3+clock*.068)+2*cos(a),
                        o.y+1+clock*.02+sin(2*a),o.z+2*sin(a),.10*side,.02+.04*cos(a),.09*sin(a));
                }
            }
            return s.cut(t<3?0:t<4.5?3:t<7?5:t<10?7:10);
        }
        double f=t<123?1800+(t-118)*54:t<132?2070+(t-123)*30:2340+(t-132)*60;
        if(t<135.5){
            replay(s,c,f-1800,partial,false,0,0);
            m.mission="luna";m.vehicle="pesada";m.work=m.countdown=0;
            m.receivedAt=s.mc.level.getGameTime()+1;m.flight=(int)round(f-partial);
        }else if(s.mc.player.isPassenger()||!m.state.getBoolean("soloB"))return false;
        double height=CatchProfile.height(f);
        if(t<123){
            double u=(t-118)/5;
            arc(s,o,49-6*u,58-35*u,height+11+3*u,height+13);
        }else if(t<126){
            double u=(t-123)/3;
            view(s,o,-39+5*u,27+7*u,26-12*u,-1,height+11,0);
        }else if(t<130){
            // Desde el oeste quedan a la vista las dos columnas, las horquillas
            // y sus pernos sin que la ventana del casco oculte la mordaza lejana.
            double u=ease((t-126)/4),focus=19.5+min(10,height);
            view(s,o,-20+3.6*u,focus+5.7-2.6*u,2.8-4*u,-1.2,focus,0);
        }else{
            // Quedarse del lado de las columnas incluso al pasar a la nave en servicio.
            double u=ease((t-130)/6);
            view(s,o,-28-6*u,19-6*u,32-9*u,-1.5,12.8+.66*height,0);
        }
        return s.cut(t<123?118:t<126?123:t<130?126:130);
    }

    private boolean orbit(Studio s,double t,float partial,Craft c){
        // La separación y el encendido se ven en tiempo real. Tras el encendido,
        // aceleramos de forma continua hasta el cambio a la dimensión lunar.
        double split=18.25, burn=split+(StarshipFlight.IGNITION-StarshipFlight.SPLIT)/20d;
        double ramp=max(0,(t-burn-1)/(26-burn-1));
        double clock=t<split?mix(StarshipFlight.EARTH_END,StarshipFlight.SPLIT,(t-13)/(split-13)):
            StarshipFlight.SPLIT+(t-split)*20+(StarshipFlight.END-StarshipFlight.SPLIT-(26-split)*20)*ramp*ramp;
        // La traslación orbital excede la distancia de render. Registrar tramos
        // contiguos mantiene al piloto del servidor cerca de los chunks en pantalla.
        int last=firstTick+path.length-1;
        if(clock>last&&last<StarshipFlight.END-1){
            s.command(p->record(p,last,min(last+64,StarshipFlight.END-1)));
            return false;
        }
        Vec3 v=replay(s,c,clock,partial,false,0,0);
        double a=toRadians(StarshipFlight.pitch(clock));
        Vec3 axis=new Vec3(0,cos(a),sin(a));
        if(t<18){
            double u=ease((t-13)/5);
            Vec3 center=v.subtract(axis.scale(18));
            view(s,center,58-6*u,12-5*u,-54+34*u,0,-3,0);
        }else if(t<21.5){
            double u=ease((t-18)/3.5);
            Vec3 joint=v.subtract(axis.scale(18));
            view(s,joint,45+6*u,-6+10*u,-8+20*u,0,-1,0);
        }else{
            double u=ease((t-21.5)/4.5);
            Vec3 center=v.subtract(axis.scale(6));
            view(s,center,32+9*u,-8+21*u,26-19*u,0,-2,0);
        }
        return s.cut(t<18?13:t<21.5?18:21);
    }

    private boolean descent(Studio s,double t,float partial,Craft c){
        double age=t<33?(t-26)*80:t<40?560+(t-33)*40:t<45?840+(t-40)*40:1040+(t-45)*20;
        var v=replay(s,c,age,partial,t>=40&&t<45,-11+9*ease((t-40)/5),14+3*sin(t-40));
        if(t<33){
            double u=(t-26)/7;
            arc(s,v,43-7*u,-2-43*u,7+21*u,12.7);
        }else if(t<40){
            double u=(t-33)/7;
            view(s,v,18-6*u,-3+4*u,10+4*u,1,4.4,1.6);
        }else if(t>=45&&t<48){
            double u=(t-45)/3;
            view(s,at(site),-10+6*u,3.1+1.1*u,34-1.5*u,0,14.3,0);
        }else if(t>=48){
            double u=ease((t-48)/5);
            view(s,at(site),8.5-4.6*u,1.4+.32*u,12.4-u,4.1-3.7*u,2.1+.6*u,4.4);
        }
        // Reproducir la capa de regolito en el momento de contacto de la toma,
        // después de que el servidor haya calculado la trayectoria completa.
        int pulse=(int)age/2;
        double power=LunarDescent.dust(v.y-site.getY());
        if(power>0&&pulse>dust&&t>=45){
            dust=pulse;
            for(int i=0;i<ceil(8*power);i++){
                double a=pulse*2*1.199981615+i*PI/4,r=4.1+.85*sin(pulse*1.42+i*4.3);
                double dx=cos(a),dz=sin(a),x=v.x+r*dx,z=v.z+r*dz;
                // El cliente no recibe el mapa de altura sin hojas del servidor.
                // Muestrear directamente las tres cotas posibles de la zona de apoyo.
                var soil=BlockPos.containing(x,site.getY()-1,z);
                for(int j=0;j<2&&s.mc.level.isEmptyBlock(soil);j++)soil=soil.below();
                var state=s.mc.level.getBlockState(soil);
                if(state.isAir())continue;
                int floor=soil.getY()+1;
                if((pulse+i)%3==0)s.mc.level.addParticle(ParticleTypes.CLOUD,true,x,floor+.12,z,dx*.55,-.008,dz*.55);
                else s.mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK,state),true,x,floor+.06,z,1.5*dx,.03,1.5*dz);
            }
        }
        if(!s.cut(t<33?26:t<40?33:t<45?40:t<48?45:48))return false;
        if(t==40){
            // Ya estamos en la cabina mirando el horizonte. Descartar los renders
            // mientras el cliente compila las laderas que quedan detrás de la nave.
            // Studio mantiene el fotograma 960 hasta que la imagen esté lista.
            if(cabinFrames<24||cabinFrames<96&&!s.mc.levelRenderer.hasRenderedAllChunks()){
                cabinFrames++;return false;
            }
            System.out.println("LUNA FILM · horizonte listo en "+s.frame+" tras "+cabinFrames+" renders de cabina");
        }
        return true;
    }

    private boolean surface(Studio s,double t,float partial){
        var level=s.mc.level;
        if(!(level.getBlockEntity(site.south(7)) instanceof Machine m)||!m.state.getBoolean("directLanded"))return false;
        if(t>=58&&!(level.getBlockEntity(base.north(2)) instanceof Machine))return false;
        if(t<57){
            double u=ease((t-53)/4);
            view(s,at(site),4.3-2*u,1.16+.64*u,11+1.1*u,0,1.12+.6*u,7.9-.7*u);
        }else if(t<62){
            double u=(t-57)/5;
            view(s,at(base),-12+6*u,9-5*u,16-2*u,.3,1.3,2.2);
        }else if(t<72){
            boolean opened=level.isEmptyBlock(base.south(Airlock.OUTER));
            boolean inner=level.isEmptyBlock(base.south(Airlock.INNER));
            if(opened!=(t>=63&&t<64)||inner!=(t>=69&&t<71))return false;
            double z=8.35-3.73*ease((t-63)/1.07)-.08*ease((t-64)/5)-3.1*ease((t-69)/2.45);
            double x=.08*sin((t-62)*1.4),pitch=.06*cos(t*1.2);
            view(s,at(base),x,1.46+pitch,z,-x,1.19+pitch,z-2.2);
            if(t>=64&&t<68.5&&steam<(int)(t*5)){
                steam=(int)(t*5);
                double side=(steam&1)==0?1:-1;
                s.mc.level.addParticle(t<66?ParticleTypes.CLOUD:ParticleTypes.END_ROD,true,
                    base.getX()+.5+.37*side,base.getY()+.61+.25*cos(steam),base.getZ()+4.22,
                    .008*side,.011,-.015);
            }
        }else if(t<77){
            double u=ease((t-72)/5);
            view(s,at(base),-.13+.28*u,1.47-.15*u,1.4-.86*u,0,.97,-1.94);
        }else if(t<83){
            if(!level.getBlockState(base.offset(8,3,-7)).is(Orbital.block("ala_solar")))return false;
            double u=(t-77)/6;
            view(s,at(base),21-8*u,16-5*u,13-18*u,0,1,-8-3*u);
        }else if(t<90){
            if(!(level.getEntity(rv) instanceof Craft car))return false;
            double u=(t-83)/7;
            var frame=sample(roverPath,min(8,u*10));
            place(car,frame.pos,frame.yaw,0);car.tickCount=100+(int)floor(140*u);
            RoverTracks.sample(car);
            arc(s,frame.pos,5.7-.8*u,80-69*u,3.11-1.22*u,1.05);
        }else if(t<97){
            if(!(level.getEntity(buggy) instanceof Craft car)||s.mc.player.getVehicle()!=car)return false;
            double u=(t-90)/7;
            var frame=sample(drivePath,u*90);
            place(car,frame.pos,frame.yaw,0);car.tickCount=80+(int)floor(u*90);
            RoverTracks.sample(car);
            double a=toRadians(frame.yaw);
            place(s.mc.player,frame.pos.add(-.38*cos(a),.82,-.38*sin(a)),frame.yaw,3);
            s.mc.player.yHeadRot=s.mc.player.yHeadRotO=frame.yaw;
            arc(s,frame.pos,6.3+u,28-74*u,3.23+1.71*u,1.05);
        }else{
            if(!(level.getEntity(arm) instanceof Craft car)||s.mc.player.getVehicle()!=car)return false;
            car.tickCount=100+(int)floor((t-97)*20);
            if(t<101){
                double u=(t-97)/4;
                view(s,digger,8-5*u,5.8-2*u,12-1.7*u,0,1.16,.2);
            }else{
                double u=(t-101)/5;
                view(s,digger,5.7-1.52*u,1.63+.61*u,2.86+2.83*u,.82,1.28,1.2);
            }
        }
        // Un cambio de bloque puede tardar varios renders en aparecer en la malla del chunk.
        if(!s.cut(t<57?53:t<58?57:t<62?58:t<63?62:t<64?63:t<69?64:t<71?69:
            t<72?71:t<77?72:t<83?77:t<90?83:t<97?90:t<101?97:101))return false;
        if(t==69){
            // La última ráfaga de Airlock.tick llega antes de la apertura interior.
            // Al reasignar el mismo nivel se vacían las partículas activas y en cola
            // sólo en este cliente de rodaje. La descontaminación ya quedó grabada.
            s.mc.particleEngine.setLevel(level);
            System.out.println("LUNA FILM · esclusa despejada en "+s.frame);
        }
        return true;
    }

    private boolean climb(Studio s,double t,float partial,Craft c){
        double tick=t<113?(t-106)*60:420+138*(t-113);
        var pos=replay(s,c,tick,partial,false,180,0);
        if(t<109){
            double u=(t-106)/3;
            view(s,at(site),-7-6*u,3+5*u,14+8*u,0,3.4+7.8*min(1,u*1.8),4);
        }else if(t<113){
            double u=(t-109)/4;
            view(s,pos,17+11*u,5+7*u,41+6*u,0,10-8*u,0);
        }else{
            double u=(t-113)/5;
            arc(s,pos,54-5*u,42+55*u,5+14*u,1+7*u);
        }
        return s.cut(t<109?106:t<113?109:113);
    }
}
