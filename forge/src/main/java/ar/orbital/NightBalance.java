package ar.orbital;

import java.util.List;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Balance nominal hasta el primer amanecer. Se integra por cambios de luz, no por ticks. */
final class NightBalance {
    private final CompoundTag t;
    private final int crew,day,end,capacity,night;
    private final boolean rehearsal;
    private final long now;
    private final TreeMap<Integer,Integer> changes=new TreeMap<>();
    private int firstPost=-1;
    private int grid;

    NightBalance(CompoundTag t,long now,int night,List<BlockPos> posts){
        this(t,now,night,posts,false);
    }
    NightBalance(CompoundTag t,long now,int night,List<BlockPos> posts,boolean rehearsal){
        this.t=t;
        this.rehearsal=rehearsal;
        this.now=now;
        this.night=night;
        this.crew=LunarNight.crew(t);
        var site=Book.site(t);
        day=Moon.dayLeft(now,site,night);
        int dawn=Moon.dawn(now,site,night);
        end=dawn<0?night/20:dawn;
        capacity=LunarNight.capacity(t);
        for(var p:posts){
            int next=Moon.dawn(now,p,night);
            if(next<0)continue;
            int left=Moon.dayLeft(now,p,night);
            int first=left>0?0:next;
            if(firstPost<0||first<firstPost)firstPost=first;
            if(left>0){
                grid+=LunarGrid.OUTPUT;
                event(left,-LunarGrid.OUTPUT);
            }
            event(next,LunarGrid.OUTPUT);
            event(next+night/20,-LunarGrid.OUTPUT);
        }
        event(day,0);
        changes.put(end,0);
    }

    private void event(int seconds,int delta){
        if(seconds>0&&seconds<end)changes.merge(seconds,delta,Integer::sum);
    }
    private int offset(String key){
        return (int)Math.max(0,Math.min(night/20+900,(t.getLong(key)-now+19)/20));
    }
    LunarNight.Forecast report(){
        boolean farm=t.getBoolean("huerta");
        int start=offset("nightPauseStart"),stop=offset("nightPause");
        int pause=farm?Math.max(0,stop-start):0;
        int from=pause>0?Math.min(start,end):day;
        int until=pause>0?Math.min(end,stop):farm?Math.min(end,day+900):day;
        event(from,0);event(until,0);
        var normal=new Budget();
        var paused=new Budget();
        int time=0,feed=grid;
        for(var point:changes.entrySet()){
            int dt=point.getKey()-time;
            boolean daylit=time<day;
            int net=feed+LunarNight.local(t,daylit)-(rehearsal?120:LunarNight.essential(t,daylit));
            normal.advance(time,dt,net,daylit,farm);
            paused.advance(time,dt,net,daylit,farm&&(time<from||time>=until));
            time+=dt;
            feed+=point.getValue();
        }
        var active=pause>0?paused:normal;
        var alternate=pause>0?normal:paused;
        int savings=20*(until-from)*80-20*Math.max(0,Math.min(day,until)-from)*40;
        int draw=(rehearsal?120:LunarNight.essential(t,day>0))+(farm&&(pause==0||start>0)?day>0?40:80:0);
        return new LunarNight.Forecast(night/20,day,Moon.dawn(now,Book.site(t),night),crew,draw,
            grid+LunarNight.local(t,day>0),firstPost,active.minimum,active.air,active.filters,
            active.waterLeft(),active.first,active.first==0?-1:active.seconds,pause,savings,
            t.getInt("nightMode"),alternate.minimum,alternate.air,LunarNight.refugeSeconds(t,crew),
            active.shortage,alternate.shortage);
    }

    /**
     * No contamos futuras entregas de agua, filtros o FE. Las reservas se proyectan antes
     * de los recortes de emergencia para no esconder el déficit que hay que resolver.
     */
    private final class Budget {
        int fe=t.getInt("baseFE"),minimum=Integer.MAX_VALUE;
        int air=t.getInt("baseO2"),carbon=t.getInt("co2"),filters=t.getInt("filters");
        int water=t.getInt("water"),used=t.getInt("nightWet"),growth=t.getInt("growth");
        int first,seconds=Integer.MAX_VALUE,shortage;
        void fail(int code,int at){
            if(at<seconds){seconds=at;first=code;}
        }
        void advance(int at,int dt,int net,boolean light,boolean lamps){
            int delta=(net-(lamps?(light?40:80):0))*20;
            if(!light)minimum=Math.min(minimum,fe);
            if(delta<0&&fe>=0&&fe/(-delta)<dt)fail(1,at+fe/(-delta));
            fe=(int)Math.min(capacity,(long)fe+(long)dt*delta);
            if(!light)minimum=Math.min(minimum,fe);
            if(filters>=0&&filters/crew<dt)fail(3,at+filters/crew);
            filters-=crew*dt;
            int rate=lamps?Math.min(2,t.getInt("trays")/4):0;
            int warm=rate==0?dt:Math.min(dt,Math.max(0,180-growth));
            breathe(at,warm,0);
            if(rate==0)return;
            growth+=warm;
            int run=dt-warm;
            int wet=(int)Math.min(run,Math.max(0,water*60L-used));
            if(wet<run)fail(4,at+warm+wet);
            breathe(at+warm,wet,rate);
            breathe(at+warm+wet,run-wet,0);
            used+=run;
        }
        int waterLeft(){return water-(used+59)/60;}
        void breathe(int at,int dt,int rate){
            if(dt<=0)return;
            // Se respira antes del reciclado. Un saldo positivo al amanecer no
            // cubre una interrupción mientras se calientan las bandejas.
            int low=air-Math.max(0,crew-rate)*(dt-1);
            shortage=Math.max(shortage,crew-low);
            if(air<crew)fail(2,at);
            else if(crew>rate){
                int available=(air-crew)/(crew-rate)+1;
                if(available<dt)fail(2,at+available);
            }
            int breaths=dt*crew,recycled=Math.min(carbon+breaths,dt*rate);
            air+=recycled-breaths;
            carbon+=breaths-recycled;
        }
    }
}
