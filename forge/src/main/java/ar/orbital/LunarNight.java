package ar.orbital;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Recursos por equipo. El reloj común avanza incluso si la Tierra salta una noche. */
final class LunarNight {
    private LunarNight(){}
    private static final int REFUGE_SECONDS=300,REFUGE_DRAW=40*20;
    private static final int FILTER_CAPACITY=1800;

    record Forecast(int nightSeconds,int dayLeft,int dawn,int crew,int draw,int solar,int gridDawn,
                    int energyLeft,int oxygenLeft,int filtersLeft,int waterLeft,int first,int seconds,
                    int pause,int saved,int mode,int pauseEnergy,int pauseOxygen,int refuge,
                    int shortage,int pauseShortage){}

    static Forecast forecast(CompoundTag t,long time){
        return forecast(t,time,BoosterConfig.nightTicks(),LunarGrid.online(t));
    }
    static Forecast forecast(CompoundTag t,long time,int night,List<BlockPos> posts){
        return new NightBalance(t,time,night,posts).report();
    }
    static int capacity(CompoundTag t){
        return (int)Math.min(Integer.MAX_VALUE,12_000_000L*t.getInt("banks")+(t.getBoolean("freeM")?0:1_200_000));
    }
    static int local(CompoundTag t,boolean day){
        return day?400*t.getInt("banks")+(t.getBoolean("freeM")?0:120):0;
    }
    static int essential(CompoundTag t,boolean day){
        return t.getBoolean("permanent")||t.getInt("test")>0?120:day?40:80;
    }
    static int crew(CompoundTag t){
        return Math.max(1,Math.max(t.getInt("nightCrew"),t.getInt("nightPresent")));
    }
    static boolean spare(CompoundTag t,int amount){
        return amount>=0&&t.getInt("nightMode")<=1&&(long)t.getInt("baseFE")-amount>=1200*essential(t,false);
    }

    static int refugeSeconds(CompoundTag t,int crew){
        return Math.min(t.getInt("refugeFE")/REFUGE_DRAW,Math.min(t.getInt("refugeO2"),t.getInt("refugeFilter"))/crew);
    }
    private static boolean paid(CompoundTag t,long time){
        return t.contains("refugePaid")&&t.getLong("refugePaid")==time/20;
    }
    static boolean backup(CompoundTag t,long time){
        return t.getInt("refugeO2")>0&&t.getInt("refugeFilter")>0&&(t.getInt("refugeFE")>=REFUGE_DRAW||paid(t,time));
    }
    static boolean habitable(CompoundTag t,long time,boolean core){
        boolean power=t.getInt("baseFE")>0||t.contains("nightPoweredUntil")&&t.getLong("nightPoweredUntil")>=time;
        return power&&t.getInt("baseO2")>0&&t.getInt("filters")>0||core&&backup(t,time);
    }
    // Se paga la calefacción una vez por segundo, pero cada tripulante respira por separado.
    static boolean breathe(CompoundTag t,long time){
        if(!backup(t,time))return false;
        if(!paid(t,time)){
            Book.inc(t,"refugeFE",-REFUGE_DRAW);
            t.putLong("refugePaid",time/20);
        }
        Book.inc(t,"refugeO2",-1);Book.inc(t,"refugeFilter",-1);
        return true;
    }
    static String command(CompoundTag t,long time,String key){return command(t,time,key,false);}
    static String command(CompoundTag t,long time,String key,boolean en){
        if(!t.getBoolean("camp"))return en?"Deploy M-01 first":"Desplegá M-01 primero";
        switch(key){
            case "noche_pausa" -> {
                if(!t.getBoolean("huerta"))return en?"Build a greenhouse first":"Primero instalá la huerta";
                if(t.getLong("nightPause")>time){
                    t.remove("nightPause");t.remove("nightPauseStart");
                    return en?"Lamp timer cleared":"Pausa cancelada";
                }
                long next=time-time%20+20;
                long start=next+20L*Moon.dayLeft(next,Book.site(t),BoosterConfig.nightTicks());
                t.putLong("nightPauseStart",start);t.putLong("nightPause",start+18_000);
                return start>next?(en?"Lamps off for 15 min at sunset":"Pausa de 15 min al anochecer"):
                    (en?"Lamps off for 15 min":"Luces en pausa por 15 min");
            }
            case "noche_tripula" -> {
                int current=crew(t),minimum=Math.max(1,t.getInt("nightPresent"));
                int n=current>=8?minimum:current+1;
                t.putInt("nightCrew",n);
                return (en?"Expected crew · ":"Tripulación prevista · ")+n;
            }
            case "noche_ahorro" -> {
                boolean auto=!t.getBoolean("nightAuto");t.putBoolean("nightAuto",auto);
                return auto?(en?"Sleep when Moon is empty":"Hibernar al dejar la Luna"):
                    (en?"Sleep when team logs out":"Hibernar al desconectarse el equipo");
            }
            case "noche_refugio" -> {
                int fe=REFUGE_SECONDS*REFUGE_DRAW-t.getInt("refugeFE");
                int o2=REFUGE_SECONDS-t.getInt("refugeO2"),filter=REFUGE_SECONDS-t.getInt("refugeFilter");
                if(fe<=0&&o2<=0&&filter<=0)return en?"Shelter full":"Reserva completa";
                if(t.getInt("baseFE")<fe+2400||t.getInt("baseO2")<=o2||t.getInt("filters")<=filter)
                    return en?"Check power, O₂ and filters":"Revisá FE, O₂ y filtros";
                Book.inc(t,"baseFE",-fe);Book.inc(t,"baseO2",-o2);Book.inc(t,"filters",-filter);
                t.putInt("refugeFE",REFUGE_SECONDS*REFUGE_DRAW);
                t.putInt("refugeO2",REFUGE_SECONDS);t.putInt("refugeFilter",REFUGE_SECONDS);
                return en?"Core shelter stocked":"Reserva del núcleo cargada";
            }
            default -> {return en?"Unknown action":"Acción desconocida";}
        }
    }

