package ar.orbital;

import mekanism.client.gui.element.button.MekanismButton;
import mekanism.client.gui.element.scroll.GuiScrollBar;
import mekanism.client.gui.element.slot.SlotType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import ar.orbital.FlightDiagram.Stack;
import static ar.orbital.PanelScreen.*;
import static ar.orbital.BoosterView.tr;

/** Panel del pórtico. Toda autorización y el cobro se mantienen en el servidor. */
final class FlightView {
    private static final int AMBER = 0xffffbd78, GREEN = 0xff3bfb98, DIM = 0xffafc4bc;
    private static final int TRACK = 0xff354841, ORANGE = 0xffad5022;
    private static final int[] FLIGHT_TICKS = {0,60,540,1300,1800,3000};
    // DirectFlight deja la plataforma en espera a los 1799 ticks. Sólo una orden
    // desde la Luna pone en marcha el reloj de regreso, independiente de la estadía.
    private static final int[] EMBARK_TICKS = {0,60,200,240,460,600};
    private static final int[] OUTBOUND_TICKS = {0,60,StarshipFlight.EARTH_END,StarshipFlight.SPLIT,StarshipFlight.IGNITION,StarshipFlight.END};
    private static final int[] CARGO_TICKS = {0,60,StarshipFlight.EARTH_END,StarshipFlight.SPLIT,StarshipFlight.END,3000};
    private static final int[] RETURN_TICKS = {0,400,520,1200};
    // La vista se dibuja de nuevo por fotograma. El pedido y el hito pertenecen a este menú.
    private static final Map<Panel,Tracker> TRACKERS = new WeakHashMap<>();
    private static final class Tracker {
        String selection="", job="", phase="", next="";
        long requestedAt=Long.MIN_VALUE;
        int boundary, duration;
    }
    private final Tracker tracker;
    private final PanelScreen p;
    private final Machine m;
    private final GuiGraphics g;
    private final boolean compact;

    private FlightView(PanelScreen p, GuiGraphics g) {
        this.p = p;
        this.m = p.m;
        this.g = g;
        tracker=TRACKERS.computeIfAbsent(p.getMenu(),menu->new Tracker());
        compact = m.state.getBoolean("compact");
    }

    static void init(PanelScreen p) {
        for (int i=0; i<5; i++) p.widget(new Choice(p,i));
        p.widget(new Scroll(p));
        p.control(132,62,16,15);
        p.control(132,150,16,15);
        p.control(8,197,140,20);
        p.control(8,197,67,20);
        p.control(78,197,70,20);
        p.control(156,197,154,20);
    }

    // El panel oculta sus widgets al cambiar de vista. Cada fila conserva su botón real
    // de Mekanism y el mismo punto de clic aunque cambien el filtro o la página.
    private static final class Choice extends MekanismButton {
        final int offset;
        Choice(PanelScreen p,int offset) {
            super(p,8,62+21*offset,121,19,Component.empty(),()->p.index=p.scroll+offset,null);
            this.offset=offset;
            setButtonBackground(ButtonBackground.NONE);
        }
        // La lista dibuja texto e iconos juntos sobre el mismo visor.
        @Override public void renderForeground(GuiGraphics g,int x,int y) {}
    }

    private static final class Scroll extends GuiScrollBar {
        private final PanelScreen panel;
        Scroll(PanelScreen p) {
            super(p,133,79,69,()->p.rows().size(),()->5);
            panel=p;
        }
        void show(int count) {
            visible=count>5;
            scroll=visible?(double)panel.scroll/(count-5):0;
        }
        @Override public void onClick(double x,double y,int button) {
            super.onClick(x,y,button);
            int top=getGuiTop()+barY+getScroll();
            if (y<top) panel.move(-5);
            else if (y>top+barHeight) panel.move(5);
        }
        @Override public void onDrag(double x,double y,double dx,double dy) {
            super.onDrag(x,y,dx,dy);
            if (visible) panel.move(getCurrentSelection()-panel.scroll);
        }
    }

    static void draw(PanelScreen p, GuiGraphics g) {
        new FlightView(p,g).draw();
    }

    static void tabs(PanelScreen p, GuiGraphics g) {
        Machine m=p.m;
        if (m.state.getBoolean("compact")) {
            p.panel(g,8,26,301,15);
            p.word(g,tr("mission_tab"),13,30,92,cyan);
            p.word(g,tr("demo_title"),110,30,194,white);
            return;
        }
        String shop=tr("workshop_tab");
        String flight=tr("mission_tab");
        if (m.work>0) shop+=" · "+(100L*m.progress/m.work)+" %";
        if (m.countdown>0) flight+=" · T- "+clock(m.countdown);
        else if (m.flight>0) flight+=" · T+ "+clock(m.flight-m.flight%20);
        p.button(g,shop,8,26,98,15,p.tab==0,()->p.selectTab(0));
        p.button(g,flight,110,26,98,15,p.tab==1,()->p.selectTab(1));
        p.button(g,tr("construction"),212,26,97,15,p.tab==2,()->p.selectTab(2));
        if (p.over(8,26,98,15)) p.tip=tr("workshop_tab")+" · "+tr("vehicle")+"\n"+tr("choose_step").replaceFirst("^\\d+\\s+","");
        if (p.over(110,26,98,15)) p.tip=tr("mission")+" · "+tr("count")+"\n"+tr("supplies_step").replaceFirst("^\\d+\\s+","");
        if (p.over(212,26,97,15)) p.tip=tr("construction")+" · "+tr("tower_setup")+"\n"+tr("line");
    }

    private void draw() {
        if (m.countdown<=0 && (p.tab!=1 || m.flight>0 || m.vehicle.isEmpty() || m.state.getBoolean("away"))) tracker.selection="";
        if (m.state.getBoolean("away") && m.flight<1800) { away(); return; }
        if (m.countdown>0 || m.flight>0) { telemetry(); return; }
        if (m.work>0) { workshop(BoosterShop.job(m,Plans.current("controlador",m.recipe,m.work)),true); return; }
        if (m.service>0 || compact && m.vehicle.isEmpty()) { turnaround(); return; }
        if ((m.vehicle.isEmpty() && p.tab!=0) || (!m.vehicle.isEmpty() && p.tab==0)) { nextStep(); return; }
        List<String> entries = p.rows();
        if (entries.isEmpty()) { nextStep(); return; }
        if (p.index<0 || p.index>=entries.size()) p.index=p.scroll=0;
        p.scroll=Math.max(0,Math.min(p.scroll,entries.size()-5));
        p.scroll=Math.max(0,Math.min(p.index,Math.max(p.scroll,p.index-4)));
        choices(entries);
        String key=entries.get(p.index);
        if (p.tab==0) {
            if (entries.size()<=3) {
                int y=65+21*entries.size();
                panel(8,y,140,165-y);
                diagram(key,(y+165)/2,Stack.JOINED);
                if (p.over(8,y,140,165-y)) p.tip=vehicle(key)+"\n"+explain(key);
            }
            workshop(BoosterShop.job(m,Plans.get("controlador",key)),false);
        }
        else mission(key,entries.size());
    }

