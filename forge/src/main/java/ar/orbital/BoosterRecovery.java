package ar.orbital;

import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/** El reloj del propulsor se independiza al soltarlo. La nave sigue teniendo
 * su propio reloj y puede quedarse en la Luna indefinidamente. */
final class BoosterRecovery {
    private BoosterRecovery(){}
    enum Phase {IDLE, ASCENT, BOOSTBACK, LANDING, CAUGHT, LOST}
    static final int LANDING=1320, CAPTURE=1720, PARKED=2000;
    private static final String PHASE="boosterPhase", AGE="boosterTick";
    private static final List<String> TRIP=List.of(PHASE,AGE,"boosterLoss","boosterChannel",
        "boosterCapture","boosterClearance","boosterReview","boosterReviewFE");
    private static final List<String> STAGE=List.of("aID","a","majora","motora","soloA","pair",
        "boosterWear","boosterOverhaul","boosterSpares");

    static Phase phase(Machine m){
        return switch(m.state.getString(PHASE)){
            case "ASCENT" -> Phase.ASCENT;
            case "BOOSTBACK" -> Phase.BOOSTBACK;
            case "LANDING" -> Phase.LANDING;
            case "CAUGHT" -> Phase.CAUGHT;
            case "LOST" -> Phase.LOST;
            default -> Phase.IDLE;
        };
    }
    static int ticks(Machine m){return m.state.getInt(AGE);}
    static boolean mk2(Machine m){return m.state.getBoolean("towerMk2");}
    static boolean kit(Machine m){return m.state.getBoolean("boosterKit");}
    static boolean caught(Machine m){return phase(m)==Phase.CAUGHT;}
    static boolean overhaul(Machine m){return m.state.getBoolean("boosterOverhaul");}
    static boolean spares(Machine m){return m.state.getBoolean("boosterSpares");}
    static int flights(Machine m){return m.state.getInt("a");}
    static String failure(Machine m){return m.state.getString("boosterLoss");}
    static String serial(Machine m){
        return m.state.hasUUID("aID")?m.state.getUUID("aID").toString().substring(0,6).toUpperCase(Locale.ROOT)
            :m.state.getString("boosterSerial");
    }
    // Las partidas previas conservan la última ruta tripulada. Un envío por
    // radio o el despliegue del campamento por sí solos no equivalen al vuelo.
    static boolean completed(CompoundTag team){
        return team.getBoolean("crewMoon")||team.getBoolean("directLanded")||
            team.hasUUID("flight_luna")&&team.contains("directSite")&&team.contains("directHome")&&!team.hasUUID("directLaunch");
    }
    static boolean unlocked(Machine m){
        if(m.getLevel() instanceof ServerLevel level)
            return completed(Book.get(level.getServer()).teams.getCompound(m.team));
        return m.state.getBoolean("crewMoon");
    }
    static boolean armed(Machine m){
        return mk2(m)&&kit(m)&&!m.state.getBoolean("compact")&&!Launch.light(m.vehicle)
            &&!m.vehicle.equals("desechable")&&unlocked(m);
    }
    static void snapshot(Machine m,CompoundTag view){
        for(var k:List.of("towerMk2","boosterKit","a","boosterWear","boosterOverhaul","boosterSpares",
            PHASE,AGE,"boosterLoss","boosterReview","boosterReviewFE","boosterCapture","boosterClearance",
            "boosterJobTicks","boosterJobFE","boosterJobParts")){
            if(m.state.contains(k))view.put(k,m.state.get(k).copy());
        }
        if(m.state.hasUUID("aID"))view.putString("boosterSerial",serial(m));
    }
    static void reserve(Machine m,String job){
        if(job.equals("reapilar")||job.equals("reposicion_b")){
            if(overhaul(m))m.state.putInt("boosterWear",0);
            m.state.remove("boosterOverhaul");m.state.remove("boosterSpares");
        }else if(job.equals("pesada")||job.equals("reposicion_a"))STAGE.forEach(m.state::remove);
        else return;
        TRIP.forEach(m.state::remove);
    }
    static void ignite(Machine m){
        if(!armed(m)||m.vehicle.isEmpty()||!m.state.hasUUID("launch")||phase(m)!=Phase.IDLE)return;
        var n=m.state;
        // Un montaje anterior a las matrículas ya pagó la etapa al despegar.
        if(!n.hasUUID("aID"))n.putUUID("aID",java.util.UUID.randomUUID());
        n.putString(PHASE,Phase.ASCENT.name());n.putInt(AGE,0);
        n.putInt("boosterChannel",n.getInt("frequency"));
        n.putInt("boosterCapture",BoosterConfig.captureFE());
        n.putInt("boosterClearance",BoosterConfig.clearance());
        n.putInt("boosterReviewFE",BoosterConfig.reviewFE());
        n.putInt("boosterReview",BoosterConfig.reviewTicks());
        LaunchTickets.capture(m);
        m.setChanged();
    }
    private static String obstruction(Machine m){
        var n=m.state;
        if(!mk2(m)||!kit(m)||!n.hasUUID("aID"))return "Falta la torre Mk2 o el kit";
        if(n.getInt("boosterChannel")!=n.getInt("frequency"))return "Se perdió la frecuencia";
        LaunchTickets.restoreCapture(m);
        String why=Frequencies.ready(m);
        if(!why.isEmpty())return why;
        for(String group:List.of("torre","portico","base")){
            why=Frames.check(m,group,null);
            if(!why.isEmpty())return why;
        }
        why=Frames.clear(m,false);
        if(!why.isEmpty())return why;
        if(!nearby(m).isEmpty())return "Persona dentro del radio de "+n.getInt("boosterClearance")+" bloques";
        if(!m.consume(n.getInt("boosterCapture")))return "Torre sin energía";
        return "";
    }
    private static List<ServerPlayer> nearby(Machine m){
        var axis=Frames.axis(m);
        int r=m.state.getInt("boosterClearance");
        var zone=new AABB(axis).inflate(r,12,r).expandTowards(0,62,0);
        return m.getLevel().getEntitiesOfClass(ServerPlayer.class,zone,p->p.isAlive()&&!p.isSpectator()
            &&Math.hypot(p.getX()-axis.getX()-.5,p.getZ()-axis.getZ()-.5)<r);
    }
    private static void capture(Machine m){
        var n=m.state;
        String why=obstruction(m);
        if(!why.isEmpty()){
            n.putString(PHASE,Phase.LOST.name());n.putString("boosterLoss",why);
            STAGE.forEach(n::remove);
            n.remove("boosterKit");n.remove("boosterReview");n.remove("boosterReviewFE");
            m.status="Super Heavy perdido · "+why;
            return;
        }
        n.putString(PHASE,Phase.CAUGHT.name());
        int previous=flights(m);
        n.putInt("a",previous+1);
        // Al importar una etapa anterior, su contador también indica el uso.
        int wear=(n.contains("boosterWear")?n.getInt("boosterWear"):previous)+1;
        n.putInt("boosterWear",wear);
        n.putBoolean("boosterSpares",flights(m)%BoosterConfig.sparesEvery()==0);
        n.putBoolean("boosterOverhaul",wear>=BoosterConfig.life());
        m.status="Super Heavy "+serial(m)+" · capturado";
    }
    static void tick(Machine m){
        if(!m.state.contains(PHASE)||Launch.light(m.vehicle))return;
        int t=ticks(m);
        if(t>=PARKED||t<0||phase(m)==Phase.IDLE)return;
        m.state.putInt(AGE,++t);
        switch(t){
            case StarshipFlight.SPLIT -> {
                m.state.putString(PHASE,Phase.BOOSTBACK.name());
                LaunchTickets.separated(m);
                m.status="Retorno de Super Heavy";
            }
            case LANDING -> {m.state.putString(PHASE,Phase.LANDING.name());m.status="Descenso de Super Heavy";}
            case CAPTURE -> capture(m);
            case PARKED -> LaunchTickets.parked(m);
        }
        if(t>=StarshipFlight.SPLIT&&t<CAPTURE&&t%20==0){
            for(var p:nearby(m))m.warn(p,"§6Captura en "+(CAPTURE-t)/20+" s · alejate "+
                m.state.getInt("boosterClearance")+" bloques del eje");
        }
        RecoveryAudio.boosterTick(m,t);
        if(t%5==0)m.sync();else m.setChanged();
    }
    // El mantenimiento empieza cuando la nave superior libera el controlador.
    // Se cobra una sola vez, incluso al recargar entre captura y regreso lunar.
    static boolean dock(Machine m){
        if(!caught(m)||!m.state.hasUUID("aID")){
            STAGE.forEach(m.state::remove);
            return false;
        }
        m.service+=m.state.getInt("boosterReview");
        return true;
    }
    static boolean review(Machine m){
        int remaining=m.state.getInt("boosterReview");
        if(remaining<=0||!caught(m))return m.consume(100);
        if(!m.consume(m.state.getInt("boosterReviewFE")))return false;
        m.state.putInt("boosterReview",remaining-1);
        return true;
    }
}
