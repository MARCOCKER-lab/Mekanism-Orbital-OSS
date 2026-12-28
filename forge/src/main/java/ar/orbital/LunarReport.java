package ar.orbital;

import java.util.StringJoiner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Resumen privado y órdenes de la colonia. Nunca sincroniza el NBT completo del equipo. */
final class LunarReport {
    private LunarReport(){}

    record Stores(int power,int oxygen,int filters,int water,boolean greenhouse,boolean lit,boolean hibernate){}
    record Grid(int total,int online,int feed,int next,String position,String fault){}
    record Shelter(int power,int oxygen,int filters){
        int needFE(){return Math.max(0,240000-power);}
        int needO2(){return Math.max(0,300-oxygen);}
        int needFilter(){return Math.max(0,300-filters);}
        boolean full(){return needFE()+needO2()+needFilter()==0;}
        boolean affordable(Stores stock){
            return stock.power()>=needFE()+2400&&stock.oxygen()>needO2()&&stock.filters()>needFilter();
        }
    }
    static Snapshot snapshot(CompoundTag t,LunarNight.Forecast f){
        return new Snapshot(f,new Stores(t.getInt("baseFE"),t.getInt("baseO2"),t.getInt("filters"),
            t.getInt("water"),t.getBoolean("huerta"),t.getBoolean("huertaLit"),t.getBoolean("nightAuto")),
            new Shelter(t.getInt("refugeFE"),t.getInt("refugeO2"),t.getInt("refugeFilter")),
            new Grid(t.getInt("gridTotal"),t.getInt("gridOnline"),t.getInt("gridFeed"),
                t.contains("gridNext")?t.getInt("gridNext"):-1,t.getString("gridNextPos"),t.getString("gridFault")));
    }
    record Snapshot(LunarNight.Forecast f,Stores stock,Shelter shelter,Grid grid){
        // Las órdenes de dos operadores que vean el mismo estado no deben anularse entre sí.
        String pauseKey(){return f.pause()>0?"night_resume":"night_pause";}
        String crewKey(){return "night_crew_"+f.crew();}
        String sleepKey(){return stock.hibernate()?"night_offline":"night_empty";}
        String encode(){return encode(false);}
        String encode(boolean english){
            var out=new StringJoiner("|");
            int[] fields={f.nightSeconds(),f.dayLeft(),f.dawn(),f.crew(),f.draw(),f.solar(),f.gridDawn(),
                f.energyLeft(),f.oxygenLeft(),f.filtersLeft(),f.waterLeft(),f.first(),f.seconds(),f.pause(),
                f.saved(),f.mode(),f.pauseEnergy(),f.pauseOxygen(),f.refuge(),
                stock.power(),stock.oxygen(),stock.filters(),stock.water(),stock.greenhouse()?1:0,
                stock.lit()?1:0,stock.hibernate()?1:0,shelter.power(),shelter.oxygen(),shelter.filters(),
                grid.total(),grid.online(),grid.feed(),grid.next(),f.shortage(),f.pauseShortage()};
            for(int value:fields)out.add(Integer.toString(value));
            out.add(clean(grid.position(),48));
            out.add(clean(LunarGrid.faultText(grid.fault(),english),Math.max(0,511-out.length())));
            return out.toString();
        }
        private static String clean(String s,int max){
            return s.substring(0,Math.min(max,s.length())).replace('|',' ').replace('\n',' ').replace('\r',' ');
        }
        static Snapshot decode(String data){
            String[] fields=data.split("\\|",-1);
            if(fields.length!=37)return null;
            try{
                int[] n=new int[35];
                for(int i=0;i<n.length;i++)n[i]=Integer.parseInt(fields[i]);
                return new Snapshot(new LunarNight.Forecast(n[0],n[1],n[2],n[3],n[4],n[5],n[6],n[7],
                    n[8],n[9],n[10],n[11],n[12],n[13],n[14],n[15],n[16],n[17],n[18],n[33],n[34]),
                    new Stores(n[19],n[20],n[21],n[22],n[23]!=0,n[24]!=0,n[25]!=0),
                    new Shelter(n[26],n[27],n[28]),new Grid(n[29],n[30],n[31],n[32],fields[35],fields[36]));
            }catch(NumberFormatException invalid){return null;}
        }
    }

    static String detail(Snapshot state,CompoundTag t,long now,boolean en){
        var text=new StringBuilder(state.encode(en));
        var log=t.getList("nightHistory",Tag.TAG_COMPOUND);
        for(int i=log.size()-1;i>=Math.max(0,log.size()-8);i--){
            var entry=log.getCompound(i);
            long age=Math.max(0,(now-entry.getLong("time"))/20);
            String elapsed=age<60?age+" s":age<3600?age/60+" min":age<86400?age/3600+" h":age/86400+" d";
            String line=entry.getString(en?"en":"es").replace('\n',' ').replace('\r',' ');
            if(line.isBlank())continue;
            if(text.length()+2+elapsed.length()+line.length()>1024)break;
            text.append('\n').append(elapsed).append('|').append(line);
        }
        return text.toString();
    }
    static void show(ProjectBoard b){
        if(b.m.getLevel().dimension()!=Orbital.MOON||!switch(b.m.kind()){
            case "terminal_lunar","banco_energia","cultivos"->true;
            default->false;
        })return;
        boolean en=b.p.getLanguage().startsWith("en");
        if(!b.m.team.equals(Worlds.team(b.p))||b.p.isSpectator()){
            b.line(en?"Only the colony team has access.":"Solo el equipo de la colonia tiene acceso.");
            return;
        }
        if(!b.t.getBoolean("camp")){
            b.line(en?"Deploy M-01 to see the forecast.":"Desplegá M-01 para ver el pronóstico.");
            return;
        }
        var s=snapshot(b.t,LunarNight.forecast(b.t,b.time));
        String order=null;
        if(b.action(s.crewKey(),en?"Crew":"Tripulación","",true))order="noche_tripula";
        if(b.action(s.sleepKey(),en?"Hibernation":"Hibernación","",true))order="noche_ahorro";
        if(b.action(s.pauseKey(),en?"Grow lights":"Lámparas","",s.stock.greenhouse()))order="noche_pausa";
        if(b.action("night_shelter",en?"Shelter":"Refugio","",!s.shelter.full()&&s.shelter.affordable(s.stock)))
            order="noche_refugio";
        if(order!=null){
            b.result(LunarNight.command(b.t,b.time,order,en));
            return; // ProjectLink solicita el estado actualizado después de aplicar la orden.
        }
        b.detail=detail(s,b.t,b.time,en);
        String log=LunarNight.log(b.t,en);
        b.line(log.isBlank()?(en?"Forecast includes the whole crew.":"El cálculo incluye a toda la tripulación prevista."):
            (en?"Last update · ":"Último aviso · ")+log);
    }
}