    private void choices(List<String> entries) {
        String count=(p.index+1)+" / "+entries.size();
        int countX=147-p.getFont().width(count);
        text(p.tab==0?tr("vehicle"):tr("mission"),8,48,countX-12,ink);
        text(count,countX,48,147-countX,soft);
        p.scrollZone(8,62,140,103);
        int width=entries.size()>5?121:140;
        panel(8,60,width,Math.min(5,entries.size())*21+2);
        for (var widget:p.children()) {
            if (widget instanceof Scroll scroll) scroll.show(entries.size());
            if (!(widget instanceof Choice choice)) continue;
            int row=choice.offset+p.scroll, y=62+21*choice.offset;
            choice.visible=row<entries.size();
            if (!choice.visible) continue;
            choice.setWidth(width);
            String key=entries.get(row);
            String name=p.tab==0?vehicle(key):missionName(key);
            String caption=switch(key) {
                case "iss_radio" -> "ISS · Radio";
                case "pulso_ficticio" -> tr("pulse");
                default -> name;
            };
            String icon=switch (key) {
                case "luna" -> "muestra";
                case "crew" -> "casco_cabina";
                case "robot" -> "rv01";
                case "reapilar" -> "kit_retorno";
                default -> p.tab!=0?key:Launch.dragon(key)?"casco_cabina":Launch.light(key)?"cofia":"motor";
            };
            boolean selected=row==p.index, hover=p.over(8,y,width,19);
            if (!choice.getMessage().getString().equals(name)) choice.setMessage(Component.literal(name));
            if (selected||hover) p.rect(g,10,y,width-4,19,selected?0xff173d31:0xff2e3937);
            if (selected) p.rect(g,10,y,2,19,GREEN);
            p.icon(g,icon,1,14,y+1);
            text(caption,33,y+6,width-29,selected?cyan:white);
            if (hover) {
                if (p.tab==0) {
                    var job=BoosterShop.job(m,Plans.get("controlador",key));
                    if (job!=null) p.tip=name+"\n"+time(job.ticks())+" · "+energy(job.cost())+"/t\n"+explain(key);
                } else if (key.equals("luna")) p.tip=boarding();
                else p.tip=name+(Book.cargo.contains(key)?tr("payload",Book.units(key)):"")+"\n"+route(key);
            }
        }
        if (p.scroll>0) p.button(g,"▲",132,62,16,15,false,()->p.move(-5));
        if (p.scroll+5<entries.size()) p.button(g,"▼",132,150,16,15,false,()->p.move(5));
        if (entries.size()>5 && p.over(132,62,16,103)) p.tip=tr("list");
    }

    private void workshop(Plans.Job job, boolean running) {
        if (job==null) { nextStep(); return; }
        int ready=0, i=0;
        String first="";
        for (var entry:job.needs().entrySet()) {
            String key=entry.getKey();
            int need=entry.getValue(), have=m.store.count(key);
            boolean paid=running || have>=need;
            if (paid) ready++;
            else if (first.isEmpty()) first=tr("parts_short",need-have,item(key));
            int x=158+21*(i%7), y=61+21*(i/7);
            SlotType slot=SlotType.NORMAL;
            g.blit(slot.getTexture(),p.getGuiLeft()+x+1,p.getGuiTop()+y,0,0,18,18,slot.getWidth(),slot.getHeight());
            if (p.over(x,y,20,20)) p.rect(g,x+2,y+1,16,16,0x66ffffff);
            p.icon(g,key,need,x+2,y+1);
            p.rect(g,x+1,y+18,18,2,paid?sea:ORANGE);
            if (p.over(x,y,20,20)) p.tip=item(key)+" × "+number(need)+"\n"+
                    (running?tr("reserved"):tr("stock",number(have),number(need))+(paid?"":" · "+tr("lacking",number(need-have))))+
                    "\n"+source(key);
            i++;
        }
        text(i==0?tr("stages"):tr("materials").strip(),157,48,i==0?151:102,ink);
        if (i>0) {
            String count=ready+" / "+i;
            text(count,308-p.getFont().width(count),48,51,ready==i?ink:ORANGE);
        }
        if (i==0) {
            panel(156,61,154,44);
            text(tr("both"),162,69,141,cyan);
            text(tr("no_parts"),162,84,141,white);
        }
        panel(156,147,154,46);
        if (running) {
            assembly(job);
            storage();
            pause();
        } else {
            text(first.isEmpty()?tr("complete"):first,161,152,145,first.isEmpty()?cyan:AMBER);
            text(time(job.ticks())+" · "+energy(job.cost())+"/t",161,166,145,white);
            text(tr("total_power",energy((long)job.ticks()*job.cost())),161,179,145,DIM);
            if (p.over(156,164,154,29)) p.tip=tr("consumption",number(job.ticks()));
            String guide=job.mode().equals("linea")?tr("line"):tr("tower_setup");
            String note=m.status.equals("En espera")||m.status.equals("Etapa disponible")||m.status.equals("Etapas disponibles")?guide:p.status();
            if (Launch.dragon(job.id()) && m.state.contains("iss") && m.state.getInt("iss")<7)
                note=tr("finish_iss")+m.state.getInt("iss")+"/7";
            boolean fresh=note.equals(guide)||note.startsWith("Starship lista")||note.equals("Insumos listos");
            if (job.id().equals("reapilar")&&BoosterRecovery.caught(m))
                status(BoosterView.service(m),BoosterView.budget(BoosterView.delta(job)));
            else if (job.id().equals("reposicion_a")) status(fresh?tr("couple"):note,tr("luna"));
            else if (job.mode().equals("portico")) status(fresh?tr("with_stage"):note,tr("luna"));
            else if (Launch.dragon(job.id())) status(fresh?tr("crewed"):note,tr("iss"));
            else if (Launch.light(job.id())) status(fresh?tr("unmanned"):note,tr("orbit"));
            else status(fresh?tr("inspect"):note,recovery(job.id()));
            if (p.over(8,167,140,27)) p.tip=explain(job.id())+"\n"+tr("construction")+" → "+guide+(fresh?"":"\n"+note);
            if(job.id().equals("reapilar")&&BoosterRecovery.caught(m))
                serviceSummary(job);
            if (!first.isEmpty()) secondary(tr("contribute"),()->p.preview(job),MaterialView.HINT);
            else if (i>0) secondary(tr("check_parts"),p::openStorage,tr("check_hint"));
            primary(tr("begin"),first.isEmpty(),()->p.send("make/"+job.id()),explain(job.id())+"\n"+tr("construction")+" → "+guide);
        }
    }

