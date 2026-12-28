package ar.orbital;

import java.util.List;
import java.util.Map;
import mekanism.api.chemical.ChemicalTankBuilder;
import mekanism.client.gui.element.bar.GuiBar;
import mekanism.client.gui.element.bar.GuiDynamicHorizontalRateBar;
import mekanism.client.gui.element.gauge.*;
import mekanism.client.gui.element.progress.*;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import static ar.orbital.PanelScreen.*;

// Los slots interactivos pertenecen a Panel. Las flechas y los medidores de Mekanism
// leen el estado sincronizado. Los botones usan las mismas validaciones del servidor.
final class ProcessView {
    private static final int amber=0xffffbd83, muted=0xffbfd3cc, ok=0xff13543e, alert=0xff883714;
    private static final int RIGHT=150, WIDTH=159;

    private static String tr(String key,Object... args){
        return Component.translatable("mekorbital.process."+key,args).getString();
    }

    // La vista previa y el taller consultan la misma receta ajustada que usa Machine.begin.
    // El lote activo conserva su duración reservada, incluso si viene de una partida anterior.
    record Cycle(int ticks,int rate){
        long total(){return (long)ticks*rate;}
        String summary(){return time(ticks)+" · "+energy(rate)+"/t";}
        String detail(){return summary()+" · "+energy(total());}
    }
    private static Cycle cycle(Machine m,Plans.Job job){
        int ticks=m.work>0&&job.id().equals(m.recipe)?m.work:m.upgrades.ticks(job);
        return new Cycle(ticks,m.upgrades.cost(job));
    }

    static void init(PanelScreen p){
        var m=p.m;
        boolean gas=m.kind().equals("nucleo"),ice=m.kind().equals("fundidor_hielo");
        var recipes=Plans.jobs(m.kind());
        for(int i=0;i<recipes.size();i++)if(recipes.get(i).id().equals(m.recipe))p.index=i;
        IProgressInfoHandler progress=()->m.work<=0?0:Math.min(1,m.progress/(double)m.work);
        GuiProgress.ColorDetails flow=new GuiProgress.ColorDetails(){
            public int getColorFrom(){return m.live?0xff187855:0xffaa5429;}
            public int getColorTo(){return m.live?0xff45ffab:amber;}
        };
        if(gas){
            // Los tanques del visor son de solo lectura. Nunca se enlazan al cuentagotas.
            gasGauge(p,1,8,59,tr("hydrogen_in"));
            gasGauge(p,2,8,93,tr("carbon_in"));
            gasGauge(p,3,291,59,tr("methane_out"));
            waterGauge(p,291,93,GaugeType.SMALL);
            p.widget(new GuiProgress(progress,ProgressType.SMALL_RIGHT,p,111,80).colored(flow));
            p.widget(new GuiProgress(progress,ProgressType.SMALL_RIGHT,p,176,80).colored(flow));
            p.widget(new GuiDynamicHorizontalRateBar(p,new GuiBar.IBarInfoHandler(){
                public double getLevel(){return Math.max(0,Math.min(1,m.heat/100d));}
                public Component getTooltip(){
                    return Component.translatable(m.heat>88?"mekorbital.process.heat_cooling":"mekorbital.process.heat_limit",m.heat);
                }
            },114,113,87));
            p.control(8,184,133,17);
        }else{
            p.widget(new GuiProgress(progress,ProgressType.LARGE_RIGHT,p,72,69).colored(flow));
            p.widget(new GuiProgress(progress,ProgressType.LARGE_RIGHT,p,160,69).colored(flow));
            if(ice){
                waterGauge(p,222,46,GaugeType.SMALL_MED);
                p.widget(new GuiProgress(progress,ProgressType.FLAME,p,133,66));
            }else{
                p.control(247,64,62,18);
                for(int i=0;i<Math.min(5,recipes.size());i++)p.control(28,rowY(m,i),113,17);
            }
            p.control(RIGHT,203,WIDTH,14);
        }
        p.control(RIGHT,184,96,17);
        p.control(248,184,61,17);
    }

