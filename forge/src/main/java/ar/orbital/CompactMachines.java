package ar.orbital;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import mekanism.api.chemical.ChemicalTankBuilder;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.GuiUpArrow;
import mekanism.client.gui.element.bar.GuiBar;
import mekanism.client.gui.element.bar.GuiDynamicHorizontalRateBar;
import mekanism.client.gui.element.button.MekanismButton;
import mekanism.client.gui.element.gauge.*;
import mekanism.client.gui.element.progress.*;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import static ar.orbital.PanelScreen.*;

/** El menú gestiona las ranuras reales y las pestañas. Los mandos solo envían acciones al servidor. */
final class CompactMachines {
    private static final int HYDROGEN=2000, CARBON=1000, METHANE=1000, WATER=500;
    private static final int LIMIT=88, HOT=0xff962913;

    private static Component message(String key,Object... args){
        return Component.translatable("mekorbital.process."+key,args);
    }
    private static String tr(String key,Object... args){return message(key,args).getString();}

    static void init(PanelScreen p){
        var m=p.m;
        var jobs=Plans.jobs(m.kind());
        int last=jobs.indexOf(Plans.get(m.kind(),m.recipe));
        if(last>=0)p.index=last;
        IProgressInfoHandler progress=()->m.work>0?Math.min(1,m.progress/(double)m.work):0;
        switch(m.kind()){
            case "nucleo"->{
                // Dos entradas laterales, dos salidas al centro. La barra inferior mide calor.
                gas(p,1,6,HYDROGEN,"hydrogen_in");
                gas(p,2,144,CARBON,"carbon_in");
                gas(p,3,64,METHANE,"methane_out");
                water(p,86,23,GaugeType.SMALL_MED,WATER);
                p.widget(new GuiProgress(progress,ProgressType.SMALL_RIGHT,p,30,37));
                p.widget(new GuiProgress(progress,ProgressType.SMALL_LEFT,p,110,37));
                p.widget(new GuiDynamicHorizontalRateBar(p,new GuiBar.IBarInfoHandler(){
                    public double getLevel(){return Math.min(1,m.heat/100d);}
                    public Component getTooltip(){return message(m.heat>LIMIT?"heat_cooling":"heat_limit",m.heat);}
                },124,73,44));
                controls(p,26,52,36,106,36);
            }
            case "compactador"->{
                p.widget(new GuiUpArrow(p,68,38));
                p.widget(new GuiProgress(progress,ProgressType.BAR,p,86,38));
                // Placa y fibra comparten materia prima. Se elige el producto, sin cambiar los insumos.
                for(int i=0;i<jobs.size();i++)productButton(p,jobs.get(i),i);
                controls(p,87,54,41,130,28);
            }
            case "fundidor_hielo"->{
                int amount=jobs.get(0).count();
                water(p,6,13,GaugeType.STANDARD,amount);
                p.widget(new GuiProgress(progress,ProgressType.FLAME,p,28,36));
                p.widget(new GuiInnerScreen(p,68,18,90,32,()->List.of(
                    message("water").copy().append(" · "+number(m.store.fluid[0])+" mB"),
                    m.work==0?message("water_cycle",amount):
                    m.paused?message("paused"):m.live?message("remaining",time(m.work-m.progress)):
                    Component.literal(status(p,selected(p)))
                )).defaultFormat());
                controls(p,81,54,41,124,34);
            }
        }
    }

    // Los tanques de visualización reflejan los depósitos sincronizados y no aceptan cuentagotas.
    private static void gas(PanelScreen p,int index,int x,int amount,String label){
        var s=p.m.store;
        var tank=ChemicalTankBuilder.GAS.create(Stores.GAS,null);
        var gauge=new GuiGasGauge(()->{
            if(tank.getStored()!=s.gas[index])tank.setStack(s.gases.getChemicalInTank(index));
            return tank;
        },List::of,GaugeType.SMALL_MED.with(index==3?GaugeInfo.ORANGE:GaugeInfo.BLUE),p,x,23){
            @Override public void onClick(double x,double y,int button){}
            // Con 128 000 mB de capacidad, el primer lote ocuparía menos de medio píxel.
            @Override public int getScaledLevel(){return Math.max(s.gas[index]>0?1:0,super.getScaledLevel());}
            @Override public List<Component> getTooltipText(){
                return reading(p.m,s.gas[index],Stores.GAS,amount,index==3,
                    index==1?"electrolysis":index==2?"oxidize":"gas_pull");
            }
        };
        gauge.setLabel(message(label));
        if(index==3)gauge.warning(WarningType.NO_SPACE_IN_OUTPUT,()->s.gas[3]>Stores.GAS-amount);
        p.widget(gauge);
    }

