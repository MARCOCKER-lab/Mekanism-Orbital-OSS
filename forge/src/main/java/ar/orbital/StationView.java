package ar.orbital;

import java.util.EnumMap;
import java.util.List;
import mekanism.client.gui.element.bar.GuiBar;
import mekanism.client.gui.element.bar.GuiDigitalBar;
import mekanism.client.gui.element.bar.GuiHorizontalPowerBar;
import mekanism.client.gui.element.slot.SlotType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;

import static ar.orbital.PanelScreen.*;

/** Pantallas sin recetas. El servidor publica los datos en Worlds.summary y valida cada orden. */
final class StationView {
    private static final int DIM=0xffbfd9d1, AMBER=0xffffbd78, TRACK=0xff3d5752;
    private static final int LIST=8, ROW=108, STEP=18, WHEEL=141, DETAIL=164;
    private static final int TEXT=DETAIL+5, WIDTH=135;
    private static final int[] PLAN={96,60,36,12};
    private static final EquipmentSlot[] EVA={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private static final String[] PARTS={"Casco","Pecho","Piernas","Botas"};
    private static final String[] SAMPLES={"regolito","impact_breccia","lunar_megaregolith"};
    private StationView(){}

    // Las barras se dibujan sólo en la vista activa. Al abrir el inventario o Proyectos
    // no quedan widgets por encima de las ranuras. Una instancia por formato y pantalla.
    private enum Scale {
        TANK(104), RESERVE(73), PACK(147), BATTERY(147), FLIGHT(286), SUPPLY(128);
        final int width;
        Scale(int width){this.width=width;}
    }
    private static final class Gauge implements GuiBar.IBarInfoHandler {
        private final GuiBar<?> bar;
        private double level;
        Gauge(PanelScreen p,Scale scale){
            bar=scale==Scale.BATTERY?new GuiHorizontalPowerBar(p,this,0,0,scale.width-2):
                    new GuiDigitalBar(p,this,0,0,scale.width);
        }
        @Override public double getLevel(){return level;}
        void draw(PanelScreen p,GuiGraphics g,int x,int y,int value,int max){
            level=max<=0?0:Math.max(0,Math.min(1,value/(double)max));
            g.pose().pushPose();
            g.pose().translate(p.getLeft()+x,p.getTop()+y,0);
            bar.drawBackground(g,p.mx-x,p.my-y,0);
            g.pose().popPose();
        }
    }
    private static void gauge(PanelScreen p,GuiGraphics g,Scale size,int x,int y,int value,int max){
        p.link.gauges.computeIfAbsent(size,s->new Gauge(p,s)).draw(p,g,x,y,value,max);
    }
    private static void slot(PanelScreen p,GuiGraphics g,String key,int count,int x,int y){
        // En Mekanism 10.4 la textura DIGITAL es transparente. Este marco distingue
        // los objetos de consulta de las ranuras de entrada del inventario.
        var frame=SlotType.INNER_HOLDER_SLOT;
        g.blit(frame.getTexture(),p.getLeft()+x-1,p.getTop()+y-1,0,0,
                frame.getWidth(),frame.getHeight(),frame.getWidth(),frame.getHeight());
        p.icon(g,key,count,x,y);
    }
    private static void right(PanelScreen p,GuiGraphics g,String text,int end,int y,int width,int color){
        p.word(g,text,end-Math.min(width,p.getFont().width(text)),y,width,color);
    }
    private static void reading(PanelScreen p,GuiGraphics g,String label,String value,int x,int y,int width,int color){
        int split=Math.min(width/2,p.getFont().width(label));
        p.word(g,label,x,y,split,DIM);
        right(p,g,value,x+width,y,width-split-4,color);
    }
    private static String caption(PanelScreen p,String label,int width){
        int room=width-8;
        return p.getFont().width(label)<=room?label:p.getFont().plainSubstrByWidth(label,room-p.getFont().width("…"))+"…";
    }
    private static void displays(PanelScreen p,GuiGraphics g){
        p.panel(g,8,26,182,67);
        p.panel(g,193,26,116,67);
    }
    private static void detailHeader(PanelScreen p,GuiGraphics g,String icon,String title){
        p.panel(g,DETAIL,97,145,77);
        p.icon(g,icon,1,TEXT,99);
        p.word(g,title,TEXT+20,103,WIDTH-20,cyan);
    }

    /** Selección y lectura privada vinculadas a esta pantalla. No se necesita el chunk en el cliente. */
    static final class Link {
        private static final int X=158, WIDTH=151;
        private final EnumMap<Scale,Gauge> gauges=new EnumMap<>(Scale.class);
        private RemotePanel reply;
        private int oldIndex,oldScroll;
        private long sent,received;
        private String requested="",lastChoice="";
        private boolean waiting;

        void init(PanelScreen p){
            p.control(80,28,106,15);
            for(int i=0;i<5;i++)p.control(8,86+21*i,122,19);
            p.control(133,86,15,49);
            p.control(133,140,15,49);
            p.control(X,197,WIDTH,20);
        }
        void open(PanelScreen p){
            oldIndex=p.index;oldScroll=p.scroll;
            p.index=p.scroll=0;p.remote=true;
            reply=null;sent=Long.MIN_VALUE;requested=lastChoice="";waiting=false;
        }
        void close(PanelScreen p){
            p.index=oldIndex;p.scroll=oldScroll;p.remote=false;reply=null;
        }
        List<String> options(){
            return reply==null||reply.pad()==null?List.of():reply.pad().options();
        }
        boolean ready(String key){
            return !waiting&&options().contains(key)&&key.equals(reply.checked())&&reply.reason().isEmpty();
        }
        void receive(PanelScreen p,RemotePanel update){
            var before=options();
            if(p.index>=0&&p.index<before.size())lastChoice=before.get(p.index);
            reply=update;
            received=p.m.getLevel().getGameTime();waiting=false;
            if(!before.equals(options())){
                p.index=Math.max(0,options().indexOf(lastChoice));
                p.scroll=Math.max(0,p.index-4);
            }
        }
        private void request(PanelScreen p,String key,long now){
            var mc=Minecraft.getInstance();
            if(mc.screen!=p||mc.player==null||mc.player.containerMenu!=p.getMenu())return;
            var data=reply==null?null:reply.pad();
            int period=data!=null&&data.countdown()>0?5:data!=null&&data.flight()>0?10:20;
            if(sent!=Long.MIN_VALUE&&now>=sent&&(now==sent||now-sent<period&&requested.equals(key)))return;
            requested=key;sent=now;
            p.send(key.isEmpty()?"remote/scan":"remote/check/"+key);
        }
        private void command(PanelScreen p,String action){
            if(waiting)return;
            waiting=true;sent=p.m.getLevel().getGameTime();
            p.send("remote/"+action);
        }
        void draw(PanelScreen p,GuiGraphics g){
            long now=p.m.getLevel().getGameTime();
            var choices=options();
            String selected=choices.isEmpty()?"":choices.get(p.index);
            request(p,selected,now);
            var data=reply==null?null:reply.pad();
            if(data==null||now-received>50){
                p.panel(g,8,26,301,147);
                p.icon(g,"escritorio",1,16,36);
                p.word(g,"Control remoto · Tierra",39,40,260,cyan);
                p.word(g,reply==null?"Buscando el controlador…":data==null?reply.reason():"Se perdió la telemetría.",16,69,285,AMBER);
                p.word(g,"1   Usá los equipos de tu grupo.",16,92,285,white);
                p.word(g,"2   Abrí Frecuencia y sincronizá la red.",16,110,285,white);
                p.word(g,"3   Dejá la parabólica a cielo abierto.",16,128,285,white);
                p.word(g,"El escritorio vuelve a intentarlo automáticamente.",16,150,285,DIM);
                p.word(g,"Alcance del enlace · "+Frequencies.RANGE+" bloques",8,182,300,soft);
                return;
            }
            summary(p,g,data);
            if(data.countdown()>0||data.flight()>0){track(p,g,data);return;}
            if(choices.isEmpty()){
                boolean dragon=Launch.dragon(data.vehicle());
                p.panel(g,8,84,301,99);
                p.word(g,dragon?"Dragon · vuelo tripulado":"Sin misiones disponibles",15,96,286,AMBER);
                p.word(g,data.status(),15,118,286,white);
                p.word(g,dragon?"Embarcá en la torre desde el controlador.":"Completá el montaje en la plataforma.",15,139,286,DIM);
                p.word(g,"La radio permite vuelos sin tripulantes.",15,157,286,DIM);
                return;
            }
            p.word(g,"Misión",8,73,85,ink);
            if(choices.size()>1)right(p,g,(p.index+1)+" / "+choices.size(),148,73,52,soft);
            p.scrollZone(8,86,140,103);
            for(int i=0;i<5&&i+p.scroll<choices.size();i++){
                int index=p.scroll+i,y=86+i*21;
                String key=choices.get(index),label=p.label(key);
                p.button(g,caption(p,label,122),8,y,122,19,index==p.index,()->p.index=index);
                if(p.over(8,y,122,19))p.tip=label+"\n"+detail(key);
            }
            if(p.scroll>0)p.button(g,"▲",133,86,15,49,false,()->p.move(-5));
            if(p.scroll+5<choices.size())p.button(g,"▼",133,140,15,49,false,()->p.move(5));
            p.word(g,"Sin tripulación",8,203,140,ink);
            if(p.over(8,194,140,24))p.tip=detail(selected);
            boolean checked=selected.equals(reply.checked())&&!waiting;
            String reason=checked?diagnosis(p,reply.reason()):"";
            boolean ready=ready(selected);
            // Si hay una única ruta, la lista deja sitio para los dos depósitos del lanzador.
            boolean tanks=choices.size()==1&&checked;
            String fuel=Launch.light(data.vehicle())?"F9":"CH₄";
            if(tanks){
                p.panel(g,8,111,140,80);
                supply(p,g,"LOX",data.lox(),data.requiredLox(),118);
                supply(p,g,fuel,data.fuel(),data.requiredFuel(),155);
                if(p.over(8,111,140,80))p.tip=BoosterView.remoteTip(data,true);
            }
            p.word(g,"Prevuelo",X,73,WIDTH,ink);
            p.panel(g,X,86,WIDTH,105);
            if(checked){
                int x=X+6;
                for(var part:data.manifest()){
                    boolean enough=part.available()>=part.required();
                    slot(p,g,part.key(),part.required(),x,91);
                    p.rect(g,x,108,16,2,enough?cyan:AMBER);
                    if(p.over(x,91,18,20))p.tip=p.recipeName(part.key())+"\nEn plataforma · "+part.available()+" / "+part.required();
                    x+=22;
                }
                if(x<271)p.word(g,"Carga",x+2,96,301-x,DIM);
            }else p.word(g,"Leyendo carga…",X+6,96,139,DIM);
            if(tanks){
                reading(p,g,"Agua",number(data.water())+" mB",X+6,115,139,white);
                reading(p,g,"O₂",number(data.oxygen())+" mB",X+6,127,139,white);
            }else{
                p.word(g,BoosterView.fuel("LOX",data.lox(),data.requiredLox(),checked),
                    X+6,115,139,checked&&data.lox()<data.requiredLox()?AMBER:white);
                p.word(g,BoosterView.fuel(fuel,data.fuel(),data.requiredFuel(),checked),
                    X+6,127,139,checked&&data.fuel()<data.requiredFuel()?AMBER:white);
            }
            if(p.over(X,113,WIDTH,26))p.tip=BoosterView.remoteTip(data,checked);
            p.rect(g,X+6,140,139,1,TRACK);
            String message=ready?"Listo para lanzar":!checked?"Verificando…":reason;
            if(!reason.isEmpty()){
                wrapped(p,g,reason,X+6,146,139,3,14,AMBER);
            }else{
                p.word(g,message,X+6,146,139,ready?cyan:AMBER);
                p.word(g,selected.equals("luna")?"Ida y vuelta automática":"Envío automático",X+6,160,139,white);
                p.word(g,"Te quedás en Tierra.",X+6,175,139,DIM);
            }
            if(p.over(X,143,WIDTH,47))p.tip=message+"\n"+data.status()+"\n"+detail(selected);
            if(ready){
                p.button(g,"Lanzar · 30 s",X,197,WIDTH,20,true,()->command(p,"launch/"+selected));
                if(p.over(X,197,WIDTH,20))p.tip="Iniciá la cuenta regresiva de 30 segundos.\n"+detail(selected);
            }else{
                p.panel(g,X,197,WIDTH,20);
                p.word(g,waiting?"Enviando orden…":checked?"Lanzamiento bloqueado":"Leyendo plataforma…",X+6,203,139,checked?AMBER:DIM);
                if(p.over(X,197,WIDTH,20))p.tip=message;
            }
        }
        private static void supply(PanelScreen p,GuiGraphics g,String fuel,int amount,int required,int y){
            int color=amount<required?AMBER:white;
            reading(p,g,fuel,"mB",14,y,128,DIM);
            gauge(p,g,Scale.SUPPLY,14,y+11,amount,required);
            right(p,g,number(amount)+" / "+number(required),142,y+23,128,color);
        }
        private static String diagnosis(PanelScreen p,String text){
            if(text.startsWith("Sigue "))return "Sigue "+p.label(text.substring(6));
            int i=text.indexOf(" × ");
            if(i>0&&text.startsWith("Falta "))return text.substring(0,i+3)+p.recipeName(text.substring(i+3));
            return text;
        }
        private static String detail(String key){
            return key.equals("luna")?"La Starship deja la base M-01 si hace falta y regresa sin tripulación. Para viajar, usá el controlador de la torre.":
                "El piloto automático envía la carga de la plataforma. Los objetos del escritorio quedan en Tierra.";
        }
        private static void summary(PanelScreen p,GuiGraphics g,RemotePanel.Report data){
            int distance=(int)Math.round(Math.sqrt(p.m.getBlockPos().distSqr(data.axis())));
            p.panel(g,8,26,301,41);
            p.icon(g,"controlador",1,13,30);
            String ship=data.vehicle().isEmpty()?"Plataforma":Launch.dragon(data.vehicle())?"Dragon":Launch.light(data.vehicle())?"Falcon 9":"Starship";
            p.word(g,ship+" · "+FrequencyView.digits(data.channel()),34,34,135,cyan);
            right(p,g,distance+" bloques al eje",302,34,128,white);
            p.word(g,"Control · "+data.control().toShortString(),14,51,159,DIM);
            right(p,g,energy(data.energy()),302,51,128,DIM);
            if(p.over(8,26,301,41))p.tip="Controlador · "+data.control().toShortString()+"\nEje de lanzamiento · "+data.axis().toShortString()+
                "\nDistancia al eje · "+distance+" bloques\n"+data.status()+"\nEl depósito remoto solo se consulta.";
        }
        private void track(PanelScreen p,GuiGraphics g,RemotePanel.Report data){
            boolean count=data.countdown()>0;
            int seconds=count?(data.countdown()+19)/20:Math.max(0,data.flight()-1)/20;
            int elapsed=count?600-data.countdown():data.flight();
            p.panel(g,8,78,301,110);
            p.word(g,data.automatic()?"Piloto automático":"Seguimiento de la plataforma",15,87,282,cyan);
            p.word(g,p.label(data.mission()),15,105,191,white);
            String clock=(count?"T− ":"T+ ")+FlightWindows.clock(seconds);
            p.word(g,clock,300-p.getFont().width(clock),105,90,count?AMBER:cyan);
            gauge(p,g,Scale.FLIGHT,15,121,elapsed,count?600:3000);
            if(p.over(15,119,286,12))p.tip=clock+" · "+data.status();
            boolean recovering=!count&&data.recovery()!=BoosterRecovery.Phase.IDLE;
            if(recovering)BoosterView.remoteTrack(p,g,data);
            else p.word(g,count?"Cuenta regresiva":data.status(),15,138,283,white);
            String subtitle=count?data.cancel()?"Podés cancelar hasta el encendido.":"La cuenta está a cargo de otro puesto.":
                data.automatic()?"Vuelo sin tripulación · seguís en Tierra.":"Vuelo iniciado desde la plataforma.";
            if(!recovering)p.word(g,reply.reason().isEmpty()?subtitle:reply.reason(),15,163,283,DIM);
            if(data.cancel()&&!waiting){
                p.button(g,"ABORTAR",X,197,WIDTH,20,true,()->command(p,"abortar"));
                if(p.over(X,197,WIDTH,20))p.tip="Cancelá la cuenta. La carga queda en el controlador.";
            }
            p.word(g,"Canal "+FrequencyView.digits(data.channel()),8,203,140,ink);
        }
    }


    static void init(PanelScreen p){
        if(p.m.kind().equals("escritorio"))p.link.init(p);
        // El arribo puede sincronizarse después de abrir la consola lunar.
        int count=p.m.kind().equals("terminal_nave")?3:Worlds.actions(p.m).size();
        if(count>1){
            for(int i=0;i<Math.min(count,5);i++){
                p.control(LIST,row(i,count),listWidth(count),count<=3?25:16);
            }
            if(count>5){
                p.control(WHEEL,ROW,15,42);
                p.control(WHEEL,ROW+46,15,42);
            }
        }
        p.control(DETAIL,177,145,19);
    }

    private static int row(int i,int count){return ROW+i*(count<=3?31:STEP);}
    private static int listWidth(int count){return count>5?130:148;}

    static void draw(PanelScreen p,GuiGraphics g){
        if(p.remote){p.link.draw(p,g);return;}
        Machine m=p.m;
        boolean moon=m.getLevel().dimension()==Orbital.MOON;
        int[] values=metrics(m.display,moon?7:8);
        if(m.kind().equals("reciclador")||m.kind().equals("esclusa")){
            support(p,g,moon?null:values);
            return;
        }
        // Sin sincronizar, el servidor reserva los datos de la red y envía ceros.
        // No confundir esa lectura privada con la ausencia de repetidores.
        boolean unsynced=m.kind().equals("escritorio")&&m.display.length>0&&m.display[0].equals("Sin frecuencia local");
        FlightWindows report=switch(m.kind()){
            case "escritorio"->unsynced?null:FlightWindows.read(m.display);
            case "puesto_radio","terminal_iss","terminal_nave"->FlightWindows.read(m.display);
            default->null;
        };
        var forecast=report==null?null:report.forecast(m.getLevel().getGameTime());
        var fuel=report==null?null:report.fuel();
        var entries=p.rows();
        int count=entries.size();
        if(p.index<0||p.index>=count){p.index=0;p.scroll=0;}
        p.scroll=Math.max(0,Math.min(p.scroll,count-5));
        if(m.kind().equals("terminal_iss")){
            station(p,g,entries,moon?null:Circuit.read(values,m.display),report,forecast);
            return;
        }
        boolean direct=moon&&m.kind().equals("terminal_nave")&&m.state.contains("directSite")&&
                m.getBlockPos().equals(BlockPos.of(m.state.getLong("directSite")).south(7));
        screen(p,g,moon,values,direct?null:fuel,direct);
        if(!direct&&report!=null&&p.over(10,28,179,18)&&p.tip.isBlank())p.tip=radioTip(report,forecast,moon);
        if(count>1)commands(p,g,entries);
        else if(m.kind().equals("cultivos"))trays(p,g,values);
        else local(p,g);
        if(count>0){
            String key=entries.get(p.index);
            Order order=order(key);
            detailHeader(p,g,order.icon,p.label(key));
            if(unsynced&&key.equals("enlace"))paragraph(p,g,"Vinculá el escritorio, la parábola y el controlador en el mismo canal.");
            else if(key.equals("analizar"))samples(p,g);
            else if(report!=null&&key.equals("enlace"))windows(p,g,report,forecast,moon);
            else if(!direct&&fuel!=null&&switch(key){
                case "activar_l01","descender","ascenso","volver_iss"->true;
                default->false;
            })budget(p,g,key,report);
            else paragraph(p,g,order.help);
            boolean desk=m.kind().equals("escritorio");
            String cost=desk?energy(40):"";
            String action=order.verb+(desk?" · "+cost:"");
            if(p.getFont().width(action)>137)action=order.verb;
            p.button(g,action,DETAIL,177,145,19,true,()->p.send(key));
            if(p.over(DETAIL,177,145,19))p.tip=p.label(key)+"\n"+order.help+(desk?"\nCosto de la orden · "+cost:"");
        }else{
            detailHeader(p,g,m.kind(),direct?"Zona de alunizaje":"Servicio local");
            paragraph(p,g,direct?"La Starship está fuera del sitio. El regreso se habilita cuando aluniza.":service(m.kind()));
            p.button(g,"Ver entradas",DETAIL,177,145,19,true,p::openStorage);
        }
        p.panel(g,8,200,301,17);
        String status=p.status();
        boolean offline=status.startsWith("Sin enlace · último tick ");
        if(status.isBlank()||status.equals("En espera")||offline){
            if(direct)status=count==0?"La Starship está fuera del sitio.":m.state.getBoolean("camp")?
                    "Descargá un módulo o elegí Luna → Tierra.":"Elegí Desplegar M-01 para instalar la base.";
            else if(moon&&switch(m.kind()){case "terminal_lunar","cultivos","banco_energia"->true;default->false;})
                status=LunarForecastView.text("hint");
            else if(unsynced)status="Revisá la frecuencia local antes de consultar la red.";
            else if(m.kind().equals("escritorio")&&m.store.fe<40)status="Conectá energía al escritorio · faltan "+energy(40-m.store.fe);
            else if(report!=null&&m.kind().equals("escritorio")&&report.repeaters()==0){
                status="Enviá un repetidor con el Falcon 9 de carga.";
            }else if(report!=null&&count>0&&entries.get(p.index).equals("enlace")){
                status="Próximos 12 min · Pasá el cursor por las barras.";
            }else status=count>1?"Elegí una orden y confirmala a la derecha.":"Usá las entradas para mover los insumos.";
        }
        p.word(g,status,13,205,291,warning(status)?AMBER:white);
        if(p.over(8,200,301,17))p.tip=status+(!direct&&report!=null?"\n"+radioTip(report,forecast,moon):"");
    }

    // Los tres renglones de texto siguen siendo útiles en partidas sin el cuarto campo.
    private static int[] metrics(String[] lines,int expected){
        return field(lines,3,expected,expected);
    }
    static int stationEnergy(String[] lines){
        var values=metrics(lines,8);
        return values==null?-1:values[3];
    }
    static int colonyEnergy(String[] lines){
        var values=metrics(lines,7);
        return values==null?-1:values[0];
    }

    private static int[] field(String[] lines,int index,int min,int max){
        if(lines.length<=index||!lines[index].startsWith("@"))return null;
        String[] raw=lines[index].substring(1).split("\\|",-1);
        if(raw.length<min||raw.length>max)return null;
        int[] values=new int[raw.length];
        try{for(int i=0;i<raw.length;i++)values[i]=Integer.parseInt(raw[i]);}
        catch(NumberFormatException invalid){return null;}
        return values;
    }

    // Las reservas pertenecen a la red de la ISS. La presión del núcleo y la del sector pueden diferir.
    private record Circuit(int oxygen,int filter,int energy,int co2,int beds,boolean core,int pressure){
        static Circuit read(int[] v,String[] lines){
            var extra=field(lines,5,3,4);
            if(v==null||v.length!=8||extra==null)return null;
            return new Circuit(v[4],v[7],v[3],extra[0],extra[2],extra[1]>0,extra.length==4?extra[3]:-1);
        }
        int seconds(){return Math.max(0,Math.min(oxygen,filter));}
        int cartridges(){return Math.max(0,oxygen-filter+1799)/1800;}
        boolean supplied(){return oxygen>0&&filter>0&&energy>0;}
        String atmosphere(){
            if(pressure==0)return "Sin presión";
            if(!supplied())return "Sin suministro";
            if(pressure>0)return "Con presión";
            return core?"Núcleo sellado":"Revisá el núcleo";
        }
        String advice(){
            if(pressure==0)return "Mantené el traje puesto. Revisá las fugas y la presurización del sector.";
            if(energy<=0)return "La red está sin energía. Revisá las alas solares y la sombra orbital.";
            if(!core)return "Revisá el sellado del núcleo. Los mamparos cerrados aíslan el sector.";
            if(oxygen<=0)return "Conectá oxígeno gaseoso a la terminal de la ISS.";
            if(filter<=0)return "Reponé filtros en la terminal de la ISS. Cada uno aporta 1.800 segundos.";
            int n=cartridges();
            if(n>0)return "Para usar todo el O₂, poné "+n+(n==1?" filtro":" filtros")+" en la terminal de la ISS.";
            if(oxygen>=24000)return "Reserva de O₂ completa. Hay filtro para todo el oxígeno almacenado.";
            return "El filtro cubre el O₂ almacenado. Reponé oxígeno gaseoso en la terminal de la ISS.";
        }
    }

    private static final String VISIT_BACK="/mek orbital estacion volver";
    private static final Order HATCH_OPEN=new Order("paracaidas","Cerrar acceso",
        "Con el traje puesto, subí con clic derecho en la escotilla norte del núcleo.");
    private static final String SECOND_SEAT="Si queda lugar, subí con clic derecho en la escotilla norte. El acceso cierra "+
        DragonBoarding.CLOSE/20+" s antes de salir.";

    private enum Port {
        VISIT, EMPTY, DOCKED, OPEN, BOARDING;
        static Port read(PanelScreen p){
            var state=p.m.state;
            if(state.getBoolean("visit"))return VISIT;
            // Al subir el piloto ya hay un vuelo reservado, pero la segunda plaza sigue accesible.
            boolean free=state.getBoolean("dragonDocked");
            if(state.contains("dragonHatch"))return free?OPEN:BOARDING;
            return free?DOCKED:EMPTY;
        }
    }

    // El contador de la campaña llega a siete entregas. El número de salas, en cambio,
    // incluye los módulos opcionales y no suma las alas solares como sala habitable.
    private static void station(PanelScreen p,GuiGraphics g,List<String> entries,Circuit c,
                                FlightWindows report,FlightWindows.Forecast forecast){
        var state=p.m.state;
        Port port=Port.read(p);
        boolean visit=port==Port.VISIT;
        boolean access=port==Port.OPEN;
        displays(p,g);
        p.word(g,"Red de la ISS",15,33,76,cyan);
        if(forecast!=null){
            String next=forecast.eclipse();
            int width=Math.min(92,p.getFont().width(next));
            p.word(g,next,186-width,33,width,forecast.sun(0)?DIM:AMBER);
            if(p.over(93,30,96,14))p.tip=radioTip(report,forecast,false);
        }
        p.rect(g,15,45,170,1,TRACK);
        if(c!=null){
            reading(p,g,"Energía",energy(c.energy),15,51,170,c.energy>0?white:AMBER);
            reading(p,g,"Oxígeno",number(c.oxygen)+" mB",15,64,170,c.oxygen>0?white:AMBER);
            reading(p,g,"Filtro",number(c.filter)+" s",15,77,170,c.filter>0?white:AMBER);
            if(p.over(12,48,177,41))p.tip="Reservas de toda la estación.\nCada persona consume 1 mB de O₂ y 1 s de filtro por segundo.\n"+c.advice();
            pressure(p,g,c,33);
            p.rect(g,198,45,105,1,TRACK);
            if(state.contains("rooms")){
                reading(p,g,"Módulos",number(state.getInt("rooms")),198,51,105,white);
                if(p.over(195,48,112,13))p.tip="Módulos instalados, sin contar las alas solares.";
            }
            reading(p,g,"Plazas",number(c.beds),198,64,105,white);
            if(p.over(195,61,112,13))p.tip="Capacidad de las literas. No indica cuántas personas hay a bordo.";
        }else p.word(g,"Esperando telemetría…",15,56,171,AMBER);
        String portStatus=switch(port){
            case VISIT -> "Visita de prueba";
            case OPEN -> "Acceso abierto";
            case BOARDING -> "Embarque activo";
            case DOCKED -> "Dragon acoplada";
            case EMPTY -> "Sin Dragon";
        };
        p.word(g,portStatus,198,77,105,visit?DIM:port==Port.EMPTY?AMBER:cyan);
        if(p.over(195,74,112,13)){
            if(access)p.tip=HATCH_OPEN.help;
            if(port==Port.BOARDING)p.tip=SECOND_SEAT;
        }
        commands(p,g,entries);
        if(c!=null){
            p.panel(g,LIST,167,148,29);
            p.word(g,"Autonomía · 1 persona",LIST+5,172,138,DIM);
            p.word(g,FlightWindows.clock(c.seconds())+" min",LIST+5,183,138,c.seconds()>120&&c.supplied()&&c.pressure>0?cyan:AMBER);
            if(p.over(LIST,167,148,29))p.tip="O₂ y filtro en minutos y segundos.\n"+
                (c.beds>1?"Con "+c.beds+" personas · "+FlightWindows.clock(c.seconds()/c.beds)+" min\n":"")+
                "Supone presión estable y energía disponible.";
        }
        String key=entries.isEmpty()?"":entries.get(p.index);
        boolean back=key.equals("volver_tierra");
        Order order=back&&access?HATCH_OPEN:order(key);
        detailHeader(p,g,order.icon,back?visit?"Fin de la visita":"Puerto de Dragon":"Soporte vital");
        if(back&&visit){
            paragraph(p,g,"El botón abre el chat. Confirmá con Enter para volver sin gastar una nave.");
            p.button(g,"Preparar regreso",DETAIL,177,145,19,true,()->{
                p.onClose();
                Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.ChatScreen(VISIT_BACK));
            });
            if(p.over(DETAIL,177,145,19))p.tip="Abrí el chat con el comando listo.\n"+VISIT_BACK;
        }else if(back&&(port==Port.EMPTY||port==Port.BOARDING)){
            boolean boarding=port==Port.BOARDING;
            paragraph(p,g,boarding?SECOND_SEAT:"El regreso se habilita cuando se acopla una Dragon de tu equipo.");
            p.panel(g,DETAIL,177,145,19);
            p.word(g,boarding?"Piloto a bordo":"Sin nave acoplada",DETAIL+6,182,133,boarding?cyan:AMBER);
        }else if(!key.isEmpty()){
            paragraph(p,g,!back&&c!=null?c.advice():order.help);
            p.button(g,order.verb,DETAIL,177,145,19,true,()->p.send(key));
            if(p.over(DETAIL,177,145,19))p.tip=back&&access?"Cerrá la escotilla de Dragon para interrumpir el embarque.":order.help;
        }
        // Las consultas de servidor quedan guardadas en la máquina. No presentar como
        // actual una cifra de filtro o una denegación de viaje de una sesión anterior.
        String status;
        boolean alert=c!=null&&(!c.core||c.pressure==0||!c.supplied());
        if(alert)status="Usá el traje EVA · "+(c.pressure==0?"sector sin presión":!c.core?"revisá el sellado del núcleo":
                c.energy<=0?"red eléctrica agotada":c.oxygen<=0?"sin oxígeno":"filtro agotado");
        else if(visit&&back)status="Visita · "+VISIT_BACK;
        else if(back&&access)status="El desacople comienza "+DragonBoarding.COUNTDOWN/20+" s después de subir.";
        else if(back&&port==Port.BOARDING)status="ISS → Tierra · cada pasajero sube por separado.";
        else if(back)status=port==Port.DOCKED?"ISS → Tierra · el botón abre la escotilla norte.":"Puerto libre · llegá en Dragon desde la Tierra.";
        else if(c!=null)status="Por persona y segundo · 1 mB de O₂ y 1 s de filtro";
        else status="Esperando datos del hábitat.";
        p.panel(g,8,200,301,17);
        p.word(g,status,13,205,291,alert?AMBER:white);
        if(p.over(8,200,301,17))p.tip=status+(report==null?"":"\n"+radioTip(report,forecast,false));
    }