    private void serviceSummary(Plans.Job job){
        int y=61+21*((job.needs().size()+6)/7);
        if(y>124)return;
        panel(156,y,154,145-y);
        text(BoosterView.record(m),161,y+6,144,cyan);
        if(y<=103)text(tr("parts",BoosterView.count(job),
            BoosterView.count(Plans.get("controlador","reposicion_a"))),161,y+21,144,white);
        if(p.over(156,y,154,145-y))p.tip=BoosterView.forecast(m);
    }

    private static String phaseLabel(String phase){
        // El servidor usa estos nombres para detectar el cambio de etapa.
        if(phase.startsWith("Anillo "))return tr("ring",phase.substring(7));
        return switch(phase){
            case "Presentación" -> tr("alignment");
            case "Soldadura" -> tr("welding");
            case "Equipos" -> tr("systems");
            case "Carga y cierre" -> tr("closure");
            case "Apilado" -> tr("stack");
            case "Inspección" -> tr("inspect_parts");
            case "Traslado a la cuna" -> tr("cradle");
            case "Base" -> tr("base");
            case "Motores y rejillas" -> tr("engines");
            case "Adaptador" -> tr("adapter");
            case "Bodega y nariz" -> tr("body");
            case "Escudo" -> tr("shield");
            case "Lista para carga" -> tr("ready");
            default -> phase;
        };
    }

    private void assembly(Plans.Job job) {
        String phase=Launch.phase(m);
        // Las fases de un plano son contiguas y únicas (incluido el número del anillo).
        // Usar el calendario del servidor también contempla el reapilado y las reposiciones.
        if (!tracker.job.equals(m.recipe) || !tracker.phase.equals(phase) || tracker.duration!=m.work) {
            int lo=m.progress+1, hi=m.work;
            while (lo<hi) {
                int mid=lo+(hi-lo)/2;
                if (Launch.phase(m.recipe,Launch.normalized(m,mid)).equals(phase)) lo=mid+1;
                else hi=mid;
            }
            tracker.phase=phase;
            tracker.job=m.recipe;
            tracker.duration=m.work;
            tracker.boundary=lo;
            tracker.next=lo>=m.work?"Lista para carga":Launch.phase(m.recipe,Launch.normalized(m,lo));
        }
        int remaining=Math.max(0,m.work-m.progress);
        int until=tracker.boundary-m.progress;
        text(m.live?tr("montage"):tr("on_hold"),8,48,140,ink);
        panel(8,62,140,103);
        text(vehicle(m.recipe),13,68,130,white);
        diagram(m.recipe,90,Stack.JOINED);
        int completed=(int)(130L*m.progress/m.work);
        p.rect(g,13+completed,81,130-completed,19,0xb0111e1c);
        bar(13,101,130,5,m.progress,m.work,m.live?GREEN:AMBER);
        text(phaseLabel(phase),13,110,130,m.live?cyan:AMBER);
        text(tr("percent",100L*m.progress/m.work,clock(remaining)),13,122,130,white);
        text(tr("next_event")+clock(until),13,136,130,DIM);
        text(phaseLabel(tracker.next),13,148,130,cyan);
        if (p.over(8,81,140,27)) p.tip=phaseLabel(phase)+"\n"+time(m.progress)+" / "+time(m.work);
        if (p.over(8,134,140,29)) p.tip=phaseLabel(tracker.next)+"\n"+tr("assembly_eta",number(until));
        int cost=job.cost();
        int reserve=cost>0?m.store.fe/cost:remaining;
        boolean enough=reserve>=remaining;
        String duration=reserve>0 && reserve<20?"<1 s":clock(reserve-reserve%20);
        text(tr("duration"),161,152,103,white);
        text(duration,305-p.getFont().width(duration),152,42,enough?cyan:AMBER);
        text(energy(cost)+"/t · "+(enough?tr("enough_power"):tr("needs_supply")),161,166,144,enough?cyan:AMBER);
        bar(161,181,144,5,reserve,remaining,enough?GREEN:AMBER);
        if (p.over(156,147,154,46)) p.tip=tr("stored_power",energy(m.store.fe),energy(cost),number(reserve),energy((long)remaining*cost))+"\n"+
                (enough?tr("enough"):tr("more_power",energy((long)remaining*cost-m.store.fe)));
        status(m.live?tr("parts_held"):p.status(),m.live?job.id().equals("reposicion_a")?tr("couple"):tr("then_mission"):tr("saved_progress"));
    }

    private void requestCheck(String key) {
        var mc=Minecraft.getInstance();
        // Las vistas previas de la filmación no son menús abiertos en el servidor.
        if (mc.screen!=p || mc.player==null || mc.player.containerMenu!=p.getMenu() || mc.level==null) return;
        long now=mc.level.getGameTime();
        if (now==tracker.requestedAt) return;
        if (tracker.selection.equals(key) && now>=tracker.requestedAt && now-tracker.requestedAt<20) return;
        if (!tracker.selection.equals(key)) p.getMenu().checked="";
        tracker.selection=key;
        tracker.requestedAt=now;
        p.send("check/"+key);
    }

