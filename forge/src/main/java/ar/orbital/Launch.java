package ar.orbital;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.item.ItemStack;
import java.util.*;

final class Launch {
    static boolean light(String k){return k.contains("dragon")||k.contains("carga");}
    static boolean dragon(String k){return k.contains("dragon");}
    static String prepare(Machine m,String id){
        CompoundTag t=m.state;
        if(m.service>0)return "Mantenimiento en curso";
        if(id.equals("reposicion_a")&&!t.getBoolean("soloB"))return "Recuperá primero la nave superior";
        if(id.equals("pesada")&&t.getBoolean("soloB"))return "Usá Reponer Super Heavy";
        if(light(id)){
            var net=Book.data(m);
            if(dragon(id)){
                if(net.getInt("iss")<7)return "Completá las 7 entregas básicas de la ISS antes de montar Dragon";
                if(net.getBoolean("dragon"))return "Dragon ocupa el puerto de la ISS";
            }
        }
        if(id.equals("reapilar")&&!t.getBoolean("pair"))return "Recuperá ambas etapas";
        if(id.equals("reposicion_b")&&!t.getBoolean("soloA"))return "Falta Super Heavy disponible";
        if(id.equals("pesada")&&t.getBoolean("soloA"))return "Usá Reponer B";
        if((id.startsWith("revuelo")||id.equals("estreno_dragon"))&&!t.getBoolean("first"))return "Falta etapa Falcon";
        if(id.equals("revuelo_dragon")&&!Book.data(m).getBoolean("returned"))return "Falta recuperar Dragon";
        if(id.equals("pesada")&&t.getBoolean("pair"))return "Usá Reapilar";
        if(id.equals("falcon_dragon")&&t.getBoolean("first"))return "Usá Integrar Dragon";
        if(id.equals("falcon_carga")&&t.getBoolean("first"))return "Usá Revuelo";

        return "";
    }
    static void reserve(Machine m,String id){
        BoosterRecovery.reserve(m,id);
        if(id.equals("revuelo_dragon"))DragonRecovery.reserve(m);
        if(id.equals("reposicion_a")){
            m.state.putBoolean("soloB",false);m.state.putUUID("aID",UUID.randomUUID());m.state.putInt("a",0);
        }else if(id.equals("reapilar"))m.state.putBoolean("pair",false);
        else if(id.equals("reposicion_b")){m.state.putBoolean("soloA",false);m.state.putUUID("bID",UUID.randomUUID());m.state.putInt("b",0);}
        else if(id.startsWith("revuelo")||id.equals("estreno_dragon"))m.state.putBoolean("first",false);
        else if(id.startsWith("falcon")){m.state.putBoolean("first",false);m.state.putUUID("fID",UUID.randomUUID());m.state.putInt("f",0);}
        else if(!id.equals("desechable")){for(String stage:List.of("a","b")){m.state.putUUID(stage+"ID",UUID.randomUUID());m.state.putInt(stage,0);}}
    }
    // Los brazos conservan la misma trayectoria aunque cambie la duración del reacople.
    static int normalized(Machine m,int progress){
        return m.recipe.equals("reapilar")&&m.work>0?(int)(4800L*progress/m.work):progress;
    }
    static String phase(Machine m){return phase(m.recipe,normalized(m,m.progress));}
    static String phase(String recipe,int progress){
        int s=progress/20;
        if(light(recipe))return s<120?"Presentación":s<240?"Soldadura":s<300?"Equipos":"Carga y cierre";
        if(recipe.equals("reapilar"))return s<120?"Apilado":"Inspección";
        if(recipe.equals("reposicion_a")&&s<36)return "Traslado a la cuna";
        if(recipe.equals("reposicion_b")||recipe.equals("reposicion_a")&&s>=780)s+=780;
        if(s<120)return "Base";
        if(s<480)return "Anillo A · "+(1+(s-120)/60);
        if(s<660)return "Motores y rejillas";
        if(s<780)return "Adaptador";
        if(s<1140)return "Anillo B · "+(1+(s-780)/60);
        return s<1320?"Bodega y nariz":s<1560?"Escudo":s<1680?"Apilado":"Inspección";
    }
    static void workshopSound(Machine m){
        if(m.recipe.equals("reapilar")){
            int last=normalized(m,Math.max(0,m.progress-1)),now=normalized(m,m.progress);
            boolean cradle=BoosterRecovery.mk2(m)&&BoosterRecovery.kit(m);
            for(int t=last+1;t<=now;t++){
                if(cradle&&t<2400)RecoveryAudio.restack(m,t);
                else stackSound(m,31200+t);
            }
            return;
        }
        int tick=m.progress+(m.recipe.equals("reposicion_b")?15600:0);
        if(m.recipe.equals("reposicion_a")&&tick<2400&&!m.state.getBoolean("compact")){
            switch(tick){
                case 1,400,940 -> m.sound("motor",1.2f,.83f);
                case 120,320,640,760 -> m.sound("winch",1.2f,.92f);
                case 318,720 -> m.sound("lock",1,.88f);
            }
            if(tick<=480)return;
            tick=(tick-480)*5/4;
        }
        if(m.recipe.equals("reposicion_a")&&tick>=15600)tick+=15600;
        int s=tick/20,t=tick%1200,x=0,y=1;
        String sound="";
        float pitch=1;
        if(s<120){
            // Los doce sectores de la bancada llegan a su asiento cada ocho segundos.
            if(tick>=500&&(tick-500)%160==0||tick==2360)sound="lock";
            else if(tick==1760)sound="motor";
            pitch=.89f;
        }else if(s<480||s>=780&&s<1140){
            boolean upper=s>=780;
            int ring=(s-(upper?780:120))/60;
            x=upper?16:0;y=2+4*ring;
            if(t==1||t==480)sound="motor";
            else if(t==260||t==599)sound="lock";
            else if(t%40==0&&(t>=280&&t<480||t>=600&&t<1000))sound="weld";
            else if(t==1080)sound=ring%2==0?"weld":"lock";
            else if(t==1160)sound="scan";
        }else if(s<660){
            int slide=(tick-9600)%600;
            if(slide==(s<510?120:20))sound="motor";
            else if(slide==550)sound="lock";
            pitch=.86f;
        }else if(s<780){
            y=25;
            if(tick==660*20||tick==735*20)sound="winch";
            else if(tick==691*20||tick==774*20)sound="lock";
            pitch=.88f;
        }else if(s<1320){
            if(tick%20!=0)return;
            x=16;
            // Tres campanas de B y doce gajos de la nariz. El arco recorre cada
            // unión desde que asienta el gajo hasta nueve segundos más tarde.
            int engine=s-1140,arc=(s-1164)%13;
            if(engine<72&&engine%24==(engine<24?6:1))sound="motor";
            else if(engine<72&&engine%24==22)sound="lock";
            else if(s>=1164&&(arc==0||arc==3||arc==6)){
                sound="weld";y=22+arc/3;
            }
        }else if(s<1560){
            // Un aplicador por sector, con dos medias pasadas de diez segundos.
            int panel=(s-1320)/20;
            x=16;y=2+4*(panel/2);
            if(tick%200==0)sound="motor";
            else if(tick%400==390)sound="lock";
            pitch=panel%2==0?.92f:1.04f;
        }else{
            stackSound(m,tick);
            return;
        }
        if(sound.isEmpty())return;
        var level=m.getLevel();
        // La segunda bahía queda 16 bloques al este. Compensar el alcance de
        // las fuentes altas para que se siga oyendo la pasada desde el control.
        float range=Math.max(1.28f,(float)(Math.hypot(x,y)+10)/16);
        var at=Frames.axis(m).offset(x,y,0);
        level.playSound(null,at,Orbital.sounds.get(sound).get(),net.minecraft.sounds.SoundSource.BLOCKS,
            range,pitch*(.96f+level.random.nextFloat()*.08f));
    }
    private static void stackSound(Machine m,int tick){
        if(tick==31200||m.recipe.equals("reapilar")&&tick==31201||tick==32000||tick==32900)
            m.sound("motor",1.2f,.83f);
        else if(tick==33600)m.sound("lock",1.1f,.86f);
        else if(tick==1686*20||tick==1696*20)m.sound("winch",1.2f,.85f);
        else if(tick>=1714*20&&tick<=1786*20&&(tick-1714*20)%480==0)m.sound("scan",.8f,1);
    }
    static int fuelMB(Machine m,String k){
        int base=fuel(m,k)*1000;
        return BoosterRecovery.armed(m)?base+base*BoosterConfig.fuelPercent()/100:base;
    }
    static int fuel(Machine m,String k){
        if(k.equals("luna"))return 96;
        return light(m.vehicle)?(dragon(m.vehicle)?10:12):18+(Book.units(k)+3)/4+(m.vehicle.equals("desechable")?0:4);
    }
    static Map<String,Integer> manifest(String k,CompoundTag t){
        Map<String,Integer> a=new LinkedHashMap<>();
        if(k.equals("luna")){
            a.put("filtro",1);if(!t.getBoolean("camp"))a.put("m01",1);
        }else if(k.equals("robot")){a.put("rv01",1);a.put("descensor",1);}
        else if(!k.equals("expedicion")&&!k.equals("crew"))a.put(k,1);
        if(k.equals("capsula")||Book.surface(k))a.put("palet",1);
        if(k.equals("crew")&&t.getInt("issFilter")<1800)a.put("filtro",1);
        if(k.equals("expedicion")){
            a.put("l01",1);a.put("m01",1);a.put("filtro",7);a.put("baliza",2);
            if(!t.getBoolean("sinAuto"))a.put("r01",1);
        }
        return a;
    }
    // El vehículo es carga física opcional del primer despliegue. Una segunda ida
    // antes de instalar M-01 conserva la unidad ya enviada, aunque la partida se recargue.
    static Map<String,Integer> manifest(Machine m,String k,CompoundTag t){
        var bill=manifest(k,t);
        if(k.equals("luna")&&bill.containsKey("m01")&&!t.getBoolean("auto")&&m.store.count("r01")>0)
            bill.put("r01",1);
        return bill;
    }
    // Una reserva por recurso compartido sobrevive a la descarga del chunk.
    static String berth(String k){
        if(k.startsWith("iss_")||k.equals("muelle"))return "inboundStation";
        if(Book.surface(k))return "inboundLander";
        return switch(k){
            case "tanque_aux","cisterna"->"inboundTank";
            case "luna"->"inboundMoon";
            case "expedicion","capsula"->"inbound_"+k;
            default->"";
        };
    }
    static void freeBerth(Machine m){
        var slot=berth(m.mission);
        if(slot.isEmpty()||!m.state.hasUUID("launch"))return;
        var t=Book.data(m);
        if(t.hasUUID(slot)&&m.state.getUUID("launch").equals(t.getUUID(slot))){
            t.remove(slot);t.remove(slot+"Origin");
        }
    }
    static boolean compatible(String vehicle,String mission){
        if(vehicle.isEmpty()||vehicle.equals("desechable"))return false;
        if(!light(vehicle))return mission.equals("luna")||Book.surface(mission);
        if(dragon(vehicle))return mission.equals("crew");
        return mission.equals("robot")||Book.cargo.contains(mission)&&!Book.surface(mission)&&!mission.equals("expedicion");
    }
    static String check(Machine m,ServerPlayer p,String k){
        if(m.vehicle.isEmpty()||m.flight!=0)return "Falta vehículo montado";
        var job=Plans.current("controlador",m.vehicle,0);if(job==null)return "Plano incorrecto";
        if(!compatible(m.vehicle,k))return "Carga incompatible";
        if(k.equals("luna")){
            String reason=DirectFlight.check(m,p);if(!reason.isEmpty())return reason;
        }
        boolean compact=m.state.getBoolean("compact")&&Book.data(m).getBoolean("demo");
        if(compact&&!k.equals(m.state.getBoolean("compactFalcon")?"repetidor":"luna"))return "Elegí la carga de la demostración";
        String why=compact?TestPad.check(m):Frames.structure(m,job);if(!why.isEmpty())return why;
        why=Frames.clear(m,light(m.vehicle));if(!why.isEmpty())return why;
        var l=(ServerLevel)m.getLevel();var t=Book.data(m);
        var o=Frames.axis(m);
        if(!compact){
            why=Frequencies.ready(m);if(!why.isEmpty())return why;
        }
        if(l.dimension()!=Level.OVERWORLD)return "Solo en Tierra";
        var slot=berth(k);
        if(!slot.isEmpty()&&t.hasUUID(slot)){
            var start=BlockPos.of(t.getLong(slot+"Origin"));
            if(!l.hasChunkAt(start)||l.getBlockEntity(start) instanceof Machine active&&active.flight>0
                &&active.state.hasUUID("launch")&&active.state.getUUID("launch").equals(t.getUUID(slot)))
                return "Esperá la entrega desde "+start.toShortString();
        }
        if(m.vehicle.equals("desechable")&&(k.equals("tanque_aux")||k.equals("cisterna")))return "Usá una nave recuperable";
        if(k.equals("l01")&&t.getBoolean("l01"))return "L-01 ya está en órbita lunar";
        if(k.equals("robot")&&(t.getInt("repetidor")<1||!t.getBoolean("signal")))return "Falta satélite operativo";
        if(k.equals("robot")&&(t.getBoolean("rover")||t.hasUUID("roverLaunch")))return "RV-01 ya está en la Luna";
        if(k.equals("crew")){
            if(t.getInt("iss")<7||t.getInt("issFE")<=0||t.getBoolean("dragon"))return "Sin energía en la ISS o puerto ocupado";
            var access=DragonAccess.check(m,p);if(!access.isEmpty())return access;
            if(!m.team.equals(Worlds.team(p)))return "Volvé al equipo de la misión";
            if(!t.getBoolean("seal")&&!Airlock.ready(p))return "Fuga en la ISS · usá un traje EVA cargado para reparar";
            if(!p.isCreative()&&!Gear.suit(p))return "Equipá el traje completo";
        }
        if(k.startsWith("iss_")||k.equals("muelle")){
            int n=t.getInt("iss");
            if(n<7&&!Book.station.get(n).equals(k))return "Sigue "+Book.station.get(n);
            if(n>=7&&Book.station.contains(k)&&!k.equals("iss_nodo")&&!k.equals("iss_energia")&&!k.equals("iss_habitat"))return "Ya instalado";
            if(!Book.station.contains(k)&&t.getBoolean(k))return "Módulo ya instalado";
        }
        if(!Book.surface(k)&&Book.cargo.indexOf(k)>=Book.cargo.indexOf("tanque_aux")&&!t.getBoolean("muelle"))return "Falta muelle pesado";
        if(k.equals("tanque_aux")&&t.getBoolean(k)||k.equals("capsula")&&t.getBoolean(k)||k.equals("expedicion")&&t.getBoolean(k))return "Ya está en órbita";
        if(k.equals("cisterna")&&(!t.getBoolean("tanque_aux")||t.getInt("ch4")>=96000))return "Revisá tanque externo";
        if(Book.surface(k)&&!t.getBoolean("camp"))return "Falta desplegar M-01";
        if(Book.surface(k)&&!t.getString("cargo").isEmpty())return "Bodega lunar ocupada";
        int n=fuelMB(m,k);
        int extra=k.equals("cisterna")?Math.min(16000,96000-t.getInt("ch4")):0;
        int ox=k.equals("crew")||k.equals("luna")?6000:k.equals("iss_reciclaje")?12000:k.equals("expedicion")?12000:0;
        if(m.store.fluid[0]<4000)return "Agua de plataforma · 4.000 mB";
        // En Falcon el metano de la cisterna es carga. Nunca se descuenta del combustible de aviación.
        if(m.store.fluid[1]<n+extra||m.store.fluid[light(m.vehicle)?3:2]<n)
            return "Se requieren "+(n+extra)+" mB de LOX y "+n+" mB de "+(light(m.vehicle)?"combustible de aviación":"metano");
        if(m.store.fluid[2]<extra)return "La cisterna necesita "+extra+" mB de metano";
        if(m.store.gas[0]<ox)return "Falta O₂ gaseoso · "+ox;
        if(m.store.fe<60000)return "Reservá 60.000 FE";
        return m.store.missing(manifest(m,k,t));
    }
    static String remoteCheck(Machine m,ServerPlayer p,String k){
        if(p==null||!p.isAlive()||p.isSpectator()||m==null||!m.kind().equals("controlador")
            ||m.getLevel()!=p.level()||!m.allowed(p)||!m.team.equals(Worlds.team(p)))return "Sin permiso de misión";
        if(m.countdown>0||m.flight>0||m.work>0||m.service>0)return "Plataforma ocupada";
        if(k.equals("crew"))return "Dragon requiere tripulación en la torre";
        if(!Worlds.actions(m).contains(k))return "Carga incompatible";
        return check(m,null,k);
    }
    static String remote(Machine m,Machine desk,ServerPlayer p,String k){
        if(desk==null||p==null||p.level()!=desk.getLevel()||!desk.kind().equals("escritorio")
            ||p.distanceToSqr(Vec3.atCenterOf(desk.getBlockPos()))>64||!desk.allowed(p)
            ||!desk.team.equals(Worlds.team(p))||Frequencies.remotePad(desk,p)!=m)return "Revisá el enlace con la plataforma";
        String why=remoteCheck(m,p,k);if(!why.isBlank())return why;
        m.operator=p.getUUID();m.mission=k;m.countdown=600;m.state.putUUID("launch",UUID.randomUUID());
        LaunchTickets.open(m,desk);m.status="Automático · 30 s";countdown(m,30);m.sync();return "";
    }
    static void request(Machine m,ServerPlayer p,String k){
        if(m.countdown>0||m.flight>0||m.work>0)return;
        String err=check(m,p,k);
        if(!err.isEmpty()){m.warn(p,err);m.status=err;return;}
        if((k.equals("crew")||k.equals("luna"))&&!DragonAccess.begin(m,p)){m.warn(p,"No se pudo iniciar el embarque");return;}
        LaunchTickets.close(m);
        m.operator=p.getUUID();m.mission=k;m.countdown=600;
        m.status="Cuenta · 30 s";countdown(m,30);
        m.state.putUUID("launch",UUID.randomUUID());m.sync();
    }
    // El reloj del servidor marca cada pulso. Al abortar no queda una pista de 30 s sonando.
    private static void countdown(Machine m,int seconds){
        var level=(ServerLevel)m.getLevel();
        var axis=Frames.axis(m);
        if(seconds>0&&(seconds<=10||seconds%5==0)){
            String cue=seconds==30?"countdown":seconds<=3?"count_final":"count_tick";
            float pitch=switch(seconds){
                case 25->.84f;
                case 20->.89f;
                case 15->.94f;
                case 2->1.05946f;
                case 1->1.12246f;
                default->1f;
            };
            level.playSound(null,axis.above(2),Orbital.sounds.get(cue).get(),net.minecraft.sounds.SoundSource.BLOCKS,2.4f,pitch);
        }
        String clock=seconds==0?"§6Encendido":(seconds<=3?"§6":"§f")+"T-"+(seconds<10?"0":"")+seconds+" s";
        String vehicle=light(m.vehicle)?"Falcon 9":"Starship";
        for(var sp:level.getEntitiesOfClass(ServerPlayer.class,new AABB(axis).inflate(28))){
            boolean pilot=!m.state.contains("remoteDesk")&&(m.mission.equals("crew")||m.mission.equals("luna"))&&sp.getUUID().equals(m.operator);
            boolean close=Math.hypot(sp.getX()-axis.getX()-.5,sp.getZ()-axis.getZ()-.5)<21;
            String hint=pilot&&m.mission.equals("luna")?"§bStarship · "+(seconds>=27?"Acceso":seconds>=20?"Ascensor":seconds>=18?"Pasarela":"Cabina"):pilot?"§bDragon · "+(seconds>=27?"Acceso":seconds>=21?"Ascensor":seconds>=16?"Pasarela":seconds>=10?"Cabina":"Torre libre"):close?"§eAlejate a 21 bloques":vehicle;
            m.warn(sp,clock+" §8· §f"+hint);
        }
    }
    private static void hold(Machine m,int tick,String reason){
        boolean change=m.flight!=tick+1||!m.status.equals(reason);
        m.flight=tick;
        m.status=reason;
        if(change||m.getLevel().getGameTime()%10==0)m.sync();else m.setChanged();
    }
    static void tick(Machine m){
        var l=(ServerLevel)m.getLevel();var o=Frames.axis(m);ServerPlayer p=m.pilot();
        if(m.countdown>0){
            int t=--m.countdown;
            if(m.mission.equals("crew"))DragonAccess.lift(m,-t);
            boolean automatic=m.state.contains("remoteDesk");
            if(!automatic&&m.mission.equals("luna"))DirectFlight.lift(m,-t);
            if(t%20==0){
                String err=check(m,automatic?null:p,m.mission);
                if(!err.isEmpty()){
                    DragonAccess.abort(m);LaunchTickets.close(m);m.countdown=0;m.status=err;m.sync();
                    for(var sp:l.getEntitiesOfClass(ServerPlayer.class,new AABB(o).inflate(28)))
                        m.warn(sp,"§6Cuenta cancelada §8· §f"+err);
                    return;
                }
                countdown(m,t/20);
                if(t==140)m.sound("vent",2.1f,.86f);
                if(t<=140)for(int side:new int[]{-1,1})l.sendParticles(ParticleTypes.CLOUD,o.getX()+.5+side*4,o.getY()+.4,o.getZ()+.5,18,1.5,.3,1.7,.101);
                m.status="Cuenta · "+(t/20)+" s";m.sync();
            }
            if(t==0){
                String k=m.mission;var data=Book.data(m);
                var bill=manifest(m,k,data);
                if(!m.store.pay(bill)){DragonAccess.abort(m);LaunchTickets.close(m);m.status="Falta carga";m.sync();return;}
                if(k.equals("luna")&&bill.containsKey("r01"))data.putBoolean("auto",true);
                var slot=berth(k);
                // La misión con tripulación ya queda reservada por directLaunch.
                if(!slot.isEmpty()&&(automatic||!k.equals("luna"))){
                    data.putUUID(slot,m.state.getUUID("launch"));
                    data.putLong(slot+"Origin",m.getBlockPos().asLong());
                }
                int transfer=k.equals("cisterna")?Math.min(16000,96000-data.getInt("ch4")):0;
                int n=fuelMB(m,k);
                m.store.fluid[0]-=4000;m.store.fluid[1]-=n+transfer;m.store.fluid[light(m.vehicle)?3:2]-=n;m.store.fluid[2]-=transfer;
                m.store.gas[0]-=k.equals("crew")||k.equals("luna")?6000:k.equals("iss_reciclaje")||k.equals("expedicion")?12000:0;
                m.consume(60000);m.flight=1;m.status="Encendido";m.state.putInt("transfer",transfer);
                data.putLong("home",m.getBlockPos().asLong());
                m.sound("start",2.6f,light(m.vehicle)?1.12f:1);m.state.putBoolean("delivered",false);
                if(k.equals("luna")&&!automatic)DirectFlight.ignite(m,data);
                BoosterRecovery.ignite(m);
                if(k.equals("robot"))data.putUUID("roverLaunch",m.state.getUUID("launch"));
                if(k.equals("crew")){
                    data.putInt("issO2",Math.min(24000,data.getInt("issO2")+6000));
                    if(data.getInt("issFilter")<1800)Book.inc(data,"issFilter",1800);
                    data.putBoolean("dragon",true);
                    DragonRecovery.take(l,data);
                    data.putLong("home",m.getBlockPos().asLong());
                    DragonAccess.launch(m,data);
                }
                m.sync();
            }
            m.setChanged();return;
        }
        boolean direct=m.mission.equals("luna")&&!m.state.contains("remoteDesk");
        if(direct&&DirectFlight.paused(m))return;
        BoosterRecovery.tick(m);
        if(direct){
            if(m.state.getBoolean("away"))return;
            if(m.flight==1799){DirectFlight.hold(m);return;}
        }
        int f=m.flight++;
        if(f<260){
            double rise=rise(f);
            if(f%10==1)burn(l,o.above((int)rise),f<90);
            if(f==64)m.sound("engine",2.3f,light(m.vehicle)?1.14f:1);
            if(f<142&&f%4==1)for(int side:new int[]{-1,1})l.sendParticles(ParticleTypes.CLOUD,o.getX()+.5+side*(3+f*.068),o.getY()+1+f*.02,o.getZ()+.5,14,2.4,1.55,2,.1);
            if(f%4==1)l.sendParticles(ParticleTypes.CLOUD,o.getX()+.5,o.getY()+rise,o.getZ()+.5,12,1.2,.5,1.2,.06);
        }
        if(f==60){Worlds.award(p,"despegue");if(m.mission.equals("robot"))Worlds.award(p,"precursor");}
        if(f==540&&!m.mission.equals("luna"))m.sound("settle",1,.8f);
        if(f>=1800&&!m.state.getBoolean("delivered")){
            if(!Worlds.deliver(m)){
                String obstruction=Book.data(m).getString("obstruction");
                hold(m,1800,obstruction.isEmpty()?"En espera · destino":"Despejá el conector · "+obstruction);return;
            }
            m.state.putBoolean("delivered",true);
        }
        if(f>=1800&&m.state.getInt("transfer")>0){
            if(!m.consume(40)){hold(m,1800,"Bomba sin energía");return;}
            var data=Book.data(m);int n=Math.min(10,m.state.getInt("transfer"));
            n=Math.min(n,96000-Math.max(data.getInt("ch4"),data.getInt("lox")));
            if(n<=0){m.state.putInt("transfer",0);}
            else{
                Book.inc(data,"ch4",n);Book.inc(data,"lox",n);Book.inc(m.state,"transfer",-n);
                if(data.getInt("ch4")==96000)Worlds.award(p,"tanque");
            }
            if(m.state.getInt("transfer")>0){hold(m,1800,"Trasvase");return;}
        }
        if(f==1800)freeBerth(m);
        if(f>=1800&&f<3000)RecoveryAudio.returnTick(m,f);
        if(f%10==0&&f<3000){
            if(light(m.vehicle))m.status=f<60?"Encendido":f<540?"Ascenso":f<1300?"Separación":f<1800?"Inserción orbital":"Retorno";
            else m.status=f<60?"Encendido":f<StarshipFlight.EARTH_END?"Ascenso":f<StarshipFlight.SPLIT?"Órbita · etapas acopladas":
                f<StarshipFlight.IGNITION?"Separación":f>=1800?"Retorno de Starship":switch(BoosterRecovery.phase(m)){
                    case BOOSTBACK -> "Retorno de Super Heavy";
                    case LANDING -> "Descenso de Super Heavy";
                    case CAUGHT -> "Super Heavy capturado";
                    case LOST -> "Super Heavy perdido · "+BoosterRecovery.failure(m);
                    default -> "Transferencia lunar";
                };
            m.sync();
        }
        if(f>=3000){
            if(!m.vehicle.equals("desechable")){
                boolean falcon=light(m.vehicle);
                boolean keepB=m.mission.equals("tanque_aux");
                boolean compact=m.state.getBoolean("compact")&&Book.data(m).getBoolean("demo");
                if(!falcon&&!keepB&&!compact&&!Frames.check(m,"torre",null).isEmpty()){
                    hold(m,3000,"Torre incompleta");return;
                }
                if(m.mission.equals("cisterna")&&!m.store.insert(new ItemStack(Orbital.item("cisterna")),true)){
                    hold(m,3000,"Vaciá la salida de la cisterna");return;
                }
                if(falcon){
                    land(m,"f");m.state.putBoolean("first",true);
                }else{
                    boolean recovered=BoosterRecovery.dock(m);
                    if(keepB){
                        m.state.remove("bID");m.state.remove("b");m.state.remove("soloB");
                        if(recovered)m.state.putBoolean("soloA",true);
                    }else{
                        land(m,"b");m.state.putBoolean(recovered?"pair":"soloB",true);
                        Worlds.award(p,"captura");
                    }
                }
                if(m.vehicle.startsWith("re"))Worlds.award(p,"reuso");
                if(m.mission.equals("cisterna"))m.store.insert(new ItemStack(Orbital.item("cisterna")),false);
            }
            LaunchTickets.close(m);
            m.flight=0;m.vehicle="";
            m.status=!light(m.recipe)&&m.state.getBoolean("pair")?"Starship y Super Heavy recuperados":
                !light(m.recipe)&&m.state.getBoolean("soloB")?"Starship recuperada · Super Heavy descartado":
                m.mission.equals("tanque_aux")?"Nave en órbita":"Misión terminada";
            m.mission="";m.sound("radio",.43f,1);m.sync();
        }
        m.setChanged();
    }
    static double rise(int tick){return Math.min(380,Math.pow(Math.max(0,tick-60),2)*0.002);}
    static void burn(ServerLevel l,BlockPos o,boolean side){
        Vec3 c=Vec3.atCenterOf(o);
        for(var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(o).inflate(21,12,21))){
            if(e.isSpectator()||e.getVehicle() instanceof Craft||e.fireImmune())continue;
            double d=Math.hypot(e.getX()-c.x,e.getZ()-c.z),y=e.getY()-c.y;
            int h=(d<=5&&y>=-12&&y<=2||side&&Math.abs(e.getZ()-c.z)<2.5&&d<8&&y<0)?16:d<=12&&Math.abs(y)<=8?8:d<=20&&Math.abs(y)<=6?3:0;
            if(h==0||l.clip(new ClipContext(c.add(0,1,0),e.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,e)).getType()!=HitResult.Type.MISS)continue;
            e.hurt(l.damageSources().inFire(),h);e.setSecondsOnFire(h==16?6:h==8?4:2);
        }
    }
    static void land(Machine m,String k){
        var s=m.state;Book.inc(s,k,1);int n=s.getInt(k);
        m.service+=n%5==0?6000:n%5<=2?1200:1800;
        if(n%5==0){
            s.putBoolean("major"+k,true);
            boolean change=new SplittableRandom(s.getUUID(k+"ID").getLeastSignificantBits()^n).nextInt(4)==0;
            s.putBoolean("motor"+k,change);
            if(change)m.service+=1800;
        }
    }
    static void maintain(Machine m){
        if(m.paused)return;
        if(m.getLevel().getGameTime()%20==0||!m.state.getBoolean("paid")){
            Map<String,Integer> bill=new HashMap<>();
            for(String k:List.of("a","b","f"))if(m.state.getBoolean("major"+k)){
                if(k.equals("b"))bill.put("loseta",12);
                if(k.equals("f"))bill.put("pata",4);else bill.merge("orejetas",1,Integer::sum);
                if(m.state.getBoolean("motor"+k))bill.merge("motor",1,Integer::sum);
            }
            if(!m.state.getBoolean("paid")){
                if(!m.store.pay(bill)){m.stop("Revisión · "+m.store.missing(bill));return;}
                m.state.putBoolean("paid",true);
            }
        }
        if(!BoosterRecovery.review(m)){m.stop("Revisión sin FE");return;}
        m.status="Revisión · "+m.service/20+" s";
        if(--m.service==0){
            for(String k:List.of("a","b","f"))if(m.state.getBoolean("major"+k)){
                Worlds.award(m.pilot(),"quinta");m.state.remove("major"+k);m.state.remove("motor"+k);
            }
            m.state.remove("paid");
            m.status=!light(m.recipe)&&m.state.getBoolean("pair")?
                (BoosterRecovery.overhaul(m)?"Reacondicionamiento · reapilá en Taller":"Etapas listas · reapilá en Taller"):
                !light(m.recipe)&&m.state.getBoolean("soloB")?"Starship lista · reponé Super Heavy":"Etapa disponible";
            m.sound("lock",1,1);
        }
        if(m.service%20==0)m.sync();
    }
}