    private static void support(PanelScreen p,GuiGraphics g,int[] values){
        boolean eva=p.m.kind().equals("esclusa");
        var circuit=Circuit.read(values,p.m.display);
        String key=eva?"ver_eva":"circuito";
        var action=order(key);
        displays(p,g);
        if(eva)airlock(p,g,circuit);
        else if(circuit!=null)recycler(p,g,circuit);
        else{
            p.word(g,"Circuito de la ISS",15,35,171,cyan);
            p.word(g,"Sin telemetría",15,57,171,AMBER);
            local(p,g);
            detailHeader(p,g,"iss_reciclaje","Mantenimiento");
            paragraph(p,g,"Pedí una lectura para comprobar la conexión con el hábitat.");
        }
        if(p.rows().contains(key)){
            p.button(g,action.verb,DETAIL,177,145,19,true,()->p.send(key));
            if(p.over(DETAIL,177,145,19))p.tip=action.help;
        }else p.button(g,"Ver entradas",DETAIL,177,145,19,true,p::openStorage);
        // Un resultado de «Comprobar traje» describe a quien pulsó, no necesariamente
        // a la persona que tiene abierta la consola ahora. Usar lecturas actuales.
        String status;
        if(circuit==null)status="Sin datos del circuito de la ISS";
        else if(circuit.pressure==0)status="Sector sin presión · usá el traje EVA";
        else if(!circuit.supplied())status=circuit.energy<=0?"Red eléctrica agotada":circuit.oxygen<=0?"Sin oxígeno en la red":"Reponé un filtro en la terminal de la ISS.";
        else if(eva)status="ISS · O₂ "+number(circuit.oxygen)+" mB · filtro "+number(circuit.filter)+" s";
        else status="Por persona y segundo · 1 mB de O₂ y 1 s de filtro";
        p.panel(g,8,200,301,17);
        p.word(g,status,13,205,291,circuit==null||circuit.pressure==0||!circuit.supplied()?AMBER:white);
        if(p.over(8,200,301,17))p.tip=status;
    }