    private static void gasGauge(PanelScreen p,int index,int x,int y,String label){
        var tank=ChemicalTankBuilder.GAS.create(Stores.GAS,null);
        var gauge=new GuiGasGauge(()->{
            if(tank.getStored()!=p.m.store.gas[index])tank.setStack(p.m.store.gases.getChemicalInTank(index));
            return tank;
        },List::of,GaugeType.SMALL.with(index==3?GaugeInfo.ORANGE:GaugeInfo.BLUE),p,x,y){
            @Override public void onClick(double mx,double my,int button){}
        };
        gauge.setLabel(Component.literal(label));
        p.widget(gauge);
    }

    private static void waterGauge(PanelScreen p,int x,int y,GaugeType size){
        var tank=BasicFluidTank.create(Stores.LIQUID,null);
        var gauge=new GuiFluidGauge(()->{
            if(tank.getFluidAmount()!=p.m.store.fluid[0])tank.setStack(p.m.store.liquids.getFluidInTank(0));
            return tank;
        },List::of,size.with(GaugeInfo.AQUA),p,x,y){
            @Override public void onClick(double mx,double my,int button){}
        };
        gauge.setLabel(Component.translatable("mekorbital.process.water_out"));
        p.widget(gauge);
    }

    static void draw(PanelScreen p,GuiGraphics g){
        var m=p.m;
        var jobs=Plans.jobs(m.kind());
        if(jobs.isEmpty())return;
        if(p.index<0||p.index>=jobs.size())p.index=0;
        var selected=jobs.get(p.index);
        var running=m.work>0?Plans.current(m.kind(),m.recipe,m.work):null;
        var current=running==null?selected:running;
        var cycle=cycle(m,current);
        if(m.kind().equals("nucleo")){
            reactor(p,g,cycle);
        }else{
            boolean ice=m.kind().equals("fundidor_hielo");
            line(p,g,current,ice,cycle);
            if(ice)melter(p,g,current);
            else products(p,g,jobs,selected);
            // Un ciclo reservado en una versión anterior puede haber pasado a una CNC.
            int runningIndex=running==null?-1:jobs.indexOf(running);
            boolean preview=runningIndex>=0&&runningIndex!=p.index;
            boolean need=!m.store.missing(selected.needs()).isEmpty();
            String text=preview?tr("current"):running==null&&need?tr("from_inventory"):tr("storage");
            p.button(g,text,RIGHT,203,WIDTH,14,running==null&&need,()->{
                if(preview)p.index=runningIndex;
                else if(running==null&&need)p.preview(selected);
                else p.openStorage();
            });
            if(p.over(RIGHT,203,WIDTH,14))p.tip=preview?tr("current_tip"):
                running==null&&need?tr("transfer_tip"):
                tr("storage_tip");
        }
        controls(p,g,current,cycle);
    }

    private static void controls(PanelScreen p,GuiGraphics g,Plans.Job job,Cycle cycle){
        var m=p.m;
        boolean toggle=m.work>0||m.paused;
        boolean reactor=job.mode().equals("reactor");
        boolean loaded=reactor?m.store.gas[1]>=2000&&m.store.gas[2]>=1000&&m.heat<=88:
            m.store.missing(job.needs()).isEmpty();
        String action=m.paused?tr("resume"):m.work>0?tr("pause"):tr("start");
        p.button(g,action,RIGHT,184,96,17,toggle||loaded,()->p.send(toggle?"pause":"make/"+job.id()));
        long pending=(long)Math.max(0,m.work-m.progress)*cycle.rate();
        if(p.over(RIGHT,184,96,17)){
            if(m.paused&&m.work==0)p.tip=tr("unpause");
            else if(toggle)p.tip=(m.paused?tr("continue"):tr("keep"))+
                "\n"+tr("pending_power",progress(m),energy(pending));
            else p.tip=(!loaded?(reactor?tr("check_heat"):tr("supply"))+"\n":"")+
                tr("cycle_power",time(cycle.ticks()),energy(cycle.rate()),energy(cycle.total()));
        }
        p.button(g,m.loop?"Auto ✓":"Auto",248,184,61,17,m.loop,()->p.send("loop"));
        if(p.over(248,184,61,17)){
            var next=Plans.get(m.kind(),m.recipe);
            p.tip=tr("auto_tip");
            if(next==null)p.tip+="\n"+tr("auto_first");
            else{
                int batches=reactor?Math.min(m.store.gas[1]/2000,m.store.gas[2]/1000):
                    next.needs().entrySet().stream().mapToInt(e->m.store.count(e.getKey())/e.getValue()).min().orElse(0);
                long available=Math.max(0L,m.store.fe-pending);
                long perCycle=(long)m.upgrades.cost(next)*m.upgrades.ticks(next);
                p.tip+="\n"+tr("auto_inputs",product(p,next),number(batches));
                if(perCycle>0)p.tip+="\n"+tr("auto_energy",number(available/perCycle));
            }
        }
    }