    private void mission(String key,int options) {
        requestCheck(key);
        boolean light=Launch.light(m.vehicle);
        boolean lunar=key.equals("luna");
        int extra=key.equals("cisterna")?Math.max(0,Math.min(16000,96000-m.state.getInt("ch4"))):0;
        int fuel=Launch.fuelMB(m,key);
        int reserve=Math.max(0,fuel-Launch.fuel(m,key)*1000);
        boolean tanker=key.equals("cisterna");
        int oxygen=switch(key) { case "crew","luna" -> 6000; case "iss_reciclaje" -> 12000; default -> 0; };
        Map<String,Integer> cargo=Launch.manifest(m,key,m.state);
        boolean loaded=manifest(key,cargo);
        panel(156,85,154,108);
        MaterialView.oxygenLink(p,g);
        int missing=0;
        if (!meter(102,tr("water"),tr("pad_water"),m.store.fluid[0],4000,"mB")) missing++;
        if (!meter(120,"LOX",tanker?tr("tanker_lox"):tr("liquid"),m.store.fluid[1],fuel+extra,"mB")) missing++;
        if (!meter(138,light?"F9":"CH₄",light?tr("aviation"):tr("methane"),m.store.fluid[light?3:2],fuel,"mB")) missing++;
        if (tanker) {
            if (!meter(156,"CH₄",tr("methane_tanker"),m.store.fluid[2],extra,"mB")) missing++;
        } else if (!meter(156,"O₂ gas",tr("breath"),m.store.gas[0],oxygen,"mB")) missing++;
        if (!meter(174,energyUnit(),tr("power"),m.store.fe,60000,energyUnit())) missing++;
        if(overMeter(120)||!tanker&&overMeter(156))p.tip+="\n"+BoosterView.oxygen(oxygen);
        if(reserve>0&&(overMeter(120)||overMeter(138)))p.tip+="\n"+BoosterView.reserve(reserve);
        // El encendido paga 60 kFE. La captura puede alimentarse después por red.
        boolean caution=BoosterRecovery.armed(m)&&m.store.fe<60000+BoosterConfig.captureFE();
        if(BoosterRecovery.armed(m)&&overMeter(174)){
            p.tip+="\n"+BoosterView.requirements();
            if(caution)p.tip+="\n"+tr("catch_charge",energy(60000+BoosterConfig.captureFE()-m.store.fe));
        }
        if (options==1) {
            panel(8,85,140,80);
            text(lunar?"Starship + Super Heavy":mounted(m.vehicle),13,90,130,cyan);
            diagram(m.vehicle,110,Stack.JOINED);
            if (lunar) {
                text(tr("suit"),13,126,56,white);
                for (int i=0;i<Plans.suits.size();i++) p.icon(g,Plans.suits.get(i),1,72+i*18,122);
                var player=Minecraft.getInstance().player;
                boolean creative=player!=null&&player.isCreative();
                wrapped(tr(creative?"optional":"required"),13,140,130,2,DIM);
                if (p.over(8,85,140,80)) p.tip=boarding();
            } else {
                text(route(key),13,123,130,white);
                text(tr("count"),13,136,130,DIM);
                text(safety(key),13,149,130,AMBER);
            }
        }
        boolean offline=key.equals("robot") && m.state.contains("signal") &&
                (!m.state.getBoolean("signal") || m.state.getInt("repetidor")<1);
        int iss=m.state.getInt("iss");
        boolean order=(key.startsWith("iss_")||key.equals("muelle")) && m.state.contains("iss") &&
                iss>=0 && iss<Book.station.size() && !key.equals(Book.station.get(iss));
        boolean ready=loaded && missing==0 && !offline && !order;
        String hint=!loaded?tr("no_cargo"):missing>0?tr("gauges"):caution?tr("catch_supply"):
            reserve>0?tr("included",number(reserve)):safety(key);
        String state=p.status();
        if (state.startsWith("Lista para carga") || state.startsWith("Starship · lista") ||
                state.startsWith("Falcon 9 · RV-01") || state.equals("En espera"))
            state=ready?tr("stocked"):tr("supplies");
        if (offline) state=tr("satellite");
        if (order) state=tr("next",p.label(Book.station.get(iss)));
        var menu=p.getMenu();
        boolean checked=key.equals(menu.checked);
        String blocker=checked?diagnosis(menu.preflight):"";
        if (checked && blocker.isEmpty()) {
            ready=loaded && missing==0;
            state=ready?tr("ok"):tr("checking_stock");
        } else if (!checked && tracker.selection.equals(key)) {
            ready=false;
            state=tr("checking");
        }
        if (!blocker.isEmpty()) {
            ready=false;
            warning(blocker);
        } else readout(8,140,state,hint,ready?cyan:checked?AMBER:white,caution?AMBER:DIM);
        if (p.over(8,167,140,27)) p.tip=(blocker.isEmpty()?state:blocker)+"\n"+
                (lunar?boarding():route(key)+"\n"+safety(key)+"\n"+explain(m.vehicle));
        if (compact && loaded) text(tr("loaded"),8,203,140,soft);
        else if(!light&&loaded&&BoosterRecovery.unlocked(m)) {
            p.button(g,tr("storage_button"),8,197,67,20,false,p::openStorage);
            p.button(g,BoosterView.label(),78,197,70,20,false,()->BoosterView.open(p));
            if (p.over(8,197,67,20)) p.tip=tr("inputs");
            if (p.over(78,197,70,20)) p.tip=BoosterView.prep(m,key);
        }
        else secondary(tr("review"),p::openStorage,tr("inputs"));
        String launch=lunar?tr("to_moon"):key.equals("crew")?tr("to_iss"):tr("launch");
        primary(launch,ready,()->p.send(key),(blocker.isEmpty()?tr("start"):tr("fix")+"\n"+blocker)+"\n"+
                (lunar?boarding():safety(key)+"\n"+(light?tr("validate"):BoosterView.prep(m,key)))+
                (key.equals("cisterna")?"\n"+tr("extra_fuel",number(extra)):""));
    }

    private String missionName(String key){
        return switch(key){
            case "luna" -> tr("luna");
            case "crew" -> tr("crew");
            case "robot" -> tr("send_rover");
            case "repetidor" -> tr("relay");
            default -> p.label(key);
        };
    }

    private String diagnosis(String message) {
        if (message.startsWith("Se requieren ") && message.endsWith("mB de combustible")) return tr("propellant");
        if (message.startsWith("Fuga en la ISS")) return tr("iss_leak");
        if (message.startsWith("Equipá el traje EVA")) return tr("charge");
        if (message.startsWith("Falta O₂ gaseoso")) return tr("gas_needed");
        if (message.startsWith("Reservá 60.000 FE")) return tr("reserve_power",energy(60000));
        if (message.startsWith("Agua de plataforma")) return tr("need_water");
        if (message.startsWith("Sigue ")) return tr("next",p.label(message.substring(6)));
        if (message.startsWith("Falta ") && message.indexOf(" × ")>=6) {
            int i=message.indexOf(" × ")+3;
            String id=message.substring(i);
            if (Orbital.items.containsKey(id) || Plans.raw.containsKey(id)) return tr("parts_short",message.substring(6,i-3),item(id));
        }
        return message;
    }