    /** Un paso por segundo de servidor. El aire lo descuenta Worlds.air por cada ocupante real. */
    static void step(CompoundTag t,long time,int night,int feed,int crew,boolean online){
        t.putInt("nightPresent",crew);
        var site=Book.site(t);
        boolean day=Moon.sun(time,site.getX(),site.getZ(),site.getY(),night);
        if(crew==0&&(!online||t.getBoolean("nightAuto"))){
            t.putInt("nightMode",4);t.putBoolean("huertaLit",false);t.putInt("sustained",0);
            return;
        }
        boolean pause=t.getLong("nightPause")>time&&t.getLong("nightPauseStart")<=time;
        if(t.getLong("nightPause")<=time){t.remove("nightPause");t.remove("nightPauseStart");}
        int fe=t.getInt("baseFE"),solar=local(t,day)+feed;
        int support=essential(t,day),lamps=t.getBoolean("huerta")?(day?40:80):0;
        // Los umbrales tienen en cuenta el suministro directo para que un puesto al Sol
        // pueda sostener las luces aun con una batería que acaba de llegar al mínimo.
        int mode=pause&&lamps>0?1:0;
        if(lamps>0&&solar<support+lamps&&fe<=support*20*60)mode=1;
        int occupied=t.contains("nightOccupied")?t.getInt("nightOccupied"):crew;
        if(solar<support&&fe<=support*20*30&&occupied<t.getInt("modules"))mode=2;
        if((solar<support&&fe<=support*20*10)||t.getInt("baseO2")<=0||t.getInt("filters")<=0)mode=3;
        if(mode==2)support=Math.min(80,support);
        if(mode==3)support=40;
        // Si se agotó el O₂ pero hay agua, CO₂ y energía abundantes, la fotosíntesis
        // pasa a ser trabajo esencial. Apagarla aquí dejaría el refugio sin recuperación.
        boolean recover=mode==3&&t.getInt("baseO2")<=0&&t.getInt("co2")>0&&t.getInt("trays")>=4
            &&t.getInt("water")>0&&t.getInt("filters")>0&&(fe>144000||solar>=support+lamps);
        boolean lit=lamps>0&&!pause&&(mode==0||recover);
        long remainder=(long)fe+20L*(solar-support-(lit?lamps:0));
        t.putInt("nightMode",mode);
        t.putInt("baseFE",(int)Math.max(0,Math.min(capacity(t),remainder)));
        if(remainder>=0)t.putLong("nightPoweredUntil",time+20);
        else t.remove("nightPoweredUntil");
        t.putBoolean("huertaLit",lit);
        if(lit&&t.getInt("water")>0&&t.getInt("trays")>=4){
            if(t.getInt("growth")<180)Book.inc(t,"growth",1);
            else{
                int n=Math.min(2,Math.min(t.getInt("trays")/4,t.getInt("co2")));
                if(n>0){
                    Book.inc(t,"co2",-n);Book.inc(t,"baseO2",n);
                    // Un minuto de reciclado efectivo, incluso al pausar o guardar.
                    Book.inc(t,"nightWet",1);
                    if(t.getInt("nightWet")>=60){Book.inc(t,"water",-1);t.putInt("nightWet",0);}
                }
                if(n==2&&!day)Book.inc(t,"sustained",1);else t.putInt("sustained",0);
            }
        }else t.putInt("sustained",0);
        if(t.getInt("test")>0){
            if(mode>=2||remainder<0)t.remove("test");
            else{
                Book.inc(t,"test",-1);
                if(t.getInt("test")==0)t.putBoolean("certified",true);
            }
        }
    }

