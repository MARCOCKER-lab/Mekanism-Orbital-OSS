package ar.orbital;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import static ar.orbital.OrbitalOpticsField.*;

/** Dos procesos físicos con contabilidad independiente. Los consumibles se retiran
 * una sola vez al dar la orden. Una salida llena conserva la pieza en el equipo. */
final class OrbitalOptics {
    static final int MELT=40000,CHILL=80000,RECORD=20000,STEP=2000,RESERVE=120000;
    static final int DURATION=30, VALIDITY=40*60*20;
    static final String GLASS="glass", LENS="lens";
    static final String[] AXES={"A","B","C"};
    private OrbitalOptics(){}

    static void show(ProjectBoard b){
        var n=data(b.t);
        if(b.m.getLevel().dimension()==Orbital.MOON){
            switch(b.m.kind()){
                case "terminal_lunar" -> OrbitalOpticsBoard.glass(b,n);
                case "puesto_radio" -> OrbitalOpticsBoard.radio(b,n);
            }
        }else if(b.m.getLevel().dimension()==Orbital.ORBIT&&b.m.kind().equals("terminal_iss"))
            OrbitalOpticsBoard.lens(b,n);
        if(b.used){
            b.t.put("optics",n);
            b.m.sync();
        }
    }
    static boolean enhanced(CompoundTag t){return t.getBoolean("l01")&&data(t).getBoolean("aligned");}
    static int radioQuality(CompoundTag t,long gameTime){
        var n=data(t);
        return n.getLong("until")>gameTime?Math.min(3,Math.max(0,n.getInt("resolution"))):0;
    }
    static boolean hot(CompoundTag n,long time){
        BlockPos r=at(n,RAD);
        return r!=null&&Moon.sun(time,r.getX(),r.getZ(),r.getY());
    }
    static boolean beginGlass(Machine m,CompoundTag t,CompoundTag n,boolean active){
        int amount=MELT+(active?CHILL:0);
        if(!t.getBoolean("camp")||!t.getBoolean("taller_lunar")||!ready(n,RAD)
                ||n.contains(GLASS)||!LunarNight.spare(t,amount)||!m.store.pay(Map.of("impact_glass",4)))return false;
        Book.inc(t,"baseFE",-amount);
        n.putBoolean("active",active);start(m,n,GLASS);
        return true;
    }
    static void cool(CompoundTag t,CompoundTag n,long time){
        int left=n.getInt(GLASS);
        if(left<=0||!ready(n,RAD)||!t.getBoolean("taller_lunar")||t.getInt("nightMode")>=2)return;
        if(left<=20&&!n.getBoolean("active")&&hot(n,time))return;
        Book.inc(n,GLASS,-1);
    }
    static boolean lab(ServerLevel orbit,CompoundTag t){
        if(orbit==null)return false;
        if(t.getBoolean("iss_lab")){
            if(!OrbitalStation.modern(t))return true;
            for(int i=0;i<t.getInt("rooms");i++)
                if(OrbitalStation.type(t,i).equals("iss_lab")&&Breach.pressurized(t,i))return true;
        }
        return OrbitalAnnex.lab(orbit,t);
    }
    static boolean centered(CompoundTag n){
        for(String axis:AXES)if(n.getInt(axis)!=0)return false;
        return true;
    }
    static boolean beginLens(Machine m,CompoundTag t,CompoundTag n){
        if(n.contains(LENS)||t.getInt("issFE")<RESERVE+STEP||!m.store.pay(Map.of("preforma_lunar",1)))return false;
        if(!n.getBoolean("calibrated")){
            n.putInt("A",2);n.putInt("B",-1);n.putInt("C",1);
        }
        start(m,n,LENS);
        return true;
    }
    static void polish(CompoundTag t,CompoundTag n){
        if(n.getInt(LENS)<=0||n.getBoolean("pause")||!centered(n)||t.getInt("issFE")<STEP+RESERVE)return;
        Book.inc(t,"issFE",-STEP);Book.inc(n,LENS,-1);
        if(n.getInt(LENS)==0)n.putBoolean("calibrated",true);
    }
    static boolean align(Machine m,CompoundTag t,CompoundTag n){
        if(!t.getBoolean("l01")||!t.getBoolean("signal")||n.getBoolean("aligned")
                ||!m.store.pay(Map.of("lente_orbital",1)))return false;
        n.putBoolean("aligned",true);
        return true;
    }
    private static void start(Machine m,CompoundTag n,String job){
        n.putInt(job,DURATION);n.putLong(job+"Pos",m.getBlockPos().asLong());
    }
    static boolean collect(Machine m,CompoundTag n,String job){
        if(!n.contains(job)||n.getInt(job)!=0)return false;
        var stack=new ItemStack(Orbital.item(job.equals(GLASS)?"preforma_lunar":"lente_orbital"));
        if(stack.isEmpty()||!m.store.insert(stack,true))return false;
        m.store.insert(stack,false);
        n.remove(job);n.remove(job+"Pos");Book.inc(n,job+"Done",1);
        m.sound("cycle",.32f,1.15f);
        return true;
    }
    private static void sendOutput(ServerLevel l,String team,CompoundTag n,String job){
        BlockPos p=at(n,job+"Pos");
        if(n.getInt(job)==0&&p!=null&&loaded(l,p)&&l.getBlockEntity(p) instanceof Machine m
                &&team.equals(m.team)&&m.kind().equals(job.equals(GLASS)?"terminal_lunar":"terminal_iss"))
            collect(m,n,job);
    }
    static int quality(CompoundTag n,long time){
        if(!ready(n,A)||!ready(n,B))return 0;
        BlockPos a=at(n,A),b=at(n,B);
        if(!Moon.far(a.getX())||!Moon.far(b.getX()))return 0;
        int meters=distance(a,b);
        if(meters<16)return 0;
        boolean night=!Moon.sun(time,a.getX(),a.getZ(),a.getY())&&!Moon.sun(time,b.getX(),b.getZ(),b.getY());
        return Math.min(3,(meters>=192?3:meters>=64?2:1)+(night?1:0));
    }
    static boolean noisy(ServerLevel moon,CompoundTag t,CompoundTag n){
        return n.getInt(GLASS)>20||busy(moon,Book.site(t).north(12))||busy(moon,at(n,A))||busy(moon,at(n,B));
    }
    static boolean beginRadio(ServerLevel moon,CompoundTag t,CompoundTag n,long time){
        int q=quality(n,time);
        if(q==0||!t.getBoolean("radio_lunar")||n.contains("pending")||n.contains("seconds")
                ||!LunarNight.spare(t,RECORD)||noisy(moon,t,n))return false;
        Book.inc(t,"baseFE",-RECORD);n.putInt("seconds",DURATION);n.putInt("quality",q);
        return true;
    }
    static void listen(CompoundTag n,int q,boolean noise){
        n.putBoolean("noise",noise);
        if(q==0||noise||n.getInt("seconds")<=0)return;
        // Una sola muestra de día no permite cobrar la calidad de una noche completa.
        n.putInt("quality",Math.min(n.getInt("quality"),q));
        Book.inc(n,"seconds",-1);
        if(n.getInt("seconds")<=0){
            n.putInt("pending",n.getInt("quality"));
            n.remove("seconds");n.remove("quality");n.remove("noise");
        }
    }
    static void transmit(CompoundTag t,CompoundTag n,long time){
        if(!n.contains("pending")||!t.getBoolean("l01")||!t.getBoolean("signal"))return;
        // El registro científico no consume ni revela el evento secreto «spectrum».
        n.putInt("resolution",n.getInt("pending"));
        n.putLong("until",time+VALIDITY);
        n.remove("pending");Book.inc(n,"records",1);
    }
    static void tick(MinecraftServer server,String team,CompoundTag t,long time){
        if(!t.contains("optics"))return;
        var n=data(t);
        var moon=server.getLevel(Orbital.MOON);
        if(moon!=null&&t.getBoolean("camp")){
            refresh(moon,n);
            if(n.contains(GLASS)){
                int old=n.getInt(GLASS);
                cool(t,n,time);
                BlockPos p=at(n,RAD);
                if(old>n.getInt(GLASS)&&loaded(moon,p))glow(moon,p.getX()+.5,p.getY()+1.07,p.getZ()+.5,old>20);
                sendOutput(moon,team,n,GLASS);
            }
            if(n.contains("seconds")&&t.getInt("nightMode")<2){
                int q=quality(n,time);
                listen(n,q,q>0&&noisy(moon,t,n));
            }
            transmit(t,n,time);
        }
        var orbit=server.getLevel(Orbital.ORBIT);
        if(n.contains(LENS)&&lab(orbit,t)){
            if(n.getInt(LENS)>0){
                polish(t,n);
                if(!n.getBoolean("pause")&&t.getInt("issFE")>=RESERVE)emitters(orbit,t,n);
            }
            sendOutput(orbit,team,n,LENS);
        }
    }
    private static void glow(ServerLevel l,double x,double y,double z,boolean warm){
        var color=warm?new Vector3f(1f,.52f,.12f):new Vector3f(.4f,1f,.82f);
        l.sendParticles(new DustParticleOptions(color,.85f),x,y,z,3,.025,.025,.025,0);
    }
    private static void emitters(ServerLevel orbit,CompoundTag t,CompoundTag n){
        for(int i=0;i<t.getInt("rooms");i++){
            if(!OrbitalStation.type(t,i).equals("iss_lab")||!Breach.pressurized(t,i))continue;
            var p=OrbitalStation.station(t,i);
            if(!loaded(orbit,p))return;
            double x=p.getX()+.5,y=p.getY()+1.45,z=p.getZ()+.5;
            for(int j=0;j<3;j++){
                double a=j*2*Math.PI/3;
                int d=n.getInt(AXES[j]);
                glow(orbit,x+.42*Math.cos(a),y+.06*d,z+.42*Math.sin(a),d!=0);
            }
            glow(orbit,x,y,z,!centered(n));
            return;
        }
    }
}
