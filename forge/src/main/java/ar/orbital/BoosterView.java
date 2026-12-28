package ar.orbital;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static ar.orbital.PanelScreen.*;

/** Vista de la recuperación en el controlador. El servidor decide si la maniobra es viable. */
final class BoosterView {
    private static final String TOWER="torre_mk2", KIT="kit_retorno";
    private static final int AMBER=0xffffbd78, DIM=0xffabd3c7, TRACK=0xff39504b;

    private BoosterView(){}
    static String tr(String key,Object... args){
        return Component.translatable("mekorbital.flight."+key,args).getString();
    }
    static List<String> groups(Machine m){
        var base=Frames.groups(m);
        if(!m.kind().equals("controlador")||m.state.getBoolean("compact"))return base;
        var result=new java.util.ArrayList<>(base);
        result.add(TOWER);
        return result;
    }
    static void open(PanelScreen p){
        p.selectTab(2);
        p.index=Math.max(0,p.rows().indexOf(TOWER));
    }
    static String label(){return tr("tower");}
    static String registration(Machine m){
        String code=BoosterRecovery.serial(m);
        return code.isBlank()?"Super Heavy":"SH-"+code;
    }
    static String service(Machine m){
        if(BoosterRecovery.overhaul(m))return tr("overhaul");
        if(BoosterRecovery.spares(m))return tr("extra");
        return tr("normal");
    }
    static String schedule(){
        return tr("schedule",
            BoosterConfig.sparesEvery(),BoosterConfig.sparesMotors(),BoosterConfig.sparesFins(),BoosterConfig.life());
    }
    static String next(Machine m){
        if(!BoosterRecovery.unlocked(m))return tr("unlock");
        if(!BoosterRecovery.mk2(m))return tr("tower_next");
        if(!BoosterRecovery.kit(m))return tr("kit_next");
        return requirements();
    }
    static String requirements(){
        return tr("catch_conditions",energy(BoosterConfig.captureFE()),BoosterConfig.clearance());
    }
    static String contract(Machine m){
        if(BoosterRecovery.armed(m))return tr("capture");
        return tr("discard");
    }
    static String state(Machine m){
        return BoosterRecovery.phase(m)==BoosterRecovery.Phase.IDLE?contract(m):phase(BoosterRecovery.phase(m));
    }
    private static String phase(BoosterRecovery.Phase phase){
        return switch(phase){
            case ASCENT -> tr("ascent");
            case BOOSTBACK -> tr("back");
            case LANDING -> tr("landing");
            case CAUGHT -> tr("caught");
            case LOST -> tr("lost");
            case IDLE -> "";
        };
    }
    static String budget(int saved){
        return saved>=0?tr("saved",number(saved)):
            tr("over",number(-saved));
    }
    static int count(Plans.Job job){
        return job==null?0:job.needs().values().stream().mapToInt(Integer::intValue).sum();
    }
    static int delta(Plans.Job job){
        return count(Plans.get("controlador","reposicion_a"))-count(job);
    }
    static String record(Machine m){
        return tr("history",registration(m),number(BoosterRecovery.flights(m)));
    }
    static String forecast(Machine m){
        if(!BoosterRecovery.failure(m).isBlank())return BoosterRecovery.failure(m);
        if(!BoosterRecovery.caught(m)&&!m.state.getBoolean("pair"))return next(m);
        var job=BoosterShop.job(m,Plans.get("controlador","reapilar"));
        return service(m)+"\n"+budget(delta(job))+" · "+time(job.ticks())+"\n"+schedule();
    }

    static String reserve(int extra){
        return tr("reserve",number(extra),number(extra));
    }
    static String prep(Machine m,String key){
        int extra=Launch.fuelMB(m,key)-Launch.fuel(m,key)*1000;
        return (extra>0?reserve(extra):contract(m))+"\n"+next(m);
    }
    static String oxygen(int gas){
        return (gas>0?tr("gas",number(gas))+"\n":"")
            +tr("lox");
    }
    static String fuel(String label,int amount,int need,boolean checked){
        return label+"  "+number(amount)+(checked?" / "+number(need):" mB");
    }

    static String remoteTip(RemotePanel.Report data,boolean checked){
        String fluids=tr("remote",number(data.water()),number(data.oxygen()));
        if(!checked)return fluids;
        return tr("meters")+"\n"+
            (data.reserve()>0?reserve(data.reserve())+"\n":"")+fluids;
    }

    static String clearance(int radius){
        return tr("clearance",radius);
    }
    static String eta(int ticks){
        return tr("eta",Math.max(0,(BoosterRecovery.CAPTURE-ticks+19)/20));
    }
    static void remoteTrack(PanelScreen p,GuiGraphics g,RemotePanel.Report data){
        boolean failure=data.recovery()==BoosterRecovery.Phase.LOST;
        boolean pending=data.elapsed()<BoosterRecovery.CAPTURE;
        String name=data.booster().isBlank()?"Super Heavy":"SH-"+data.booster();
        String title=name+" · "+phase(data.recovery());
        p.word(g,title,15,133,283,failure?AMBER:cyan);
        String detail=!pending?failure?data.failure():data.status():
            eta(data.elapsed())+" · "+energy(data.energy(),data.captureCost());
        p.word(g,detail,15,150,283,pending&&data.energy()<data.captureCost()?AMBER:white);
        String note=pending?clearance(data.clearance()):data.automatic()?
            tr("auto_return"):tr("moon_return");
        p.word(g,note,15,167,283,pending?AMBER:DIM);
        if(p.over(9,129,299,55))p.tip=title+"\n"+detail+"\n"+note+"\n"+data.status();
    }