    private boolean manifest(String key, Map<String,Integer> cargo) {
        String name=Launch.light(m.vehicle)?"Falcon 9":"Starship";
        boolean lunar=key.equals("luna");
        String heading=BoosterRecovery.armed(m)?tr("total",number(Launch.fuelMB(m,key))):
                lunar?tr("moon_fuel",number(Launch.fuelMB(m,key))):
                name+" · "+(Book.cargo.contains(key)?tr("units",Book.units(key)):tr("load"));
        text(heading,156,48,154,ink);
        if(p.over(156,46,154,13)) p.tip=lunar?boarding():mounted(m.vehicle)+"\n"+
            (Launch.light(m.vehicle)?explain(m.vehicle):BoosterView.prep(m,key));
        panel(156,60,154,23);
        if (cargo.isEmpty()) {
            p.icon(g,"casco_cabina",1,160,63);
            text(tr("dragon"),180,68,126,cyan);
            return true;
        }
        int i=0,ready=0;
        for (var entry:cargo.entrySet()) {
            String id=entry.getKey();
            int need=entry.getValue(), have=m.store.count(id), x=160+21*i++;
            if (have>=need) ready++;
            p.icon(g,id,need,x,62);
            p.rect(g,x,79,16,2,have>=need?GREEN:AMBER);
            if (p.over(x,61,19,21)) p.tip=item(id)+"\n"+tr("stock",have,need)+
                (have>=need?"":" · "+tr("lacking",need-have))+"\n"+source(id)+
                (lunar&&(id.equals("r01")||id.equals("m01"))&&!m.state.getBoolean("auto")?"\n"+
                    (cargo.containsKey("r01")?tr("rover_loaded"):tr("rover")):"");
        }
        String caption=switch (key) {
            case "luna" -> cargo.containsKey("r01")?"M-01 + R-01":cargo.containsKey("m01")?tr("m01"):tr("filter");
            case "robot" -> tr("package");
            case "crew" -> tr("iss_filter");
            default -> i==1?p.label(key):tr("cargo");
        };
        String count=ready+"/"+i;
        int end=305-p.getFont().width(count), start=160+i*21;
        if (p.getFont().width(caption)>end-start-4) caption=tr("cargo");
        if (end-start>=p.getFont().width(caption)+4) text(caption,start,68,end-start-4,white);
        text(count,end,68,305-end,ready==i?cyan:AMBER);
        return ready==i;
    }

    // La posición inicial del ratón cae en el margen izquierdo del visor de depósitos.
    // Activar la ayuda sólo al pasar sobre los datos o su barra deja libre el prevuelo.
    private boolean overMeter(int y) {
        return p.over(161,y-1,144,16);
    }

    private boolean meter(int y,String label,String name,int amount,int need,String unit) {
        boolean enough=amount>=need;
        boolean power=!unit.equals("mB");
        String have=power?energyValue(amount):number(amount),required=power?energyValue(need):number(need);
        String value=need==0?tr("unused"):have+" / "+required;
        if(power&&p.getFont().width(value)>107)value=energy(amount,need);
        boolean hover=overMeter(y);
        if (hover) p.rect(g,159,y-1,148,16,deep);
        text(label,161,y,35,need==0?DIM:white);
        text(value,Math.max(198,305-p.getFont().width(value)),y,107,need==0?DIM:enough?cyan:AMBER);
        bar(161,y+10,144,4,amount,need,enough?GREEN:AMBER);
        if (hover) p.tip=name+"\n"+tr("have",have,unit)+
                "\n"+tr("need",required,unit)+(enough?"":"\n"+tr("missing_units",power?energyValue(need-amount):number(need-amount),unit));
        return enough;
    }