    private static void water(PanelScreen p,int x,int y,GaugeType type,int amount){
        var s=p.m.store;
        var tank=BasicFluidTank.create(Stores.LIQUID,null);
        var gauge=new GuiFluidGauge(()->{
            if(tank.getFluidAmount()!=s.fluid[0])tank.setStack(s.liquids.getFluidInTank(0));
            return tank;
        },List::of,type.with(GaugeInfo.AQUA),p,x,y){
            @Override public void onClick(double x,double y,int button){}
            @Override public int getScaledLevel(){return Math.max(s.fluid[0]>0?1:0,super.getScaledLevel());}
            @Override public List<Component> getTooltipText(){
                return reading(p.m,s.fluid[0],Stores.LIQUID,amount,true,"water_pull");
            }
        };
        gauge.setLabel(message("water_out"));
        gauge.warning(WarningType.NO_SPACE_IN_OUTPUT,()->s.fluid[0]>Stores.LIQUID-amount);
        p.widget(gauge);
    }

    private static List<Component> reading(Machine m,int value,int capacity,int amount,boolean output,String hint){
        int cycles=(output?capacity-value:value)/amount;
        var lines=new ArrayList<Component>();
        lines.add(Component.literal(number(value)+" / "+number(capacity)+" mB"));
        lines.add(message(output?"produce":"consume",number(amount)));
        lines.add(message((output?"room_":"stock_")+(cycles==1?"one":"many"),number(cycles)));
        if(!output&&m.work>0)lines.add(message("cycle_reserved"));
        lines.add(message(hint));
        return lines;
    }

    private static Plans.Job selected(PanelScreen p){
        var m=p.m;
        var jobs=Plans.jobs(m.kind());
        // El servidor repite la última receta iniciada. También puede haberla elegido otro jugador.
        if(m.work>0||m.loop){
            var running=Plans.get(m.kind(),m.recipe);
            if(running!=null)return running;
        }
        return jobs.get(p.index>=0&&p.index<jobs.size()?p.index:0);
    }

    private static void productButton(PanelScreen p,Plans.Job job,int i){
        int x=9+22*(i%2),y=21+22*(i/2);
        var stack=new ItemStack(Orbital.item(job.id()),job.count());
        p.widget(new MekanismButton(p,x,y,20,20,Component.empty(),()->{
            if(!locked(p.m))p.index=i;
        },null,null){
            @Override public void drawBackground(GuiGraphics g,int mx,int my,float partial){
                boolean chosen=selected(p)==job;
                active=chosen||!locked(p.m);
                setButtonBackground(chosen?ButtonBackground.DIGITAL:ButtonBackground.DEFAULT);
                if(chosen)g.fill(x,y,x+20,y+20,deep);
                super.drawBackground(g,mx,my,partial);
                g.renderItem(stack,x+2,y+2);
                g.renderItemDecorations(getFont(),stack,x+2,y+2);
            }
        });
    }

    private static boolean locked(Machine m){
        return m.work>0||m.loop&&Plans.get(m.kind(),m.recipe)!=null;
    }

    private static void controls(PanelScreen p,int startX,int y,int startW,int autoX,int autoW){
        var m=p.m;
        command(p,startX,y,startW,()->message(m.paused?"resume":m.work>0?"pause":"start"),()->m.paused,
            ()->p.send(m.work>0||m.paused?"pause":"make/"+selected(p).id()),
            ()->cycleTip(p,selected(p)));
        command(p,autoX,y,autoW,()->Component.literal("Auto"),()->m.loop,()->p.send("loop"),()->autoTip(p));
    }