    private static void pressure(PanelScreen p,GuiGraphics g,Circuit c,int y){
        int color=c!=null&&c.pressure>0&&c.supplied()&&c.core?cyan:AMBER;
        p.word(g,c==null?"Sin lectura":c.atmosphere(),198,y,105,color);
        if(p.over(195,y-3,112,15)&&c!=null){
            p.tip="Núcleo · "+(c.core?"sellado":"revisar presión")+"\nSector local · "+
                (c.pressure<0?"sin lectura":c.pressure==0?"sin presión":"presurizado")+
                "\nPara respirar también hacen falta O₂, energía y filtro.";
        }
    }

    private static void recycler(PanelScreen p,GuiGraphics g,Circuit c){
        p.word(g,"Reservas de la ISS",15,34,171,cyan);
        int scale=Math.max(1,Math.max(c.oxygen,c.filter));
        for(int i=0;i<2;i++){
            int y=53+i*20,value=i==0?c.oxygen:c.filter;
            p.word(g,i==0?"O₂":"Filtro",15,y,31,DIM);
            gauge(p,g,Scale.RESERVE,48,y,value,scale);
            int color=value<=120?AMBER:value==c.seconds()?white:DIM;
            right(p,g,number(value)+(i==0?" mB":" s"),186,y,62,color);
            if(p.over(12,y-3,177,15))p.tip="Duración relativa de las dos reservas.\nEl suministro más corto limita el tiempo disponible.\n"+
                (i==0?"O₂ gaseoso · "+number(value)+" / 24.000 mB":"Filtrado · "+number(value)+" s. Un recambio suma 1.800 s.");
        }
        p.word(g,"Reserva · 1 pers.",198,34,104,DIM);
        p.word(g,FlightWindows.clock(c.seconds())+" min",198,53,104,c.seconds()>120&&c.energy>0&&c.pressure>0?cyan:AMBER);
        if(p.over(195,30,112,40))p.tip="Reserva de O₂ y filtro en minutos y segundos.\n"+
            (c.beds>1?"Con "+c.beds+" personas · "+FlightWindows.clock(c.seconds()/c.beds)+" min\n":"")+
            "Supone presión estable y energía disponible.";
        pressure(p,g,c,76);
        p.word(g,"Red de la ISS",8,101,147,ink);
        serviceRow(p,g,"iss_energia","Red · "+energy(c.energy),118);
        if(p.over(8,118,147,20))p.tip="Reserva eléctrica de la ISS. Para consultar la carga local de la máquina, revisá las entradas.";
        serviceRow(p,g,"iss_reciclaje","CO₂ · "+number(c.co2),144);
        if(p.over(8,144,147,20))p.tip="CO₂ acumulado por la respiración de la tripulación.";
        serviceRow(p,g,"iss_habitat","Plazas · "+number(c.beds),170);
        if(p.over(8,170,147,20))p.tip="Capacidad instalada. El consumo depende de la tripulación presente.";
        detailHeader(p,g,"iss_reciclaje","Mantenimiento");
        paragraph(p,g,c.advice());
    }