    private void telemetry() {
        boolean count=m.countdown>0;
        boolean lunar=m.mission.equals("luna"), returning=lunar && m.flight>=1800;
        boolean automatic=m.state.getBoolean("autoFlight");
        boolean boarding=count && lunar && !automatic;
        boolean stays=m.mission.equals("tanque_aux")&&!Launch.light(m.vehicle);
        boolean returns=!stays&&Plans.hulls.contains(m.vehicle);
        String state=!returns&&p.status().equals("Retorno")?tr("in_orbit"):p.status();
        int transfer=m.mission.equals("cisterna")?Math.max(0,m.state.getInt("transfer")):0;
        boolean waiting=state.startsWith("En espera") || m.flight>=3000;
        boolean pump=m.flight>=1800 && transfer>0 && !waiting;
        boolean stalled=pump && (m.store.fe<40 || state.startsWith("Bomba sin"));
        int pumpTicks=(transfer+9)/10;
        String last=stays?tr("dock"):returns?tr("return"):tr("end");
        boolean heavyCargo=!lunar&&!Launch.light(m.vehicle);
        int[] ticks=heavyCargo?CARGO_TICKS:!lunar?FLIGHT_TICKS:boarding?EMBARK_TICKS:returning?RETURN_TICKS:OUTBOUND_TICKS;
        String[] steps=heavyCargo?new String[]{tr("ignition"),tr("climb"),tr("coupled"),tr("transfer"),last}:
                !lunar?new String[]{tr("ignition"),tr("climb"),tr("split"),tr("insertion"),last}:
                boarding?new String[]{tr("access"),tr("elevator"),tr("bridge"),tr("cabin"),tr("vent")}:
                returning?new String[]{tr("descend"),tr("catch"),tr("disembark")}:
                new String[]{tr("ignition"),tr("climb"),tr("coupled"),tr("split"),tr("bound")};
        // Launch.tick incrementa flight antes de sincronizar, salvo al retener el vuelo.
        int t=boarding?600-m.countdown:returning?m.flight-1800:pump||waiting?m.flight:Math.max(0,m.flight-1);
        int stage=0;
        while (stage<steps.length-1 && t>=ticks[stage+1]) stage++;
        if (pump || (!lunar && waiting && t==1800)) stage=3;
        String next=stage<steps.length-1?steps[stage+1]:lunar?(count?tr("ignition"):returning?tr("inspection"):tr("lunar")):
                !returns?tr("done"):Launch.light(m.vehicle)?tr("touchdown"):tr("ship_catch");
        int until=ticks[stage+1]-t;
        if (count && !boarding) {
            next=m.countdown>140?tr("vent"):tr("ignition");
            until=m.countdown>140?m.countdown-140:m.countdown;
        } else if (pump) {
            next=tr("return");
            until=pumpTicks;
        } else if (stage==3 && transfer>0) next=tr("pump");
        text(count?tr("countdown"):pump?tr("pump"):tr("track"),8,48,140,ink);
        text(count?(boarding?tr("tower_board"):automatic?tr("automatic"):tr("sequence")):pump?tr("pre_return"):tr("stage",stage+1,steps.length),156,48,154,ink);
        panel(8,62,140,103);
        if (pump) {
            int tank=m.state.getInt("ch4");
            text(tr("fluids"),13,69,130,white);
            text(number(tank)+" / 96.000 mB",13,84,130,cyan);
            bar(13,97,130,4,tank,96000,GREEN);
            text(tr("missing_units",number(transfer),"mB"),13,108,130,white);
            text("10 mB/t · "+energy(40)+"/t",13,124,130,DIM);
            text(stalled?tr("pump_off"):tr("pumping"),13,144,130,stalled?AMBER:cyan);
            if (p.over(8,62,140,103)) p.tip=tr("tank_tip")+
                    "\n"+tr("pump_rate",number(pumpTicks),energy(40),energy(40L*pumpTicks));
        } else {
            text(mounted(m.vehicle),13,68,130,white);
            text(returning?tr("moon_earth"):missionName(m.mission),13,81,130,cyan);
            boolean light=Launch.light(m.vehicle);
            Stack stack=count||t<(light?540:StarshipFlight.SPLIT)?Stack.JOINED:Stack.SPLIT;
            if (returning) stack=Stack.SECOND;
            else if (m.flight>=1800) stack=light?Stack.FIRST:Stack.SECOND;
            diagram(m.vehicle,102,stack);
            String timer=(count?"T- ":"T+ ")+clock(count?m.countdown:t-t%20);
            int tone=count||waiting?AMBER:cyan;
            p.rect(g,13,115,130,15,deep);
            text(timer,78-p.getFont().width(timer)/2,119,130,tone);
            bar(13,132,130,5,count?600-m.countdown:t,count?600:ticks[ticks.length-1],count||waiting?AMBER:GREEN);
            text(lunar&&!waiting&&(boarding||!count)?steps[stage]:state,13,146,130,waiting?AMBER:white);
        }
        panel(156,62,154,103);
        for (int i=0;i<steps.length;i++) {
            int y=68+i*(95/steps.length);
            int start=ticks[i], end=ticks[i+1];
            boolean active=(!count||boarding) && !pump && stage==i;
            if (active) p.rect(g,159,y-2,148,17,deep);
            text(steps[i],161,y,106,count&&!boarding||stage<i?DIM:active?cyan:white);
            String time=active && waiting?"—":i<stage || (pump && i==stage)?"✓":clock(end-(active?t:start));
            text(time,305-p.getFont().width(time),y,33,active&&waiting?AMBER:active?cyan:DIM);
            bar(161,y+11,144,2,t-start,end-start,active&&waiting?AMBER:GREEN);
            if (p.over(161,y-2,144,18)) p.tip=steps[i]+"\n"+tr("expected",clock(end-start))+
                    (active && !waiting?"\n"+tr("remaining_time",clock(end-t)):"");
        }
        if (count) requestCheck("abortar");
        boolean verified=count && "abortar".equals(p.getMenu().checked);
        boolean canAbort=verified && p.getMenu().preflight.isEmpty();
        String access=!verified?tr("checking_operator"):canAbort?tr("cancel"):tr("observe");
        if(!count&&!returning&&!waiting&&!Launch.light(m.vehicle)&&BoosterRecovery.phase(m)!=BoosterRecovery.Phase.IDLE){
            int age=BoosterRecovery.ticks(m);
            status(BoosterView.state(m),age<BoosterRecovery.CAPTURE?BoosterView.eta(age):BoosterView.record(m));
            if(p.over(8,166,140,28))p.tip=BoosterView.forecast(m);
        }
        else if (lunar) status(count?(boarding?tr("board"):tr("safety")):returning?tr("earth"):automatic?tr("no_crew"):tr("crewed"),count?access:waiting?state:returning?tr("launch_tower"):tr("direct_moon"));
        else if (pump) status(tr("needed_power"),energy(pumpTicks*40L));
        else status(count?safety(m.mission):t<1800?tr("shipping"):state,count?access:stays?tr("stay"):recovery(m.vehicle));
        readout(156,154,waiting||stalled?tr("waiting"):tr("next_event")+clock(until),next,waiting||stalled?AMBER:DIM,white);
        if (p.over(156,166,154,28)) p.tip=next+"\n"+(waiting?state:stalled?tr("pump_tip"):tr("until",number(until)));
        if (count) {
            if (canAbort) primary(tr("abort"),true,()->p.send("abortar"),tr("abort_tip"));
            else {
                text(verified?tr("reserved_control"):tr("check"),158,203,151,soft);
                if (verified && p.over(156,197,154,20)) p.tip=p.getMenu().preflight;
            }
            text(tr("count_full"),8,203,140,ink);
        } else {
            storage();
            if(!Launch.light(m.vehicle)&&BoosterRecovery.phase(m)!=BoosterRecovery.Phase.IDLE&&BoosterRecovery.ticks(m)<BoosterRecovery.CAPTURE){
                int radius=m.state.getInt("boosterClearance");
                text(tr("stay_back",radius),158,203,151,0xff873411);
                if(p.over(156,197,154,20))p.tip=BoosterView.clearance(radius)+"\n"+BoosterView.requirements();
            }else text(lunar&&!automatic?tr("ship_crew"):stalled?tr("connect"):pump?tr("standby"):tr("auto_flight"),158,203,151,soft);
        }
    }

    private void nextStep() {
        boolean build=m.vehicle.isEmpty();
        if(build&&m.state.getBoolean("pair")){
            recovered();
            return;
        }
        boolean reuse=build && m.state.getBoolean("soloB");
        text(tr("next_step"),8,48,140,ink);
        panel(8,62,302,103);
        text(reuse?tr("ship_ready"):build?tr("no_vehicle"):tr("pad",mounted(m.vehicle)),15,70,286,cyan);
        String first=Launch.light(m.vehicle)?Launch.dragon(m.vehicle)?tr("board_step"):tr("falcon_step"):tr("travel_step");
        text(reuse?tr("replace_step"):build?tr("pad_step"):first,15,91,286,white);
        text(reuse?tr("parts_step"):build?tr("choose_step"):tr("supplies_step"),15,110,286,white);
        text(reuse?tr("begin_step"):build?tr("power_step"):tr("confirm_step"),15,129,286,white);
        String hint=build?tr("then"):recovery(m.vehicle);
        text(hint,15,147,286,DIM);
        text(p.status(),8,175,300,ink);
        storage();
        primary(reuse?tr("new_stage"):build?tr("workshop"):tr("to_mission"),true,()->{
            p.selectTab(build?0:1);
            if (reuse) p.index=Math.max(0,p.rows().indexOf("reposicion_a"));
        },tr("continue"));
    }