    /** Obra tiene una sola fila Mk2. Después de la torre, la misma fila pide el kit. */
    static boolean construction(PanelScreen p,GuiGraphics g,String group){
        if(!group.equals(TOWER))return false;
        Machine m=p.m;
        boolean built=BoosterRecovery.mk2(m),ready=built&&BoosterRecovery.kit(m);
        p.panel(g,123,46,186,141);
        String step=ready?tr("online"):built?tr("kit"):label();
        p.word(g,step,129,52,140,ready?cyan:white);
        p.word(g,ready?"2/2":built?"1/2":"0/2",281,52,23,DIM);
        p.rect(g,129,65,173,3,TRACK);
        if(built)p.rect(g,129,65,ready?173:86,3,sea);
        p.button(g,tr("depot"),8,192,111,22,false,p::openStorage);
        if(p.over(8,192,111,22))p.tip=tr("pay");
        if(ready){
            report(p,g,m);
            return true;
        }
        String key=built?KIT:TOWER;
        var cost=BoosterShop.installCost(key);
        var player=Minecraft.getInstance().player;
        boolean creative=player!=null&&player.isCreative();
        String issue=BoosterShop.installCheck(m,key);
        boolean locked=!BoosterRecovery.unlocked(m);
        String explanation=locked?next(m):!issue.isEmpty()?issue:built?
            tr("source"):
            tr("build_first");
        var lines=p.getFont().split(Component.literal(explanation),171);
        for(int i=0;i<Math.min(2,lines.size());i++)
            g.drawString(p.getFont(),lines.get(i),p.getGuiLeft()+129,p.getGuiTop()+74+11*i,locked||!issue.isEmpty()?AMBER:white,false);
        if(p.over(124,70,182,28))p.tip=explanation+"\n"+requirements();
        boolean paid=true;
        int i=0;
        for(var e:cost.entrySet()){
            String id=e.getKey();
            int count=e.getValue(),stored=m.store.count(id);
            boolean enough=stored>=count;
            paid&=enough;
            int x=129+(i%6)*28,y=99+(i/6)*25;
            p.icon(g,id,count,x+3,y);
            p.rect(g,x+3,y+17,16,2,enough?cyan:AMBER);
            if(p.over(x,y-1,24,21))p.tip=p.recipeName(id)+"\n"+tr("stock",number(stored),number(count));
            i++;
        }
        p.word(g,creative?tr("creative"):paid?tr("stocked"):tr("input"),129,150,173,paid||creative?cyan:AMBER);
        String fee=tr("fuel",BoosterConfig.fuelPercent());
        p.word(g,fee,129,167,173,DIM);
        if(p.over(124,163,182,21))p.tip=fee+"\n"+requirements();
        if(!locked&&issue.isEmpty()&&(paid||creative)){
            p.button(g,built?tr("fit"):tr("upgrade"),
                123,192,186,22,true,()->p.send("build/"+key));
            if(p.over(123,192,186,22))p.tip=creative?step:tr("consume");
        }else{
            p.word(g,locked?tr("locked"):!issue.isEmpty()?issue:tr("missing"),126,199,182,soft);
            if(p.over(123,192,186,22))p.tip=locked||!issue.isEmpty()?explanation:tr("pay");
        }
        return true;
    }
    private static void report(PanelScreen p,GuiGraphics g,Machine m){
        boolean linked=m.state.getBoolean("linked");
        boolean powered=m.store.fe>=BoosterConfig.captureFE();
        p.word(g,record(m),129,75,173,white);
        p.word(g,state(m),129,90,173,BoosterRecovery.failure(m).isBlank()?cyan:AMBER);
        String frequency=linked?tr("link",FrequencyView.digits(m.state.getInt("frequency"))):tr("unlinked");
        p.word(g,frequency,129,108,173,linked?cyan:AMBER);
        p.word(g,energy(m.store.fe,BoosterConfig.captureFE()),129,122,173,powered?cyan:AMBER);
        p.word(g,tr("clear",BoosterConfig.clearance()),129,136,173,DIM);
        p.word(g,tr("fuel",BoosterConfig.fuelPercent()),129,151,173,white);
        p.word(g,tr("inspection_rate",energy(BoosterConfig.reviewFE())),129,166,173,DIM);
        if(p.over(124,70,183,34))p.tip=record(m)+"\n"+forecast(m);
        if(p.over(124,104,183,76))p.tip=requirements()+"\n"+schedule();
        p.word(g,BoosterRecovery.failure(m).isBlank()?tr("auto"):BoosterRecovery.failure(m),126,199,182,ink);
    }
}