    private static void serviceRow(PanelScreen p,GuiGraphics g,String key,String text,int y){
        p.icon(g,key,1,9,y);
        p.word(g,text,30,y+4,125,soft);
    }

    private static void airlock(PanelScreen p,GuiGraphics g,Circuit circuit){
        var player=Minecraft.getInstance().player;
        int worn=0;
        for(int i=0;i<EVA.length;i++){
            int x=13+i*44;
            String key=Plans.suits.get(i);
            boolean present=player!=null&&player.getItemBySlot(EVA[i]).is(Orbital.item(key));
            if(present)worn++;
            slot(p,g,key,1,x+5,50);
            p.word(g,present?"✓":"×",x+24,54,11,present?cyan:AMBER);
            p.word(g,PARTS[i],x+19-p.getFont().width(PARTS[i])/2,76,42,present?white:AMBER);
            if(p.over(x,45,42,43))p.tip=Orbital.item(key).getDescription().getString()+"\n"+(present?"Pieza equipada":"Falta equipar esta pieza");
        }
        p.word(g,"Equipo EVA · "+worn+"/4",15,33,170,worn==4?cyan:AMBER);
        var chest=player==null?null:player.getItemBySlot(EquipmentSlot.CHEST);
        Gear pack=chest!=null&&chest.getItem() instanceof Gear gear&&gear.eva&&gear.getEquipmentSlot()==EquipmentSlot.CHEST?gear:null;
        var tag=pack==null?null:chest.getTag();
        int oxygen=tag==null?0:Math.max(0,Math.min(tag.getInt("o2"),pack.o2Capacity()));
        int fe=tag==null?0:Math.max(0,Math.min(tag.getInt("fe"),pack.energyCapacity()));
        int filter=pack==null?0:Gear.remainingFilter(tag);
        int draw=player==null?20:Gear.drain(player);
        boolean sealed=player!=null&&Gear.eva(player);
        int reserve=sealed?Gear.autonomy(oxygen,fe,filter,draw):0;
        p.word(g,"Autonomía EVA",198,33,104,DIM);
        p.word(g,sealed?FlightWindows.clock(reserve)+" min":"Sin sellar",198,52,104,reserve>120?cyan:AMBER);
        if(p.over(195,29,112,40))p.tip="Tiempo exterior según O₂, filtro y batería.\nConsumo del traje · "+energy(draw)+" por segundo.";
        pressure(p,g,circuit,76);
        p.word(g,"Mochila EVA",8,101,147,ink);
        if(pack==null)p.word(g,"Sin pechera EVA",8,125,147,0xff8a3417);
        else{
            packRow(p,g,"Oxígeno",oxygen,pack.o2Capacity(),false,118);
            packRow(p,g,"Filtro",filter,Gear.FILTER_SECONDS,false,144);
            packRow(p,g,"Batería",fe,pack.energyCapacity(),true,170);
        }
        detailHeader(p,g,"eva_casco","Antes de salir");
        String advice=!sealed?"Equipá las cuatro piezas EVA. Las marcadas en naranja faltan o son de cabina.":
            filter==0?"Llevá un filtro en el inventario. Mayús y clic derecho en la terminal con la mano vacía.":
            reserve==0?"Con la mano vacía, hacé Mayús y clic derecho en la terminal de la ISS para recargar.":
            circuit==null?"Sin datos del sector. Revisá el circuito antes de abrir la puerta.":
            !circuit.core||circuit.pressure==0||!circuit.supplied()?"Revisá el aire del refugio antes de salir. Mantené el traje puesto.":
            reserve<=120?"Quedan dos minutos o menos. Reponé las reservas antes de salir.":
            "Llevá el cable de anclaje en el inventario. Hacé clic derecho en un pasamanos exterior.";
        paragraph(p,g,advice);
    }

