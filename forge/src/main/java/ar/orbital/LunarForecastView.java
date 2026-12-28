package ar.orbital;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;

import static ar.orbital.PanelScreen.*;
import static ar.orbital.LunarReport.Snapshot;

/** Primer amanecer. La simulación y las decisiones siempre pertenecen al servidor. */
final class LunarForecastView {
    private static final int GOLD=0xffffc277,GRAY=0xffbed9d0,ALERT=0xffff9476,TROUGH=0xff3f5854;
    private static final int[] X={8,67,138,194,251,312};
    private static final String[] TABS={"summary","farm","posts","shelterTab","logTab"};
    private static final String[] RES={"electricity","oxygen","filter","water"};
    private static final Map<PanelScreen,LunarForecastView> views=new WeakHashMap<>();
    private int page;
    private String previous="";
    private String[] entries={};
    private Snapshot snapshot;

    static String text(String key,Object... args){return I18n.get("mekorbital.night."+key,args);}
    private static LunarForecastView get(PanelScreen p){return views.computeIfAbsent(p,key->new LunarForecastView());}
    static void page(PanelScreen p,int index){get(p).page=Math.max(0,Math.min(TABS.length-1,index));}
    static void init(PanelScreen p){
        for(int i=0;i<TABS.length;i++)p.control(X[i],46,X[i+1]-X[i]-3,16);
        p.control(8,178,114,18);
        p.control(126,178,183,18);
        p.control(171,178,138,18);
    }
    private Snapshot read(String detail){
        if(!previous.equals(detail)){
            entries=detail.split("\n",9);
            snapshot=Snapshot.decode(entries[0]);
            previous=detail;
        }
        return snapshot;
    }
    static int power(PanelScreen p,String detail){
        var report=get(p).read(detail);
        return report==null?-1:report.stock().power();
    }
    static void draw(PanelScreen p,GuiGraphics g,String detail,Consumer<String> send,Runnable back){
        var view=get(p);
        for(int i=0;i<TABS.length;i++){
            int tab=i;
            p.button(g,text(TABS[i]),X[i],46,X[i+1]-X[i]-3,16,i==view.page,()->page(p,tab));
        }
        var s=view.read(detail);
        if(s==null){
            p.panel(g,8,65,301,131);
            p.word(g,text("empty"),15,121,287,GOLD);
            p.button(g,text("back"),171,178,138,18,true,back);
            return;
        }
        if(view.page==4){log(p,g,view.entries);return;}
        sky(p,g,s);
        switch(view.page){
            case 0->reserves(p,g,s,send);
            case 1->greenhouse(p,g,s,send);
            case 2->grid(p,g,s);
            case 3->shelter(p,g,s,send);
        }
    }
    private static void log(PanelScreen p,GuiGraphics g,String[] entries){
        p.panel(g,8,65,301,131);
        p.word(g,text("elapsed"),15,71,49,GRAY);
        p.word(g,text("events"),70,71,232,cyan);
        p.rect(g,15,82,287,1,TROUGH);
        if(entries.length<2)p.word(g,text("allClear"),15,92,287,white);
        for(int i=1;i<entries.length;i++){
            int cut=entries[i].indexOf('|'),y=87+(i-1)*13;
            if(cut<0)continue;
            p.word(g,entries[i].substring(0,cut),15,y,49,GRAY);
            p.word(g,entries[i].substring(cut+1),70,y,232,i==1?cyan:white);
        }
    }
    private static String two(int n){return n<10?"0"+n:""+n;}
    static String clock(int seconds){
        int n=Math.abs(seconds);
        return (seconds<0?"−":"")+(n>=3600?n/3600+":"+two(n/60%60):two(n/60))+":"+two(n%60);
    }
    private static String rate(int n){return energy(n)+"/t";}
    private static String air(int n){return number(n)+" mB";}
    private static void right(PanelScreen p,GuiGraphics g,String line,int right,int y,int w,int color){
        p.word(g,line,right-Math.min(w,p.getFont().width(line)),y,w,color);
    }

