package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

/** Una sola nave por misión, desde la torre hasta la superficie y de vuelta.
 * La plataforma nunca inventa un regreso por haber terminado su temporizador. */
final class DirectFlight {
    private DirectFlight(){}
    static String check(Machine m,ServerPlayer p){
        CompoundTag t=Book.data(m);
        if(t.hasUUID("directLaunch")||t.getBoolean("directLanded")||t.hasUUID("flight_luna_craft")
            ||t.getBoolean("travelling"))return "Hay una misión lunar en curso";
        if(m.getLevel().getServer().getLevel(Orbital.MOON)==null)return "La Luna no está disponible";
        if(m.getLevel().getServer().getLevel(Orbital.ORBIT)==null)return "Órbita no disponible";
        if(p==null&&!m.state.hasUUID("boarding"))return ""; // inspección de materiales sin abordar
        String err=DragonAccess.check(m,p);
        if(!err.isEmpty())return err;
        if(!Worlds.team(p).equals(m.team)&&!(m.state.getBoolean("compact")&&t.getBoolean("demo")&&p.getUUID().equals(m.owner)))return "Volvé al equipo de la misión";
        if(!p.isCreative()&&!Airlock.ready(p))return "Equipá el traje EVA con O₂, energía y filtro";
        return "";
    }
    private static double ease(double d){d=Math.max(0,Math.min(1,d));return d*d*(3-2*d);}
    static void lift(Machine m,int tick){
        var p=m.pilot();
        if(p==null||!(p.getVehicle() instanceof Craft c)||!m.state.hasUUID("boarding")
            ||!m.state.getUUID("boarding").equals(c.getUUID()))return;
        int u=tick+600;
        Vec3 base=c.from.add(0,-43,6),bridge=c.from.add(0,0,6);
        Vec3 pos=u<60?DragonAccess.origin(c).lerp(base,ease(u/60d)):
            u<200?base.lerp(bridge,ease((u-60)/140d)):bridge.lerp(c.from,ease((u-200)/40d));
        DragonAccess.move(c,pos,tick,0,0);
        if(u==60||u==240)for(var rider:c.getPassengers())if(rider instanceof ServerPlayer sp){
            sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,sp.getEyePosition().add(0,0,u==60?-8:8));
        }
        if(u==60)m.sound("winch",.75f,1);
        if(u==200||u==240)m.sound("lock",.6f,1);
    }
    static void ignite(Machine m,CompoundTag t){
        var c=(Craft)m.pilot().getVehicle();
        m.state.remove("boarding");c.extra.remove("access");
        c.extra.putUUID("flight",c.getUUID());
        // Fijar el logro de una partida previa antes de sustituir su última ruta.
        if(BoosterRecovery.completed(t))t.putBoolean("crewMoon",true);
        t.putLong("directHome",m.getBlockPos().asLong());
        t.putLong("directAxis",Frames.axis(m).asLong());
        t.putUUID("directLaunch",m.state.getUUID("launch"));
        t.putUUID("flight_luna",c.getUUID());t.putUUID("flight_luna_craft",c.getUUID());
        for(var rider:c.getPassengers())if(rider instanceof ServerPlayer sp){
            if(m.state.getBoolean("compact")&&t.getBoolean("demo"))sp.getPersistentData().putString("moLunarDemo",m.team);
            Craft.remember(sp,c);
        }
        m.state.putBoolean("delivered",true);
        Book.get(m.getLevel().getServer()).setDirty();
    }
    static Craft outbound(ServerLevel earth,CompoundTag t,String team){
        if(!t.hasUUID("flight_luna_craft")||!t.hasUUID("flight_luna"))return null;
        var id=t.getUUID("flight_luna_craft");var entity=earth.getEntity(id);
        if(entity==null){
            var orbit=earth.getServer().getLevel(Orbital.ORBIT);
            entity=orbit==null?null:orbit.getEntity(id);
        }
        return entity instanceof Craft c&&c.isAlive()&&c.type().equals("luna_down")&&c.team.equals(team)
            &&c.extra.hasUUID("flight")&&c.extra.getUUID("flight").equals(t.getUUID("flight_luna"))?c:null;
    }
    static boolean paused(Machine m){
        if(m.flight>=1800)return false;
        boolean attached=BoosterRecovery.phase(m)==BoosterRecovery.Phase.ASCENT;
        if(m.state.getBoolean("away")&&!attached)return false;
        var earth=(ServerLevel)m.getLevel();
        var team=Book.get(earth.getServer()).teams.getCompound(m.team);
        if(!team.hasUUID("directLaunch")||!m.state.hasUUID("launch")
            ||!m.state.getUUID("launch").equals(team.getUUID("directLaunch")))return false;
        var c=outbound(earth,team,m.team);
        if(c==null||!c.isVehicle())return true;
        // La torre tampoco debe adelantarse si la cabina espera una transferencia.
        return attached&&BoosterRecovery.ticks(m)>=c.age;
    }
    static void hold(Machine m){
        if(m.state.getBoolean("away"))return;
        m.flight=1799;m.state.putBoolean("away",true);m.status="Starship en misión lunar";m.sync();
    }
    static Machine pad(ServerLevel earth,CompoundTag t,String team){
        if(!t.hasUUID("directLaunch")||!t.contains("directHome"))return null;
        var home=BlockPos.of(t.getLong("directHome"));
        if(!earth.getWorldBorder().isWithinBounds(home))return null;
        earth.getChunkAt(home);
        if(!(earth.getBlockEntity(home) instanceof Machine m)||!m.team.equals(team)||!m.mission.equals("luna")
            ||!m.state.hasUUID("launch")||!m.state.getUUID("launch").equals(t.getUUID("directLaunch")))return null;
        return m;
    }
    static String leave(Machine station,ServerPlayer p,CompoundTag t){
        var site=BlockPos.of(t.getLong("directSite"));
        if(!t.getBoolean("directLanded")||!station.getBlockPos().equals(site.south(7))||t.hasUUID("flight_luna_craft")
            ||p.level().dimension()!=Orbital.MOON||!station.team.equals(Worlds.team(p)))return "No hay Starship en este sitio";
        if(!p.isCreative()&&!Airlock.ready(p))return "Revisá el traje EVA y la reserva de oxígeno";
        var m=pad(p.server.overworld(),t,station.team);
        if(m==null)return "No se encuentra la plataforma de origen";
        if(!LunarSite.clear(p.serverLevel(),site))return "Despejá el casco y la rampa";
        if(!m.state.getBoolean("compact")&&!Frames.check(m,"torre",null).isEmpty())return "Repará la torre antes del regreso";
        Craft.depart(p,station.team,"luna_up",site,t);
        if(!(p.getVehicle() instanceof Craft))return "No se pudo embarcar";
        t.putBoolean("directLanded",false);t.putBoolean("landed",false);
        station.state.putBoolean("directLanded",false);station.sync();
        return "";
    }
    static boolean returning(ServerLevel earth,CompoundTag t,String team,int age){
        Machine m=pad(earth,t,team);
        if(m==null)return false;
        // Solo el reloj de la cabina anima la captura. El bloque espera entre fotogramas.
        m.flight=1800+age;
        if(age<1200){
            RecoveryAudio.returnTick(m,m.flight);
            if(age%5==0){m.status=age<400?"Descenso de Starship":age<520?"Captura":"Desembarque";m.sync();}
            return true;
        }
        m.state.remove("away");
        Launch.tick(m);
        if(m.flight!=0){m.state.putBoolean("away",true);return false;}
        t.remove("directLaunch");t.remove("directLanded");return true;
    }
    static boolean landed(ServerLevel moon,CompoundTag t,String team,BlockPos site){
        if(!LunarSite.clear(moon,site))return false;
        var pos=site.south(7);
        Habitat.place(moon,pos,"terminal_nave",team);
        if(!(moon.getBlockEntity(pos) instanceof Machine station))return false;
        t.putBoolean("directLanded",true);t.putBoolean("landed",true);t.putBoolean("crewMoon",true);
        t.putString("aboard",t.getString("cargo"));
        station.state.putLong("directSite",site.asLong());station.state.putBoolean("directLanded",true);
        station.state.putBoolean("camp",t.getBoolean("camp"));station.sync();
        return true;
    }
}