    private static void packRow(PanelScreen p,GuiGraphics g,String name,int value,int capacity,boolean battery,int y){
        p.word(g,name,8,y,65,soft);
        String text=battery?energy(value):number(value)+" s";
        right(p,g,text,155,y,78,value==0?0xff76270e:ink);
        gauge(p,g,battery?Scale.BATTERY:Scale.PACK,8,y+11,value,capacity);
        if(p.over(8,y-2,147,21))p.tip=name+" · "+(battery?energy(value,capacity):number(value)+" / "+number(capacity)+" s");
    }

    private static void samples(PanelScreen p,GuiGraphics g){
        for(int i=0;i<SAMPLES.length;i++){
            String key=SAMPLES[i],name=Orbital.item(key).getDescription().getString();
            int have=p.m.store.count(key),y=116+i*19;
            slot(p,g,key,1,TEXT,y);
            p.word(g,name,TEXT+19,y+4,96,white);
            right(p,g,have>0?"1/1":"0/1",304,y+4,19,have>0?cyan:AMBER);
            if(p.over(DETAIL,y,145,18))p.tip=name+" · "+number(have)+" en las entradas\nEl análisis consume una unidad.";
        }
    }

    private static void screen(PanelScreen p,GuiGraphics g,boolean moon,int[] v,FlightWindows.Fuel fuel,boolean direct){
        var m=p.m;
        String kind=m.kind();
        String name=switch(kind){
            case "escritorio" -> "Control de Tierra";
            case "puesto_radio" -> moon?"Radio lunar":"Radio orbital";
            case "terminal_nave" -> direct?"Starship · Luna":moon?"Cápsula en superficie":"Starship · órbita lunar";
            case "terminal_lunar" -> "Colonia lunar";
            case "cultivos" -> "Ciclo de cultivo";
            case "garaje_lunar" -> "Flota de superficie";
            case "planta_lunar" -> "Tratamiento de hielo";
            case "banco_energia" -> "Reserva de la base";
            case "baliza_rv" -> "Baliza del RV-01";
            default -> moon?"Base lunar":"Servicios de la ISS";
        };
        displays(p,g);
        if(kind.equals("escritorio")&&m.getLevel().dimension()==Level.OVERWORLD){
            p.word(g,"Tierra",15,33,62,cyan);
            p.button(g,"Misión remota",80,28,106,15,true,()->p.link.open(p));
            if(p.over(80,28,106,15))p.tip="Controlá el lanzamiento por frecuencia.\nEl piloto automático vuela sin tripulantes.";
        }else p.word(g,name,15,33,171,cyan);
        p.rect(g,15,45,170,1,TRACK);
        String[] lines=m.display;
        if(direct){
            boolean landed=m.state.getBoolean("directLanded");
            lines=new String[]{landed?"Alunizaje directo":"Sin nave en superficie",
                    m.state.getBoolean("camp")?"Campamento instalado":landed?"Desplegá la base M-01":"Sin campamento",
                    landed?"Regreso · Luna → Tierra":"Retorno en espera"};
            if(p.over(10,46,179,44))
                p.tip="Sitio de alunizaje · "+BlockPos.of(m.state.getLong("directSite")).toShortString();
        }else if(fuel!=null&&kind.equals("terminal_nave")){
            lines=new String[]{"Starship · "+fuel.lots()+" lotes","Ascenso · "+fuel.ascent()+" lotes aparte",
                "Retorno a la ISS · 24 lotes"};
        }else if(v!=null&&!moon&&kind.equals("terminal_nave")){
            lines=new String[]{"Metano · "+number(v[5])+" mB","Oxígeno líquido · "+number(v[6])+" mB",
                "Disponibles · "+Math.min(v[5],v[6])/1000+" lotes"};
        }else if(v!=null&&moon){
            lines=new String[]{"Red · "+energy(v[0]),"Agua · "+number(v[3])+" mB",
                  kind.equals("cultivos")||v[6]>0?"O₂ · "+number(v[1])+" mB":"Bandejas · "+v[4]+"/8 · "+v[5]+"/180 s"};
        }else if(v!=null){
            lines=new String[]{"Radio "+v[0]+" · ISS "+v[1]+"/7 · RV "+v[2]+"/3",
                    "Red ISS · "+energy(v[3]),lines[2]};
            if(p.over(10,46,179,44))p.tip="Oxígeno de la ISS · "+number(v[4])+" mB\n"+String.join("\n",lines);
        }else if(lines.length>=2&&lines[1].startsWith("Tick ")){
            lines=new String[]{"Sin enlace orbital",lastContact(lines[1],m.getLevel().getGameTime()),"Consultá la cobertura"};
        }
        if(lines.length==0||lines[0].isBlank())p.word(g,"Sin lectura",15,53,171,AMBER);
        for(int i=0;i<Math.min(3,lines.length);i++){
            String line=lines[i];
            p.word(g,line,15,51+i*13,170,warning(line)?AMBER:white);
        }
        if(fuel!=null&&kind.equals("terminal_nave")){
            meter(p,g,34,"CH₄ · "+fuel.methane()/1000+"/96",fuel.methane(),96000);
            meter(p,g,62,"LOX · "+fuel.lox()/1000+"/96",fuel.lox(),96000);
            if(p.over(9,46,182,45)||p.over(194,28,114,63))p.tip=fuelTip(fuel);
        }else if(kind.equals("escritorio")&&m.getLevel().dimension()==Level.OVERWORLD){
            radio(p,g);
        }else if(v!=null&&moon){
            if(direct){
                meter(p,g,34,"Base · O₂ "+number(v[1]),v[1],24000);
                meter(p,g,62,"Filtro · "+number(v[2])+" s",v[2],1800);
                if(p.over(195,30,112,60))p.tip="Reservas del campamento lunar\nO₂ · "+number(v[1])+" mB\nFiltro · "+number(v[2])+" s";
            }else if(kind.equals("cultivos")){
                meter(p,g,34,"Bandejas "+v[4]+"/8",v[4],8);
                meter(p,g,62,"Cultivo "+v[5]+"/180 s",v[5],180);
            }else if(kind.equals("garaje_lunar")){
                meter(p,g,34,"Una recarga",v[0],100000);
                if(p.over(198,32,106,24))p.tip="Red de la base · "+energy(v[0])+"\nUna batería vacía necesita "+energy(100000)+".";
                meter(p,g,62,"O₂ · "+number(v[1]),v[1],24000);
            }else if(kind.equals("banco_energia")){
                p.word(g,LunarForecastView.text("energyLabel"),198,33,106,DIM);
                p.word(g,energy(v[0]),198,46,106,v[0]>0?cyan:AMBER);
                if(p.over(198,32,106,24))p.tip=LunarForecastView.text("gridHelp");
                meter(p,g,62,"O₂ · "+number(v[1]),v[1],24000);
            }else{
                meter(p,g,34,"Filtro · "+number(v[2])+" s",v[2],1800);
                if(p.over(198,32,106,24))p.tip="Filtro de la base · "+number(v[2])+" s\nUna carga aporta 1.800 segundos.";
                if(v[6]>0){
                    meter(p,g,62,"Ensayo · "+v[6]+" s",120-v[6],120);
                    if(p.over(198,60,106,24))p.tip="Ensayo de autonomía · "+(120-v[6])+" / 120 s\nQuedan "+v[6]+" s.";
                }
                else meter(p,g,62,"O₂ · "+number(v[1]),v[1],24000);
            }
        }else if(v!=null&&kind.equals("terminal_nave")){
            meter(p,g,34,"CH₄ · "+v[5]/1000+"/96",v[5],96000);
            meter(p,g,62,"LOX · "+v[6]/1000+"/96",v[6],96000);
            if(p.over(198,32,106,54))p.tip="Metano · "+number(v[5])+" mB\nOxígeno líquido · "+number(v[6])+" mB\nUn lote usa 1.000 mB de cada uno.";
        }else if(v!=null){
            meter(p,g,34,"Base ISS · "+v[1]+"/7",v[1],7);
            if(p.over(198,32,106,24))p.tip="Entregas de la estación básica · "+v[1]+" de 7.\nLas ampliaciones figuran en la terminal de la ISS.";
            meter(p,g,62,"Filtro · "+number(v[7])+" s",v[7],1800);
            if(p.over(198,60,106,24))p.tip="Filtro de la ISS · "+number(v[7])+" s\nUna carga aporta 1.800 segundos.";
        }else{
            meter(p,g,34,"Local · "+energy(m.store.fe),m.store.fe,m.upgrades.capacity());
            if(p.over(198,32,106,24))p.tip=energy(m.store.fe,m.upgrades.capacity());
            meter(p,g,62,"O₂ · "+number(m.store.gas[0])+" mB",m.store.gas[0],Stores.GAS);
        }
    }