    private static String advice(Snapshot s){
        var f=s.f();
        if(f.first()==0)return f.dawn()<0?text("okPolar",clock(f.nightSeconds())):text("ok");
        String item=switch(f.first()){
            case 1->energyUnit();case 2->"O₂";case 3->text("filter");default->text("water");
        };
        String reason=f.seconds()>0?text("need",item,clock(f.seconds())):text("needNow",item);
        String fix=switch(f.first()){
            case 1->s.stock().greenhouse()&&f.pause()==0&&f.pauseEnergy()>=0&&f.pauseShortage()==0?
                text("pauseFix"):!s.grid().fault().isBlank()||f.energyLeft()>=0?text("gridFix"):text("addFe",energy(-(long)f.energyLeft()));
            case 2->text("addO2",number(Math.max(1,f.shortage())));
            case 3->text("addFilters",number(Math.max(1,(1799-f.filtersLeft())/1800)));
            default->text("addWater");
        };
        return reason+" · "+fix;
    }
    private static void sky(PanelScreen p,GuiGraphics g,Snapshot s){
        var f=s.f();
        int length=Math.max(1,f.dawn()<0?f.nightSeconds():f.dawn());
        p.panel(g,8,65,301,39);
        String light=f.dawn()<0?text("polar"):f.dayLeft()>0?text("dusk",clock(f.dayLeft())):text("dawn",clock(f.dawn()));
        p.word(g,light,15,70,165,cyan);
        String mode=f.pause()>0&&f.dayLeft()>0&&f.mode()==0?text("scheduled"):text("mode"+f.mode());
        right(p,g,mode,302,70,120,f.mode()>=2?GOLD:GRAY);
        int day=287*f.dayLeft()/length;
        p.rect(g,15,82,287,5,0xff406288);
        if(day>0)p.rect(g,15,82,day,5,GOLD);
        int lightAt=s.grid().next()>0?s.grid().next():f.gridDawn();
        if(lightAt>0&&lightAt<=length)p.rect(g,15+285*lightAt/length,81,2,7,white);
        if(f.seconds()>=0)p.rect(g,15+285*f.seconds()/length,81,2,7,ALERT);
        if(p.over(15,80,287,9)){
            int delta=(p.mx-15)*length/286;
            p.tip=text("when",clock(delta),text(delta<f.dayLeft()?"day":"dark"))+"\n"+text("timeline");
        }else if(p.over(8,65,301,15)){
            p.tip=text(f.dawn()<0?"polarTip":"dawnTip",clock(f.nightSeconds()));
            if(f.dawn()>=0)p.tip+="\n"+text("dawn",clock(f.dawn()));
        }
        p.word(g,advice(s),15,91,287,f.first()==0?white:GOLD);
    }
    private static void reserves(PanelScreen p,GuiGraphics g,Snapshot s,Consumer<String> send){
        var f=s.f();
        var a=s.stock();
        p.panel(g,8,106,301,69);
        p.word(g,text("res"),15,111,66,GRAY);
        right(p,g,text("current"),177,111,94,GRAY);
        right(p,g,text("after"),302,111,117,GRAY);
        int[] left={f.energyLeft(),f.oxygenLeft(),f.filtersLeft(),f.waterLeft()};
        String[] now={energy(a.power()),air(a.oxygen()),clock(a.filters()),number(a.water())};
        String[] after={energy(left[0]),air(left[1]),clock(left[2]),number(left[3])};
        p.rect(g,15,121,287,1,TROUGH);
        for(int i=0;i<4;i++){
            int y=124+i*12;
            p.word(g,text(RES[i]),15,y,66,white);
            right(p,g,now[i],177,y,94,white);
            String line=after[i];
            if(i==0&&p.getFont().width(text("minimum")+" "+line)<=117)line=text("minimum")+" "+line;
            right(p,g,line,302,y,117,left[i]<0||i==1&&f.shortage()>0?ALERT:cyan);
            if(p.over(10,y-2,297,12))p.tip=switch(i){
                case 0->text("powerTip",energy(left[0]),energy(f.solar()),energy(f.draw()));
                case 1->text("oxyTip",number(left[1]))+(f.shortage()>0?"\n"+text("addO2",number(f.shortage())):"");
                case 2->text("filterTip",number(left[2]))+(left[2]<0?"\n"+text("addFilters",number((1799-left[2])/1800)):"");
                default->text("waterTip",number(left[3]));
            };
        }
        p.button(g,text("crew",f.crew()),8,178,114,18,true,()->send.accept(s.crewKey()));
        if(p.over(8,178,114,18))p.tip=text("crewTip");
        p.button(g,text("hiber",text(a.hibernate()?"auto":"offline")),126,178,183,18,a.hibernate(),()->send.accept(s.sleepKey()));
        if(p.over(126,178,183,18))p.tip=text("hiberTip");
    }