    static String log(CompoundTag t,boolean en){
        return t.getString(en?"nightLogEn":"nightLog");
    }
    private static void note(CompoundTag t,long time,String es,String en){
        t.putString("nightLog",es);
        t.putString("nightLogEn",en);
        var history=t.getList("nightHistory",Tag.TAG_COMPOUND);
        if(history.size()>=8)history.remove(0);
        var entry=new CompoundTag();
        entry.putLong("time",time);entry.putString("es",es);entry.putString("en",en);
        history.add(entry);t.put("nightHistory",history);
    }
    private static String incident(int mode,boolean en){
        return switch(mode){
            case 1 -> en?"Grow lights off":"Luces de huerta en pausa";
            case 2 -> en?"Empty rooms isolated":"Módulos vacíos aislados";
            case 3 -> en?"Emergency · head to the core":"Emergencia · volvé al núcleo";
            case 4 -> en?"Hibernating":"Base en hibernación";
            default -> en?"Power restored":"Suministro restablecido";
        };
    }
    private static String forecastText(Forecast f,boolean en){
        if(f.first==0)return en?"Reserves sufficient":"Reservas suficientes";
        String resource=switch(f.first){
            case 1 -> "FE";
            case 2 -> "O₂";
            case 3 -> en?"Filters":"Filtros";
            default -> en?"Water":"Agua";
        };
        String missing=f.first==3?" · +"+(Math.max(0,-f.filtersLeft)+FILTER_CAPACITY-1)/FILTER_CAPACITY:"";
        return resource+(en?" · depletion in ":" · autonomía de ")+f.seconds/60+" m "+f.seconds%60+" s"+missing;
    }
    private static void announce(CompoundTag t,List<ServerPlayer> players,boolean alarm){
        for(var p:players){
            if(p.serverLevel().dimension()!=Orbital.MOON&&!t.getBoolean("signal"))continue;
            p.displayClientMessage(Component.literal((alarm?"§e":"§b")+"M-01 · "+log(t,p.getLanguage().startsWith("en"))),true);
            if(alarm)p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.45f,.8f);
        }
    }
    static void tick(CompoundTag t,long time,String team,MinecraftServer server){
        var players=server.getPlayerList().getPlayers().stream()
            .filter(p->!p.isSpectator()&&team.equals(Worlds.team(p))).toList();
        int crew=(int)players.stream().filter(p->p.isAlive()&&p.serverLevel().dimension()==Orbital.MOON).count();
        // Las habitaciones se aíslan eléctricamente. Dos personas en una misma
        // sala no impiden cortar la calefacción de otra que haya quedado vacía.
        var core=Book.site(t).north(12);
        int occupied=(int)players.stream().filter(p->p.isAlive()&&p.serverLevel().dimension()==Orbital.MOON)
            .map(ServerPlayer::blockPosition)
            .mapToInt(p->{
                int room=Math.floorDiv(core.getZ()-p.getZ()+3,7);
                return room>0&&room<t.getInt("modules")&&Habitat.inside(p,core.north(7*room))?room:0;
            }).filter(room->room>0).distinct().count();
        t.putInt("nightOccupied",occupied+1); // el núcleo queda disponible para refugiarse
        int before=t.getInt("nightMode"),test=t.getInt("test"),posts=t.getInt("gridOnline");
        int night=BoosterConfig.nightTicks();
        var moon=server.getLevel(Orbital.MOON);
        boolean sleep=crew==0&&(players.isEmpty()||t.getBoolean("nightAuto"));
        int feed=moon==null||sleep?0:LunarGrid.tick(moon,t,team,time);
        boolean day=Moon.dayLeft(time,Book.site(t),night)>0;
        boolean sunset=t.getBoolean("nightDay")&&!day;
        t.putBoolean("nightDay",day);
        step(t,time,night,feed,crew,!players.isEmpty());
        int mode=t.getInt("nightMode");
        if(mode==4){
            if(before!=4){
                t.putLong("nightSleep",time);
                note(t,time,incident(mode,false),incident(mode,true));
            }
            return;
        }
        if(t.getInt("sustained")==2400)for(var p:players)Worlds.award(p,"aire");
        if(crew>0&&!t.getBoolean("nightIntro")){
            t.putBoolean("nightIntro",true);
            note(t,time,"Terminal · Proyectos → Noche lunar","Terminal · Projects → Lunar night");
            announce(t,players,false);
        }
        boolean changed=before!=mode;
        boolean finished=test>0&&t.getInt("test")==0;
        boolean failed=finished&&!t.contains("test");
        if(finished||test==120||sunset||posts!=t.getInt("gridOnline")){
            // El ensayo simula la colonia permanente incluso si todavía no se
            // independizó. Al terminar, no sustituir los 120 FE/t por los de M-01.
            var f=finished?new NightBalance(t,time,night,LunarGrid.online(t),true).report():forecast(t,time);
            String es=failed?"Ensayo detenido":finished?"Ensayo completo":test==120?"Ensayo":sunset?"Ocaso":"Red";
            String en=failed?"Test halted":finished?"Test complete":test==120?"Test":sunset?"Sunset":"Grid";
            note(t,time,es+" · "+forecastText(f,false),en+" · "+forecastText(f,true));
            if(finished||sunset||test==120||time>=t.getLong("nightNotice")){
                announce(t,players,failed||f.first!=0);
                t.putLong("nightNotice",time+1200);
            }
        }else if(changed){
            if(before==4&&mode==0){
                long min=Math.max(0,(time-t.getLong("nightSleep"))/1200);
                note(t,time,"Hibernó "+min+" min · reserva intacta","Slept "+min+" min · reserves kept");
            }else note(t,time,incident(mode,false),incident(mode,true));
            if(mode==3&&time>=t.getLong("nightAlarm")||time>=t.getLong("nightNotice")){
                announce(t,players,mode>=2);
                if(mode==3)t.putLong("nightAlarm",time+600);
                t.putLong("nightNotice",time+1200);
            }
        }else if(crew>0&&time%600==0){
            // Advertencia anticipada con histéresis. El viaje o la huerta pueden
            // haber modificado el primer recurso crítico desde el último ensayo.
            var f=forecast(t,time);
            if(f.first==0||f.seconds>360)t.remove("nightWarning");
            else if(f.seconds<=300&&t.getInt("nightWarning")!=f.first&&time>=t.getLong("nightNotice")){
                note(t,time,forecastText(f,false),forecastText(f,true));
                announce(t,players,true);
                t.putInt("nightWarning",f.first);
                t.putLong("nightNotice",time+1200);
            }
        }
    }
}