    private static String radioTip(FlightWindows r,FlightWindows.Forecast f,boolean moon){
        return r.status(f,moon)+" · "+r.repeaters()+(r.repeaters()==1?" repetidor\n":" repetidores\n")+
            "Radio terrestre · "+energy(r.groundFE())+"\nSatélites · "+energy(r.satelliteFE())+"\n"+
            f.coverage()+" · "+f.eclipse()+"\n"+(r.demo()&&r.linked()?"La prueba mantiene el enlace activo.":
            "Las ventanas indican visibilidad. El enlace requiere energía.");
    }

    private static void windows(PanelScreen p,GuiGraphics g,FlightWindows r,FlightWindows.Forecast f,boolean moon){
        boolean linked=r.linked()&&(!moon||r.l01());
        p.word(g,r.status(f,moon),TEXT,117,WIDTH,linked?cyan:AMBER);
        p.word(g,f.coverage(),TEXT,129,WIDTH,white);
        p.word(g,f.eclipse()+" · ISS",TEXT,141,WIDTH,white);
        if(p.over(DETAIL,116,145,36))p.tip=radioTip(r,f,moon);
        // Doce minutos a seis segundos por píxel. Cada tramo es una predicción de visibilidad.
        for(int i=0;i<2;i++){
            int y=152+i*11;
            p.word(g,i==0?"Red":"Sol",167,y,18,DIM);
            p.rect(g,186,y+1,120,7,TRACK);
            int start=-1;
            for(int x=0;x<=120;x++){
                boolean lit=x<120&&(i==0?f.visible(x*6):f.sun(x*6));
                if(lit&&start<0)start=x;
                if(!lit&&start>=0){
                    p.rect(g,186+start,y+2,x-start,5,i==0?cyan:AMBER);
                    start=-1;
                }
            }
        }
        if(p.over(186,152,120,23)){
            int offset=(p.mx-186)*6;
            p.tip="En "+FlightWindows.clock(offset)+" · pronóstico orbital\n"+
                (f.visible(offset)?"Con cobertura":"Fuera de cobertura")+" · "+(f.sun(offset)?"Sol en la ISS":"Eclipse en la ISS")+
                "\nLa energía puede cambiar el enlace.";
        }
    }