    private static void center(PanelScreen p,GuiGraphics g,String text,int x,int y,int w,int color){
        int left=x+Math.max(0,(w-p.getFont().width(text))/2);
        p.word(g,text,left,y,w,color);
    }

    private static String progress(Machine m){
        if(m.work<=0)return "";
        return tr("remaining",time(Math.max(0,m.work-m.progress)));
    }

    private static void line(PanelScreen p,GuiGraphics g,Plans.Job j,boolean ice,Cycle cycle){
        var m=p.m;
        center(p,g,tr("input"),8,50,ice?56:74,ink);
        String stage=ice?tr("melting"):m.kind().equals("compactador")?tr("pressing"):
            switch(j.mode()){case "alambre"->tr("drawing");case "curvado"->tr("bending");case "perfil"->tr("shaping");default->tr("rolling");};
        center(p,g,stage,82,50,116,ink);
        if(!ice){
            p.icon(g,m.kind(),1,132,65);
            int units=0;
            for(int i=27;i<36;i++)units+=m.store.inventory.getStackInSlot(i).getCount();
            p.word(g,tr("output")+(units>0?" · "+number(units):""),224,50,83,ink);
            p.button(g,tr("collect"),247,64,62,18,units>0,()->p.send("collect"));
            if(p.over(247,64,62,18))p.tip=units==0?tr("empty"):
                units==1?tr("collect_one"):tr("collect_many",number(units));
        }
        int width=ice?201:301;
        String detail=m.work>0?progress(m)+" · "+energy(cycle.rate())+"/t":cycle.detail();
        center(p,g,p.getFont().width(detail)>width?cycle.summary():detail,8,88,width,ink);
        if(p.over(70,62,140,22)||p.over(8,85,width,13))p.tip=product(p,j)+"\n"+tr("cycle_detail",cycle.detail())+(m.work>0?"\n"+p.status():"");
        p.rect(g,8,100,301,1,0xff919797);
    }

    private static int rowY(Machine m,int i){
        if(!m.kind().equals("compactador"))return 117+i*20;
        // Las dos recetas agregadas en Plans se registran después de placa y fibra.
        // Agrupar por uso sin alterar los índices de receta del menú.
        return switch(Plans.jobs(m.kind()).get(i).id()){
            case "placa"->117;
            case "cimiento"->137;
            case "fibra"->172;
            case "raices"->192;
            default->117+i*20;
        };
    }

    private static String product(PanelScreen p,Plans.Job j){
        return j.id().equals("ligera")?tr("light_plate"):p.recipeName(j.id());
    }