    private static void greenhouse(PanelScreen p,GuiGraphics g,Snapshot s,Consumer<String> send){
        var f=s.f();
        boolean paused=f.pause()>0,day=f.dayLeft()>0&&f.mode()!=1;
        p.panel(g,8,106,301,69);
        if(!s.stock().greenhouse()){
            p.icon(g,"huerta",1,15,111);
            p.word(g,text("noGreen"),37,115,265,GOLD);
            int y=137;
            String rest=text("greenHint");
            while(!rest.isEmpty()&&y<170){
                String part=p.getFont().plainSubstrByWidth(rest,287);
                if(part.length()<rest.length()&&part.lastIndexOf(' ')>0)part=part.substring(0,part.lastIndexOf(' '));
                if(part.isEmpty())break;
                p.word(g,part,15,y,287,white);
                rest=rest.substring(part.length()).stripLeading();
                y+=11;
            }
            return;
        }
        String status=paused?text(day?"timerAt":"timer",clock(f.pause())):text(s.stock().lit()?"greenLive":"greenHold");
        p.word(g,status,15,111,128,cyan);
        right(p,g,text("saving",energy(f.saved())),302,111,157,GOLD);
        p.rect(g,15,122,287,1,TROUGH);
        p.word(g,text("minimum")+" "+energyUnit(),15,142,78,GRAY);
        p.word(g,"O₂",15,158,78,GRAY);
        for(int i=0;i<2;i++){
            boolean with=i==1;
            int x=with?302:193;
            boolean selected=paused==with;
            int power=selected?f.energyLeft():f.pauseEnergy(),oxygen=selected?f.oxygenLeft():f.pauseOxygen();
            right(p,g,text(with?"with":"without"),x,127,98,selected?cyan:GRAY);
            right(p,g,energy(power),x,142,98,power<0?ALERT:white);
            right(p,g,air(oxygen),x,158,98,(selected?f.shortage():f.pauseShortage())>0?ALERT:white);
        }
        int cost=paused?f.shortage():f.pauseShortage();
        p.word(g,text(cost>0?"risk":"safe"),10,183,157,cost>0?0xff8b3019:ink);
        String action=paused?text(day?"cancel":"resume"):text(day?"plan":"pause");
        p.button(g,action,171,178,138,18,true,()->send.accept(s.pauseKey()));
        if(p.over(8,106,301,90)&&p.tip.isEmpty())
            p.tip=text("pausePower",energy(f.saved()))+(cost>0?"\n"+text("addO2",number(cost)):"");
    }
    private static void grid(PanelScreen p,GuiGraphics g,Snapshot s){
        var f=s.f();
        var grid=s.grid();
        p.panel(g,8,106,301,54);
        int net=f.solar()-f.draw();
        p.word(g,text("online",grid.online(),grid.total()),15,111,144,GRAY);
        right(p,g,rate(grid.feed()),302,111,135,cyan);
        p.word(g,text("source")+" · "+rate(f.solar()-grid.feed()),15,126,144,white);
        right(p,g,text("drawRate",energy(f.draw())),302,126,139,white);
        p.word(g,text("balance")+" · "+(net>0?"+":"")+rate(net),15,141,151,net<0?GOLD:cyan);
        int eta=grid.next()<0?f.gridDawn():grid.next();
        String next=eta>0?text("postTime",clock(eta)):grid.feed()>0?text("powered"):grid.online()==0?text("none"):text("noSun");
        right(p,g,next,302,141,135,GRAY);
        boolean fault=!grid.fault().isBlank();
        if(grid.total()==0&&!fault){
            p.word(g,text("cables"),10,163,290,ink);
            p.word(g,text("bottom"),10,175,290,ink);
            p.word(g,text("wings"),10,187,290,ink);
        }else{
            String detail=fault?grid.fault():eta>0?text("next",clock(eta),grid.position()):text("east");
            p.word(g,detail,10,163,294,fault?0xff8b3019:ink);
            p.word(g,text(fault?"fix":"inspect"),10,176,294,ink);
            p.word(g,text("networkHelp"),10,188,294,soft);
        }
        if(p.over(8,106,301,90)){
            String nextAt=grid.next()>0?text("next",clock(grid.next()),grid.position())+"\n":"";
            p.tip=(fault?grid.fault()+"\n":"")+nextAt+text("gridPower",energy(LunarGrid.OUTPUT));
        }
    }
    private static void shelter(PanelScreen p,GuiGraphics g,Snapshot s,Consumer<String> send){
        var shelter=s.shelter();
        p.panel(g,8,106,301,69);
        p.word(g,text("shelter",clock(s.f().refuge())),15,111,179,s.f().refuge()>0?cyan:GOLD);
        right(p,g,text("crew",s.f().crew()),302,111,106,GRAY);
        int[] values={shelter.power(),shelter.oxygen(),shelter.filters()};
        int[] cap={240000,300,300};
        String[] units={""," mB"," s"};
        for(int i=0;i<3;i++){
            int y=127+15*i;
            p.word(g,text(RES[i]),15,y,64,GRAY);
            p.rect(g,80,y+1,97,6,TROUGH);
            if(values[i]>0)p.rect(g,80,y+1,Math.min(97,97*values[i]/cap[i]),6,cyan);
            right(p,g,i==0?energy(values[i],cap[i]):number(values[i])+" / "+number(cap[i])+units[i],302,y,121,white);
        }
        p.word(g,text("automatic"),10,183,155,ink);
        if(!shelter.full()&&shelter.affordable(s.stock()))
            p.button(g,text("fill"),171,178,138,18,true,()->send.accept("night_shelter"));
        else right(p,g,text(shelter.full()?"full":"short"),302,183,138,shelter.full()?sea:0xff8b3019);
        if(p.over(8,106,301,90))p.tip=text("shelterPower",energy(shelter.needFE()),number(shelter.needO2()),number(shelter.needFilter()),energy(2400));
    }
}