    private static String fuelTip(FlightWindows.Fuel fuel){
        return "CH₄ · "+number(fuel.methane())+" mB\nLOX · "+number(fuel.lox())+" mB\n"+
            "1 lote usa 1.000 mB de cada líquido.\nAscenso · "+fuel.ascent()+" lotes aparte en la cápsula.";
    }

    private static void budget(PanelScreen p,GuiGraphics g,String key,FlightWindows r){
        var fuel=r.fuel();
        int lots=fuel.lots();
        p.word(g,"Lotes de la Starship",TEXT,117,WIDTH,DIM);
        for(int i=0;i<PLAN.length;i++){
            int x=TEXT+36*i;
            boolean current=lots==PLAN[i]&&fuel.milestone()==PLAN[i];
            p.rect(g,x,129,27,15,current?deep:TRACK);
            p.word(g,""+PLAN[i],x+8,133,16,current?cyan:white);
            if(i<3)p.word(g,"→",x+28,133,8,DIM);
        }
        String cost,after;
        switch(key){
            case "activar_l01" -> {
                cost=r.l01()?"L-01 en órbita":"Desplegá L-01";
                after="Luego bajá en cápsula";
            }
            case "descender" -> {
                cost="Bajar 12 + subir 12";
                after=fuel.transferred()?"Cápsula transferida":!r.l01()?"Activá L-01":lots<24?"Faltan lotes":"Quedan "+(lots-24)+" en la nave";
            }
            case "ascenso" -> {
                cost="Cápsula · "+fuel.ascent()+" / 12";
                after="Nave sin cambios";
            }
            default -> {
                cost="Regreso · 24 lotes";
                after=fuel.ascent()>0?"Esperá la cápsula":lots<24?"Faltan lotes":"Quedan "+(lots-24)+" de reserva";
            }
        }
        p.word(g,cost,TEXT,149,WIDTH,white);
        p.word(g,after,TEXT,161,WIDTH,warning(after)?AMBER:DIM);
        if(p.over(DETAIL,115,145,61))p.tip="Plan · lotes en la Starship\nIda −36 · cápsula −24 · vuelta −24\n"+
            "Reserva final prevista · 12 lotes\n"+fuelTip(fuel);
    }

    private static void meter(PanelScreen p,GuiGraphics g,int y,String text,int value,int max){
        p.word(g,text,198,y,105,value<=0?AMBER:DIM);
        gauge(p,g,Scale.TANK,198,y+12,value,max);
        if(p.over(198,y-2,106,24))p.tip=text+"\n"+number(value)+" / "+number(max);
    }

    private static void radio(PanelScreen p,GuiGraphics g){
        var m=p.m;
        var state=m.state;
        String dish=state.contains("freqDish")?net.minecraft.core.BlockPos.of(state.getLong("freqDish")).toShortString():"Sin vincular";
        boolean antenna=state.contains("freqDish"),sky=state.getBoolean("dishSky");
        boolean linked=state.getBoolean("linked"),active=linked&&sky&&state.getBoolean("dishActive");
        p.word(g,"Parabólica",198,33,105,cyan);
        p.icon(g,"escritorio",1,200,48);
        p.icon(g,"parabola",1,284,48);
        String rate=energy(active?Frequencies.TRACK_FE/20:0)+"/t";
        p.word(g,rate,250-Math.min(31,p.getFont().width(rate)/2),50,62,active?cyan:DIM);
        p.rect(g,218,62,64,2,active?cyan:linked&&sky?DIM:AMBER);
        String status=!antenna?"Falta antena":!sky?"Cielo tapado":!linked?"Sincronizar":active?"Seguimiento":
                !state.getBoolean("dishPowered")?"Sin energía":"En espera";
        p.word(g,status,198,76,105,active?cyan:linked&&sky&&state.getBoolean("dishPowered")?white:AMBER);
        if(p.over(194,28,114,63))p.tip="Parabólica · "+dish+"\nPie · "+energy(state.getInt("dishFE"))+
            "\nCable universal en un lateral del pie.\nLa reserva del escritorio cubre faltantes."+
            "\nSeguimiento · "+energy(Frequencies.TRACK_FE)+"/s. En espera · "+energy(0)+".";
    }

    private static void commands(PanelScreen p,GuiGraphics g,List<String> entries){
        int n=entries.size();
        p.word(g,"Órdenes",LIST,97,82,ink);
        if(n>5){
            right(p,g,(p.scroll+1)+"–"+(p.scroll+5)+" / "+n,156,97,63,soft);
            p.scrollZone(LIST,ROW,148,88);
            if(p.scroll>0)p.button(g,"▲",WHEEL,ROW,15,42,false,()->p.move(-5));
            if(p.scroll+5<n)p.button(g,"▼",WHEEL,ROW+46,15,42,false,()->p.move(5));
            if(p.over(WHEEL,ROW,15,88))p.tip="Usá la rueda para ver más órdenes.";
        }
        for(int i=0;i<5&&p.scroll+i<n;i++){
            int selected=p.scroll+i,y=row(i,n),h=n<=3?25:16;
            String k=entries.get(selected);
            String label=p.label(k),help=order(k).help;
            if(k.equals("volver_tierra")){
                switch(Port.read(p)){
                    case VISIT -> {label="Finalizar visita";help="Usá "+VISIT_BACK+" para regresar sin gastar una nave.";}
                    case EMPTY -> {label="Puerto de Dragon";help="No hay una Dragon disponible para el regreso.";}
                    case OPEN -> help=HATCH_OPEN.help;
                    case BOARDING -> help=SECOND_SEAT;
                    case DOCKED -> {}
                }
            }
            p.button(g,caption(p,label,listWidth(n)),LIST,y,listWidth(n),h,p.index==selected,()->p.index=selected);
            if(p.over(LIST,y,listWidth(n),h))p.tip=label+"\n"+help;
        }
    }