    private static void command(PanelScreen p,int x,int y,int w,Supplier<Component> label,BooleanSupplier lit,
                                Runnable action,Supplier<String> hint){
        p.widget(new MekanismButton(p,x,y,w,14,Component.empty(),action,null,null){
            @Override public void drawBackground(GuiGraphics g,int mx,int my,float partial){
                boolean on=lit.getAsBoolean();
                setButtonBackground(on?ButtonBackground.DIGITAL:ButtonBackground.DEFAULT);
                if(on)g.fill(x,y,x+w,y+14,deep);
                setMessage(on?label.get().copy().withStyle(s->s.withColor(cyan&0xffffff)):label.get());
                super.drawBackground(g,mx,my,partial);
            }
            @Override public void renderToolTip(GuiGraphics g,int mx,int my){p.tip=hint.get();}
        });
    }

    private static String product(PanelScreen p,Plans.Job j){
        return switch(j.mode()){
            case "reactor"->tr("reactor");
            case "fundidor"->tr("water_cycle",j.count());
            default->j.count()+" × "+p.recipeName(j.id());
        };
    }

    private static String autoTip(PanelScreen p){
        var m=p.m;
        var j=Plans.get(m.kind(),m.recipe);
        String text="Auto · "+CommonComponents.optionStatus(m.loop).getString()+"\n"+tr("auto_tip");
        if(j==null)return text+"\n"+tr("auto_first");
        int batches=j.mode().equals("reactor")?Math.min(m.store.gas[1]/HYDROGEN,m.store.gas[2]/CARBON):
            j.needs().entrySet().stream().mapToInt(e->m.store.count(e.getKey())/e.getValue()).min().orElse(0);
        int cost=m.upgrades.cost(j);
        long available=Math.max(0L,m.store.fe-(long)cost*Math.max(0,m.work-m.progress));
        long batch=(long)cost*m.upgrades.ticks(j);
        return text+"\n"+tr("auto_inputs",product(p,j),number(batches))+
            (batch>0?"\n"+tr("auto_energy",number(available/batch)):"");
    }

    private static String status(PanelScreen p,Plans.Job j){
        var m=p.m;
        var s=m.store;
        if(m.paused)return tr("paused");
        if(m.blocked())return tr("paused")+" · Redstone";
        if(j.mode().equals("reactor")){
            String frame=Frames.check(m,"nucleo",null);
            if(!frame.isEmpty())return tr("structure")+"\n"+frame;
            if(m.heat>LIMIT)return tr("cooling");
            if(s.gas[3]>Stores.GAS-METHANE)return tr("extract_methane");
            if(s.fluid[0]>Stores.LIQUID-WATER)return tr("extract_water");
            if(m.work==0){
                if(s.gas[1]<HYDROGEN)return tr("gas_missing",number(HYDROGEN-s.gas[1]),tr("hydrogen"));
                if(s.gas[2]<CARBON)return tr("gas_missing",number(CARBON-s.gas[2]),tr("carbon"));
            }
        }else{
            if(j.mode().equals("fundidor")){
                if(s.fluid[0]>Stores.LIQUID-j.count())return tr("extract_water");
            }else if(!s.insert(new ItemStack(Orbital.item(j.id()),j.count()),true))return tr("clear_output");
            if(m.work==0&&!s.missing(j.needs()).isEmpty())return tr("ingredients");
        }
        if(s.fe<m.upgrades.cost(j)&&!m.live){
            if(j.mode().equals("compactador")&&m.getLevel().dimension()==Orbital.MOON)
                return tr("grid_power")+"\n"+tr("grid_reserve",energy(120000));
            return tr("no_power");
        }
        return m.work==0?tr("ready"):m.live?tr("reserved"):p.status();
    }