    private static void products(PanelScreen p,GuiGraphics g,List<Plans.Job> jobs,Plans.Job j){
        var m=p.m;
        boolean lunar=m.kind().equals("compactador");
        p.word(g,lunar?tr("moon_base"):tr("choose"),9,105,132,ink);
        if(lunar)p.word(g,tr("greenhouse"),9,159,132,ink);
        p.scroll=Math.max(0,Math.min(p.scroll,jobs.size()-5));
        if(jobs.size()>5)p.scrollZone(8,115,134,101);
        for(int i=0;i<5&&p.scroll+i<jobs.size();i++){
            int index=p.scroll+i,y=rowY(m,i);
            var row=jobs.get(index);
            p.icon(g,row.id(),row.count(),9,y);
            String name=product(p,row);
            p.button(g,name,28,y,113,17,index==p.index,()->p.index=index);
            if(p.over(8,y,133,17))p.tip=row.count()+" × "+name+"\n"+tr("cycle_detail",cycle(m,row).detail());
        }
        var result=new ItemStack(Orbital.item(j.id()),j.count());
        boolean active=m.work>0&&m.recipe.equals(j.id());
        p.panel(g,RIGHT,104,WIDTH,76);
        p.word(g,j.count()+" × "+product(p,j),155,109,149,cyan);
        int row=0;
        for(var e:j.needs().entrySet())ingredient(p,g,e,122+19*row++,active);
        if(row==1&&lunar){
            String use=j.id().equals("placa")?tr("slabs"):tr("fibres");
            p.word(g,use,155,145,149,muted);
        }
        boolean ready=m.store.missing(j.needs()).isEmpty();
        boolean colony=lunar&&m.getLevel().dimension()==Orbital.MOON;
        boolean full=!m.store.insert(result,true);
        boolean power=m.store.fe>=m.upgrades.cost(j);
        String hint=active?m.paused?tr("paused"):!m.live?p.status():tr("reserved"):
            m.work>0?tr("preview"):!ready?tr("ingredients"):full?tr("clear_output"):
            power?tr("ready"):colony?tr("grid_power"):tr("power");
        boolean good=active?m.live:m.work==0&&ready&&!full&&power;
        p.word(g,hint,155,166,149,good?cyan:m.work>0&&!active?muted:amber);
        if(colony&&!power&&p.over(151,162,157,16))
            p.tip=tr("grid_reserve",energy(120000));
    }

    private static void ingredient(PanelScreen p,GuiGraphics g,Map.Entry<String,Integer> e,int y,boolean paid){
        int n=e.getValue(),have=p.m.store.count(e.getKey());
        String name=Orbital.item(e.getKey()).getDescription().getString();
        String qty=paid?"× "+n:number(have)+"/"+n;
        int edge=304-p.getFont().width(qty);
        p.icon(g,e.getKey(),1,154,y);
        p.word(g,name,173,y+4,edge-176,white);
        p.word(g,qty,edge,y+4,305-edge,paid||have>=n?cyan:amber);
        if(p.over(151,y,157,17))p.tip=tr("ingredient",name,n)+"\n"+(paid?tr("used",n)+" · ":"")+
            tr("stored",number(have))+(!paid&&have<n?" · "+(n-have==1?tr("missing_one"):tr("missing_many",n-have)):"")+p.sourceHint(e.getKey());
    }

    private static void melter(PanelScreen p,GuiGraphics g,Plans.Job j){
        var m=p.m;
        int amount=m.store.fluid[0],cycles=Math.max(0,(1000-amount+j.count()-1)/j.count());
        boolean full=amount>Stores.LIQUID-j.count();
        p.word(g,tr("water"),245,50,62,ink);
        p.word(g,number(amount)+" mB",245,65,64,full?alert:ok);
        p.word(g,"+"+j.count()+" mB",245,81,64,soft);
        p.word(g,tr("lunar_ice"),9,110,132,ink);
        p.icon(g,"hielo_lunar",1,9,126);
        p.word(g,tr("icy_regolith"),29,130,111,ink);
        p.word(g,tr("find"),9,151,132,soft);
        p.word(g,tr("beneath"),9,163,132,soft);
        p.word(g,tr("shadow"),9,175,132,soft);
        p.word(g,tr("water_output"),9,195,132,ink);
        p.word(g,tr("pipe"),9,207,132,soft);
        p.panel(g,RIGHT,104,WIDTH,76);
        p.word(g,tr("water_cycle",j.count()),155,110,149,cyan);
        for(var e:j.needs().entrySet())ingredient(p,g,e,124,m.work>0);
        p.word(g,tr("free",number(Stores.LIQUID-amount)),155,148,149,muted);
        String next=full?tr("extract_water"):cycles==0?tr("can_fill"):cycles==1?tr("bucket_one"):tr("bucket_many",cycles);
        p.word(g,next,155,165,149,full?amber:white);
        if(p.over(151,145,157,32))p.tip=number(amount)+" / "+number(Stores.LIQUID)+" mB\n"+
            tr("bucket_hint",number((Stores.LIQUID-amount)/j.count()));
    }