    private void recovered(){
        var job=BoosterShop.job(m,Plans.get("controlador","reapilar"));
        text(tr("stages"),8,48,140,ink);
        panel(8,62,302,103);
        text(BoosterView.record(m),15,70,286,cyan);
        text(BoosterView.service(m)+" · "+time(job.ticks()),15,90,286,white);
        text(BoosterView.budget(BoosterView.delta(job)),15,108,286,cyan);
        text(tr("repair_rate",BoosterView.count(job),energy(job.cost())),15,128,286,white);
        text(tr("repair_next"),15,146,286,DIM);
        if(p.over(8,62,302,103))p.tip=BoosterView.forecast(m);
        text(BoosterView.state(m),8,175,300,ink);
        storage();
        primary(vehicle("reapilar"),true,()->{
            p.selectTab(0);
            p.index=Math.max(0,p.rows().indexOf("reapilar"));
        },BoosterView.forecast(m));
    }

    private void away() {
        if(BoosterRecovery.phase(m)!=BoosterRecovery.Phase.IDLE){
            recoveryTrack();
            return;
        }
        text(tr("crewed"),8,48,140,ink);
        panel(8,62,302,103);
        text(tr("ship_moon"),15,70,286,cyan);
        text(tr("away"),15,90,286,white);
        text(tr("home"),15,108,286,white);
        text(tr("choose_home"),15,126,286,cyan);
        text(tr("resume"),15,146,286,DIM);
        text(p.status(),8,175,300,ink);
        storage();
    }

    private void recoveryTrack(){
        int t=BoosterRecovery.ticks(m);
        int cost=m.state.getInt("boosterCapture"),radius=m.state.getInt("boosterClearance");
        boolean waiting=t<BoosterRecovery.CAPTURE,failure=!BoosterRecovery.failure(m).isEmpty();
        text("Starship · "+tr("luna"),8,48,140,ink);
        text(BoosterView.label(),156,48,154,ink);
        panel(8,62,140,103);
        panel(156,62,154,103);
        text(BoosterView.record(m),13,70,130,white);
        text(BoosterView.state(m),13,87,130,failure?AMBER:cyan);
        bar(13,104,130,4,t,BoosterRecovery.CAPTURE,failure?AMBER:GREEN);
        text(waiting?BoosterView.eta(t):failure?tr("new_stage"):BoosterView.service(m),13,117,130,white);
        text(waiting?"T+ "+clock(t-t%20):failure?tr("kit_lost"):BoosterView.budget(BoosterView.delta(BoosterShop.job(m,Plans.get("controlador","reapilar")))),13,142,130,DIM);
        if(p.over(8,62,140,103))p.tip=BoosterView.forecast(m);
        if(waiting){
            boolean linked=m.state.getBoolean("linked");
            text(linked?tr("link",FrequencyView.digits(m.state.getInt("frequency"))):tr("unlinked"),161,70,144,linked?cyan:AMBER);
            text(tr("capture_power"),161,87,144,white);
            bar(161,104,144,4,m.store.fe,cost,m.store.fe>=cost?GREEN:AMBER);
            text(energy(m.store.fe,cost),161,117,144,m.store.fe>=cost?cyan:AMBER);
            text(tr("clear",radius),161,142,144,DIM);
            if(p.over(156,62,154,103))p.tip=BoosterView.requirements();
        }else{
            text(failure?tr("loss"):tr("park"),161,70,144,failure?AMBER:cyan);
            text(failure?BoosterRecovery.failure(m):tr("inspection_rate",energy(m.state.getInt("boosterReviewFE"))),161,87,144,white);
            text(failure?tr("replace"):tr("await_return"),161,117,144,DIM);
            text(failure?tr("kit"):vehicle("reapilar"),161,142,144,white);
            if(p.over(156,62,154,103))p.tip=BoosterView.forecast(m);
        }
        text(waiting?BoosterView.clearance(radius):tr("moon_return"),8,175,300,waiting?0xff873411:ink);
        storage();
        text(tr("monitor"),158,203,151,soft);
        if(p.over(156,197,154,20))p.tip=tr("monitor_tip");
    }

    private void turnaround() {
        boolean service=m.service>0;
        boolean falcon=compact?m.state.getBoolean("compactFalcon"):Launch.light(m.recipe);
        boolean reuse=m.state.getBoolean("soloB")&&!falcon;
        boolean pair=m.state.getBoolean("pair")&&!falcon;
        String stage=pair?"Starship · "+BoosterView.record(m):reuse?tr("ship_ready"):falcon?tr("falcon_stage"):tr("end");
        text(service?tr("maintenance"):tr("finished"),8,48,140,ink);
        panel(8,62,302,103);
        text(stage,15,70,286,cyan);
        text(p.status(),15,90,286,white);
        int review=pair&&m.state.getInt("boosterReview")>0?m.state.getInt("boosterReviewFE"):100;
        if(service)text(tr("remaining_rate",clock(m.service),energy(review)),15,109,286,m.paused?AMBER:DIM);
        if(pair){
            text(BoosterView.service(m)+" · "+BoosterView.budget(BoosterView.delta(BoosterShop.job(m,Plans.get("controlador","reapilar")))),15,128,286,white);
            text(tr("restack_next"),15,146,286,cyan);
            if(p.over(8,62,302,103))p.tip=BoosterView.forecast(m);
        }else{
            text(compact?(service?tr("again"):tr("command")):reuse?tr("then_replace"):tr("then_service"),15,128,286,white);
            text(compact?"/mek orbital "+(falcon?"falcon9":"starship"):reuse&&!BoosterRecovery.failure(m).isEmpty()?BoosterRecovery.failure(m):reuse?tr("coupling"):tr("extras"),15,146,286,cyan);
        }
        text(service?tr("stall"):tr("no_assembly"),8,175,300,soft);
        storage();
        if (service) pause();
    }

    private void storage() {
        secondary(tr("depot"),p::openStorage,tr("storage"));
    }

    private void pause() {
        primary(m.paused?tr("resume_assembly"):tr("pause"),m.paused,()->p.send("pause"),tr("pause_tip"));
    }