    private static void trays(PanelScreen p,GuiGraphics g,int[] v){
        p.word(g,"Bandejas instaladas",8,99,148,ink);
        if(v!=null){
            for(int i=0;i<8;i++){
                int x=13+35*(i%4),y=114+24*(i/4);
                p.panel(g,x,y,30,21);
                if(i<v[4])p.icon(g,"raices",1,x+7,y+2);
                else p.word(g,""+(i+1),x+12,y+7,12,DIM);
                if(p.over(x,y,30,21))p.tip="Bandeja "+(i+1)+(i<v[4]?" · instalada":" · sin lecho de raíces");
            }
        }else p.word(g,"Sin lectura",12,128,141,soft);
        p.word(g,"Lechos en depósito",8,169,147,soft);
        p.word(g,number(p.m.store.count("raices")),8,183,147,ink);
    }

    private static void local(PanelScreen p,GuiGraphics g){
        var store=p.m.store;
        p.word(g,"Reserva local",8,102,147,ink);
        String[] keys={"bateria","tanque_gas","filtro"};
        String[] levels={energy(store.fe),number(store.gas[0])+" mB O₂",number(store.count("filtro"))+" filtros"};
        for(int i=0;i<3;i++){
            p.icon(g,keys[i],1,10,120+25*i);
            p.word(g,levels[i],31,125+25*i,124,soft);
        }
    }

    private static String lastContact(String line,long now){
        try{
            long tick=Long.parseLong(line.substring("Tick ".length()));
            if(tick<=0)return "Esperando la primera señal";
            long seconds=Math.max(0,now-tick)/20;
            return "Última señal hace "+(seconds<60?seconds+" s":number(seconds/60)+" min");
        }catch(NumberFormatException invalid){return "Última señal desconocida";}
    }
    private static boolean warning(String text){
        return text.startsWith("Sin ")||text.startsWith("Falta")||text.startsWith("Revisá")||text.startsWith("Conectá");
    }
    private static void wrapped(PanelScreen p,GuiGraphics g,String rest,int x,int y,int width,int rows,int step,int first){
        for(int i=0;i<rows&&!rest.isEmpty();i++){
            String line=p.getFont().plainSubstrByWidth(rest,width);
            if(line.length()<rest.length()&&line.lastIndexOf(' ')>0&&rest.charAt(line.length())!=' ')
                line=line.substring(0,line.lastIndexOf(' '));
            p.word(g,i==rows-1?rest:line,x,y+i*step,width,i==0?first:white);
            rest=rest.substring(line.length()).stripLeading();
        }
    }
    private static void paragraph(PanelScreen p,GuiGraphics g,String help){
        wrapped(p,g,help,TEXT,118,WIDTH,5,11,warning(help)?AMBER:white);
        if(p.over(DETAIL,115,145,61))p.tip=help;
    }

    private record Order(String icon,String verb,String help){}
    private static Order order(String k){
        return switch(k){
            case "enlace" -> new Order("repetidor","Consultar red","Consultá la ruta de radio. Si perdés cobertura, revisá la energía y los repetidores.");
            case "muestra1","muestra2","muestra3" -> new Order("rv01","Enviar RV-01","Esperá a que el rover llegue antes de elegir otro punto.");
            case "informe" -> new Order("baliza","Validar informe","Relevá tres puntos distintos con el RV-01 y transmití las mediciones con cobertura.");
            case "mapa" -> new Order("rv01","Ver historial","Leé en el chat las muestras que registró el rover.");
            case "observar" -> new Order("telescopio","Observar","Usá el telescopio orbital. La lectura queda en el chat.");
            case "imagen" -> new Order("espia","Solicitar vista","El mapa de la zona de lanzamiento aparece en el chat.");
            case "pulso" -> new Order("pulso_ficticio","Emitir pulso","Activá la unidad de luz orbital. Después de cada uso tarda dos horas en recargarse.");
            case "espectro" -> new Order("radio_lunar","Escuchar","Escuchá el espectro de radio desde este puesto.");
            case "regreso_directo" -> new Order("eva_casco","Volver en Starship","Revisá el traje EVA y despejá la rampa. La Starship vuelve directo a la Tierra.");
            case "volver_tierra" -> new Order("paracaidas","Abrir acceso","Subí por la escotilla norte del núcleo con clic derecho. Tenés "+DragonBoarding.COUNTDOWN/20+" s para cancelar.");
            case "revisar" -> new Order("iss_habitat","Revisar hábitat","Consultá las plazas de la estación y los segundos de filtro que quedan.");
            case "activar_l01" -> new Order("l01","Activar L-01","Desplegá el repetidor lunar antes de bajar en la cápsula.");
            case "descender" -> new Order("capsula","Alunizar","Equipá el traje EVA. La cápsula reserva 12 lotes para bajar y 12 para subir.");
            case "volver_iss" -> new Order("iss_centro","Volver a la ISS","Esperá la cápsula. La vuelta consume 24 lotes y funciona sin enlace.");
            case "ascenso" -> new Order("capsula","Ascender","Volvé en la cápsula hasta la Starship en órbita lunar. Usás los 12 lotes reservados.");
            case "desplegar" -> new Order("m01","Desplegar M-01","Dejá libre el área al norte del sitio de alunizaje para la base y su esclusa.");
            case "descargar" -> new Order("palet","Descargar carga","Instalá la ampliación entregada desde la Tierra. Verificá que haya espacio libre.");
            case "analizar" -> new Order("lunar_regolith","Analizar muestras","Poné en las entradas una unidad de regolito lunar, una de brecha de impacto y una de megarregolito.");
            case "circuito" -> new Order("iss_reciclaje","Revisar circuito","Pedí al servidor el estado actual del suministro de aire de la ISS.");
            case "ver_eva" -> new Order("eva_casco","Comprobar traje","Pedí una revisión del equipo EVA. Esta consulta no abre la puerta.");
            case "cimientos" -> new Order("cimiento","Instalar cimientos","Tras el análisis, colocá cuatro cimientos en las entradas para instalar la base.");
            case "ensayo" -> new Order("bateria","Iniciar ensayo",LunarForecastView.text("testPower",energy(7200000)));
            case "independizar" -> new Order("nodo_lunar","Certificar colonia","Instalá el nodo lunar, completá el ensayo y verificá el enlace.");
            case "avisar" -> new Order("radio_lunar","Transmitir","Usá el módulo lunar de radio con cobertura para contactar a Tierra.");
            case "desacoplar" -> new Order("m01","Retirar M-01","Certificá la colonia antes de retirar M-01. La red pierde hasta "+energy(1200000)+" de reserva.");
            case "plantar" -> new Order("raices","Instalar bandeja","Usá un lecho de raíces por bandeja. Necesitás luz, agua, energía y CO₂.");
            case "recargar" -> new Order("r01","Cargar flota","Acercá los vehículos del equipo al garaje. La recarga usa energía de la base.");
            default -> new Order("manual","Confirmar","Enviá la orden seleccionada al equipo.");
        };
    }

    private static String service(String kind){
        return switch(kind){
            case "planta_lunar" -> "Ingresá hielo lunar para obtener agua en la base. Mantené más de "+energy(1000000)+" en la red.";
            case "banco_energia" -> LunarForecastView.text("gridHelp");
            case "baliza_rv" -> "Conectá energía. Hacé Mayús + clic con la mano vacía. Alcance de carga del RV-01 · 32 m.";
            default -> "Usá el depósito local para revisar los insumos de este equipo.";
        };
    }
}