    private static void reactor(PanelScreen p,GuiGraphics g,Cycle cycle){
        var m=p.m;
        var s=m.store;
        p.word(g,tr("inputs"),8,47,97,ink);
        center(p,g,tr("reactor"),108,47,99,ink);
        p.word(g,tr("outputs"),212,47,91,ink);
        reading(p,g,"H₂",s.gas[1],2000,30,59,false,Stores.GAS);
        reading(p,g,"CO₂",s.gas[2],1000,30,93,false,Stores.GAS);
        reading(p,g,"CH₄",s.gas[3],1000,210,59,true,Stores.GAS);
        reading(p,g,tr("water"),s.fluid[0],500,210,93,true,Stores.LIQUID);
        p.icon(g,"nucleo",1,150,76);
        center(p,g,m.work>0?progress(m):time(cycle.ticks()),107,61,101,soft);
        center(p,g,tr("heat",m.heat),108,101,100,m.heat>88?alert:ink);
        if(p.over(108,98,99,14))p.tip=tr("heat_tip");
        String frame=Frames.check(m,"nucleo",null);
        String status,hint;
        boolean ready=false;
        if(!frame.isEmpty()){
            status=tr("structure");
            int end=frame.indexOf(" · ");
            String key=end<7?"":frame.substring(7,end);
            hint=Orbital.items.containsKey(key)?tr("check_part",p.recipeName(key))+frame.substring(end):frame;
        }else if(m.heat>88){
            status=tr("cooling");hint=tr("cooled");
        }else if(s.gas[3]>Stores.GAS-1000||s.fluid[0]>Stores.LIQUID-500){
            boolean fuel=s.gas[3]>Stores.GAS-1000;
            status=fuel?tr("extract_methane"):tr("extract_water");
            hint=fuel?tr("gas_pull"):tr("water_pull");
        }else if(m.work==0&&(s.gas[1]<2000||s.gas[2]<1000)){
            boolean h=s.gas[1]<2000;
            status=tr("gas_missing",number(h?2000-s.gas[1]:1000-s.gas[2]),tr(h?"hydrogen":"carbon"));
            hint=h?tr("electrolysis"):tr("oxidize");
        }else if(s.fe<cycle.rate()){
            status=tr("no_power");hint=tr("cable");
        }else if(m.paused){
            status=tr("reactor_paused");hint=tr("resume_cycle");
        }else if(m.work>0&&!m.live){
            status=p.status();hint=tr("inputs_reserved");
        }else{
            ready=true;
            status=m.work>0?tr("gases_reserved"):tr("reactor_ready");
            hint=tr("condense");
        }
        p.panel(g,8,130,301,47);
        p.word(g,status,14,136,289,ready?cyan:amber);
        p.word(g,hint,14,149,289,white);
        p.word(g,tr("cycle_detail",cycle.detail()),14,162,289,muted);
        p.button(g,tr("view_structure"),8,184,133,17,!frame.isEmpty(),()->p.selectTab(2));
        p.word(g,tr("tubes"),9,207,300,soft);
    }

    private static void reading(PanelScreen p,GuiGraphics g,String label,int amount,int n,int x,int y,boolean out,int capacity){
        boolean ready=out?capacity-amount>=n:p.m.work>0||amount>=n;
        p.word(g,label+" "+number(amount),x,y+3,79,ink);
        p.word(g,(out?"+":"−")+number(n)+" mB",x,y+16,79,ready?ok:alert);
        if(p.over(x,y,79,29)){
            int cycles=(out?capacity-amount:amount)/n;
            p.tip=label+" · "+number(amount)+" / "+number(capacity)+" mB\n"+
                tr(out?"produce":"consume",number(n))+"\n"+
                (cycles==1?tr(out?"room_one":"stock_one"):tr(out?"room_many":"stock_many",number(cycles)))+
                (!out&&p.m.work>0?"\n"+tr("cycle_reserved"):"");
        }
    }
}