    private void primary(String title,boolean lit,Runnable click,String tip) {
        p.button(g,title,156,197,154,20,lit,click);
        if (p.over(156,197,154,20)) p.tip=tip;
    }

    private void secondary(String title,Runnable click,String tip) {
        p.button(g,title,8,197,140,20,false,click);
        if (p.over(8,197,140,20)) p.tip=tip;
    }

    private void panel(int x,int y,int w,int h) {
        p.panel(g,x,y,w,h);
    }

    private void diagram(String key,int y,Stack stack) {
        FlightDiagram.draw(p,g,key,13,y,stack);
    }

    private void wrapped(String value,int x,int y,int width,int rows,int color) {
        var lines=p.getFont().split(Component.literal(value),width);
        for (int row=0;row<Math.min(rows,lines.size());row++)
            g.drawString(p.getFont(),lines.get(row),p.getGuiLeft()+x,p.getGuiTop()+y+11*row,color,false);
        if (lines.size()>rows&&p.over(x,y-1,width,rows*11)) p.tip=value;
    }

    private void status(String first,String second) {
        readout(8,140,first,second,white,DIM);
    }

    private void readout(int x,int width,String first,String second,int firstColor,int secondColor) {
        panel(x,167,width,26);
        text(first,x+5,171,width-10,firstColor);
        text(second,x+5,182,width-10,secondColor);
    }

    private void warning(String message) {
        if (p.getFont().width(message)<=130) {
            readout(8,140,message,tr("blocked"),AMBER,DIM);
            return;
        }
        // No separar el nombre del componente de su descripción si cabe en el segundo renglón.
        int part=message.indexOf(" × ");
        int split=part>=0?part+3:0;
        if (split==0 || p.getFont().width(message.substring(split))>130 || p.getFont().width(message.substring(0,split))>130) {
            String line=p.getFont().plainSubstrByWidth(message,130);
            int space=line.lastIndexOf(' ');
            split=space>0&&message.charAt(line.length())!=' '?space:line.length();
        }
        readout(8,140,message.substring(0,split).strip(),message.substring(split).strip(),AMBER,white);
    }

    private void bar(int x,int y,int w,int h,int amount,int need,int color) {
        if (need<=0) {
            p.rect(g,x,y+h/2,w,1,TRACK);
            return;
        }
        // Borde e interior de la barra digital de Mekanism, también en los medidores finos.
        boolean framed=h>=4;
        if (framed) {
            p.rect(g,x,y,w,h,color==GREEN?0xff34dc87:0xffbe803c);
            x++; y++; w-=2; h-=2;
        }
        p.rect(g,x,y,w,h,framed?(color==GREEN?0xff1f7649:0xff623d24):TRACK);
        if (amount>0) {
            int fill=(int)(w*(long)Math.min(amount,need)/need);
            p.rect(g,x,y,Math.max(1,fill),h,color);
        }
    }

    private void text(String value,int x,int y,int width,int color) {
        p.word(g,value,x,y,width,color);
    }

    private static String clock(int ticks) {
        int s=(Math.max(0,ticks)+19)/20;
        return s/60+":"+(s%60<10?"0":"")+s%60;
    }

    private static String item(String key) {
        return Orbital.item(key).getDescription().getString();
    }

    private static String source(String key) {
        if (Plans.cnc.containsKey(key)) return tr("cnc");
        if (Plans.get("laminador",key)!=null) return tr("former");
        if (Plans.get("banco",key)!=null) return tr("bench");
        var plan=Plans.recipes.get(key);
        if(plan!=null&&plan.mode().equals("mesa"))return net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.getName().getString();
        return tr("deposit");
    }

    private static String safety(String key) {
        if (key.equals("luna")) return tr("board");
        return key.equals("crew")?tr("board_dragon"):tr("stay_back",22);
    }

    private String boarding() {
        String route=tr("direct");
        String items=m.state.getBoolean("camp")?tr("filter"):tr("m01");
        if(!m.state.getBoolean("camp")&&!m.state.getBoolean("auto")&&!compact)
            items+="\n"+(m.store.count("r01")>0?tr("rover_loaded"):tr("rover"));
        return route+"\n"+items+"\n"+tr("eva")+
                "\n"+tr("each",number(Launch.fuelMB(m,"luna")))+
                "\n"+tr("lift")+
                (compact?"":"\n"+BoosterView.prep(m,"luna"));
    }

    // El identificador de la nave montada conserva la receta, incluso tras un reacople.
    private static String mounted(String key) {
        return Launch.light(key)?Launch.dragon(key)?"Falcon 9 · Dragon":"Falcon 9":"Starship";
    }

    static String vehicle(String key) {
        return switch(key) {
            case "pesada" -> "Starship";
            case "reposicion_a" -> tr("new_stage");
            case "reposicion_b" -> tr("new_ship");
            case "reapilar" -> tr("restack");
            case "falcon_carga" -> tr("falcon_cargo");
            case "falcon_dragon" -> "Falcon 9 · Dragon";
            case "revuelo_carga" -> tr("reflight");
            case "revuelo_dragon" -> tr("dragon_reflight");
            case "estreno_dragon" -> tr("integrate");
            default -> mounted(key);
        };
    }

    private String recovery(String key) {
        if (Launch.light(key)) return tr("first_returns");
        return Plans.hulls.contains(key)?BoosterView.contract(m):tr("end");
    }

    private String explain(String key){
        if (Launch.dragon(key)) return tr("dragon_tip");
        if (Launch.light(key)) return tr("falcon_tip");
        if (!Plans.hulls.contains(key)) return recovery(key);
        if(key.equals("reapilar"))return BoosterView.record(m)+"\n"+BoosterView.forecast(m);
        String outcome=tr("guide")+
            "\n"+BoosterView.contract(m)+"\n"+BoosterView.next(m);
        return key.equals("reposicion_a")?tr("rebuild")+"\n"+outcome:outcome;
    }

    private static String route(String key) {
        return switch(key) {
            case "repetidor" -> tr("earth_orbit");
            case "l01" -> tr("moon_orbit");
            case "robot" -> tr("rover_mission");
            case "crew" -> tr("dragon_mission");
            case "luna" -> tr("direct_moon");
            case "tanque_aux" -> tr("dock_tank");
            case "cisterna" -> tr("up_to");
            default -> Book.surface(key)?tr("colony"):key.startsWith("iss_")?tr("iss_part"):tr("orbital");
        };
    }
}