    private static String cycleTip(PanelScreen p,Plans.Job j){
        var m=p.m;
        boolean running=m.work>0&&j.id().equals(m.recipe);
        int ticks=running?m.work:m.upgrades.ticks(j),cost=m.upgrades.cost(j);
        String text=product(p,j);
        for(var e:j.needs().entrySet()){
            int have=m.store.count(e.getKey());
            text+="\n"+e.getValue()+" × "+Orbital.item(e.getKey()).getDescription().getString();
            if(!running&&have<e.getValue())text+=" · "+tr(have+1==e.getValue()?"missing_one":"missing_many",e.getValue()-have);
        }
        text+="\n"+tr("cycle_detail",time(ticks)+" · "+energy(cost)+"/t · "+energy((long)cost*ticks));
        if(running){
            int left=Math.max(0,ticks-m.progress);
            text+="\n"+(100*m.progress/ticks)+" % · "+tr("pending_power",tr("remaining",time(left)),energy((long)cost*left));
            text+="\n"+tr(m.paused?"continue":"keep");
        }
        if(m.work>0&&!running)return text+"\n"+tr("preview")+" · "+product(p,selected(p));
        return text+"\n"+status(p,j);
    }

    // El compactador admite las dos entradas en cualquier orden. Si ya se cargó una pieza,
    // la pista de la ranura libre debe indicar la que falta, incluso si se invirtió el orden.
    private static void inputTip(PanelScreen p,Plans.Job job,int slot){
        if(!p.over(63,16+36*slot,18,18)||p.getMenu().getSlot(slot).hasItem())return;
        var parts=job.needs().entrySet().iterator();
        var part=parts.next();
        if(parts.hasNext()){
            var other=p.getMenu().getSlot(1-slot).getItem();
            if(other.isEmpty()?slot==1:other.is(Orbital.item(part.getKey())))part=parts.next();
        }
        String key=part.getKey();
        p.tip=tr("ingredient",Orbital.item(key).getDescription().getString(),part.getValue())+p.sourceHint(key);
    }

    static void draw(PanelScreen p,GuiGraphics g){
        var m=p.m;
        String title=m.getDisplayName().getString();
        p.word(g,title,Math.max(6,(176-p.getFont().width(title))/2),5,164,ink);
        p.word(g,Component.translatable("container.inventory").getString(),8,73,62,ink);
        switch(m.kind()){
            case "nucleo"->{
                var s=m.store;
                formula(p,g,"H₂",6,m.work==0&&s.gas[1]<HYDROGEN);
                formula(p,g,"CO₂",144,m.work==0&&s.gas[2]<CARBON);
                formula(p,g,"CH₄",64,s.gas[3]>Stores.GAS-METHANE);
                formula(p,g,"H₂O",86,s.fluid[0]>Stores.LIQUID-WATER);
                String heat=tr("heat",m.heat);
                if(p.getFont().width(heat)>52)heat=m.heat+"/100";
                p.word(g,heat,120-p.getFont().width(heat),73,52,m.heat>LIMIT?HOT:ink);
                if(p.over(70,72,53,10))p.tip=tr("heat_tip");
                if(p.over(30,37,28,8)||p.over(110,37,28,8))p.tip=cycleTip(p,selected(p));
            }
            case "compactador"->{
                var jobs=Plans.jobs(m.kind());
                var current=selected(p);
                if(m.work>0)p.index=jobs.indexOf(current);
                for(int i=0;i<jobs.size();i++){
                    if(!p.over(9+22*(i%2),21+22*(i/2),20,20))continue;
                    p.tip=cycleTip(p,jobs.get(i));
                    if(m.loop&&current!=jobs.get(i)&&locked(m))
                        p.tip+="\n"+tr("choose")+" · Auto → "+CommonComponents.OPTION_OFF.getString();
                }
                if(p.over(86,38,25,9))p.tip=cycleTip(p,current);
                if(p.over(115,34,18,18)&&!p.getMenu().getSlot(27).hasItem())p.tip=tr("output")+" · "+product(p,current);
                inputTip(p,current,0);
                inputTip(p,current,1);
            }
            case "fundidor_hielo"->{
                if(p.over(45,34,18,18)&&!p.getMenu().getSlot(0).hasItem())
                    p.tip=tr("icy_regolith")+"\n"+tr("find")+" "+tr("beneath")+" "+tr("shadow");
                if(p.over(28,36,13,13)||p.over(68,18,90,32))p.tip=cycleTip(p,selected(p))+"\n"+tr("water_pull");
            }
        }
    }

    private static void formula(PanelScreen p,GuiGraphics g,String label,int x,boolean warning){
        p.word(g,label,x+(18-p.getFont().width(label))/2,14,22,warning?HOT:ink);
    }
}
