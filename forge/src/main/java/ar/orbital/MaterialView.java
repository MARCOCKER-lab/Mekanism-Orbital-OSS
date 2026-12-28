package ar.orbital;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

import static ar.orbital.PanelScreen.*;

/** El primer clic abre la previsión local. Sólo Confirmar envía la orden al servidor. */
final class MaterialView {
    static final String HINT="Revisá qué piezas pasarían de tu inventario al depósito.\nAntes de moverlas, vas a poder confirmar o volver.";
    private static final int ROWS=5, MUTED=0xffb5cfc4, AMBER=0xffffbd83, ALT=0x208bb5a5;
    private final Plans.Job job;
    private final Inventory source;
    interface Guide {
        void draw(PanelScreen p,GuiGraphics g);
        default void turn(int n){}
    }
    final Guide guide;
    static String tr(String id,Object... args){
        return Component.translatable("mekorbital.plan."+id,args).getString();
    }
    private record Row(String id,int required,int stored,int carried,int moving) {
        int missing(){return Math.max(0,required-stored);}
        int pending(){return Math.max(0,missing()-moving);}
        int toMake(){return Math.max(0,missing()-carried);}
        boolean blocked(){return moving<Math.min(missing(),carried);}
    }
    private List<Row> rows=List.of(),shortages=List.of();
    private int page,total,pending,required;
    private boolean blocked,changed,onlyMissing,byMachine;
    private List<Row> grouped=List.of();
    private long tick=Long.MIN_VALUE;

    MaterialView(Plans.Job job,Inventory source){
        this.job=job;this.source=source;this.guide=null;
    }
    private MaterialView(Guide guide){
        this.job=null;this.source=null;this.guide=guide;
    }

    static void init(PanelScreen p){
        LayerPlan.init(p);
        OxygenFlow.init(p);
        p.control(8,46,111,15);
        p.control(242,86,65,15);
        p.control(8,163,20,15);
        p.control(85,163,20,15);
        p.control(111,163,96,15);
        p.control(213,163,96,15);
        p.control(8,198,110,19);
        p.control(123,198,186,19);
    }

    static void planLink(PanelScreen p,GuiGraphics g,String group){
        if(!Frames.shapes.containsKey(group)){
            p.word(g,tr("structure"),8,49,110,ink);return;
        }
        p.button(g,tr("layers"),8,46,111,15,false,()->p.materials=new MaterialView(new LayerPlan(p.m,group)));
        if(p.over(8,46,111,15))p.tip=tr("layers_hint");
    }

    static void oxygenLink(PanelScreen p,GuiGraphics g){
        p.word(g,tr("meters"),161,89,79,MUTED);
        p.button(g,tr("oxygen"),242,86,65,15,true,()->p.materials=new MaterialView(new OxygenFlow()));
        if(p.over(242,86,65,15))p.tip=tr("oxygen_hint");
    }

    private List<Row> visible(){
        return byMachine?grouped:onlyMissing?shortages:rows;
    }
    void turn(int n){
        if(guide!=null){guide.turn(n);return;}
        page=Math.max(0,Math.min((visible().size()-1)/ROWS,page+n));
    }

    private void calculate(Machine m){
        tick=m.getLevel().getGameTime();
        // Mismo orden, límites de pila y reglas de inserción que la entrega real.
        // La barra rápida está incluida en items, las armaduras y la otra mano quedan fuera.
        var copies=source.items.stream().map(ItemStack::copy).toList();
        var inputs=new ItemStackHandler(27);
        for(int i=0;i<27;i++)inputs.setStackInSlot(i,m.store.inventory.getStackInSlot(i).copy());
        total=Machine.transferInputs(job,copies,inputs);
        var next=new ArrayList<Row>();
        pending=required=0;
        blocked=false;
        for(var e:job.needs().entrySet()){
            String key=e.getKey();
            var item=Orbital.item(key);
            int carried=0,moved=0;
            for(int i=0;i<source.items.size();i++){
                var original=source.items.get(i);
                if(!original.is(item)||!Stores.material(original))continue;
                carried+=original.getCount();
                moved+=original.getCount()-copies.get(i).getCount();
            }
            var row=new Row(key,e.getValue(),m.store.count(key),carried,moved);
            next.add(row);
            pending+=row.pending();
            required+=row.required();
            if(row.blocked())blocked=true;
        }
        if(!rows.equals(next)){
            changed=!rows.isEmpty();
            rows=next;
            shortages=rows.stream().filter(r->r.pending()>0).toList();
            grouped=shortages.stream().filter(r->r.toMake()>0).sorted(Comparator.comparing(row->station(row.id()))).toList();
            if(grouped.isEmpty())byMachine=false;
            if(shortages.isEmpty()||shortages.size()==rows.size())onlyMissing=false;
            turn(0);
        }
    }

    private boolean free(Machine m){
        return m.work==0&&m.flight==0&&m.countdown==0&&m.service==0&&!m.state.getBoolean("away")&&m.vehicle.isEmpty();
    }

    private void confirm(PanelScreen p){
        if(p.materials!=this||!free(p.m))return;
        var before=rows;
        calculate(p.m);
        if(total==0||!before.equals(rows))return;
        p.send("fill/"+job.id());
        p.materials=null;
    }

    private static void right(PanelScreen p,GuiGraphics g,String text,int x,int y,int color){
        int w=p.getFont().width(text);
        p.word(g,text,x-w,y,w,color);
    }

    void draw(PanelScreen p,GuiGraphics g){
        if(guide!=null){guide.draw(p,g);return;}
        if(tick!=p.m.getLevel().getGameTime())calculate(p.m);
        var visible=visible();
        int pages=Math.max(1,(visible.size()+ROWS-1)/ROWS);
        String name=job.vehicle()?FlightView.vehicle(job.id()):p.recipeName(job.id());
        var cycle=new ProcessView.Cycle(p.m.upgrades.ticks(job),p.m.upgrades.cost(job));
        String summaryCost=cycle.summary();
        int titleWidth=307-9-6-p.getFont().width(summaryCost);
        String title="Aporte para "+name;
        String label=p.getFont().width(title)<=titleWidth?title:name;
        int suffix=label.indexOf(" · ");
        if(suffix>0&&p.getFont().width(label)>titleWidth)label=label.substring(0,suffix);
        p.word(g,label,9,28,titleWidth,ink);
        right(p,g,summaryCost,307,28,soft);
        if(p.over(8,25,301,13))p.tip=title+"\n"+cycle.detail()+" por lote.\nConfirmar el aporte solo mueve los materiales.";
        p.word(g,"Inventario → Entradas",9,40,129,soft);
        int after=required-pending;
        right(p,g,"Tras el aporte · "+number(after)+" / "+number(required),307,40,ink);
        if(required>0){
            p.rect(g,9,50,298,3,0xff858988);
            p.rect(g,9,50,298*after/required,3,0xff39bc80);
            p.rect(g,9,50,298*Math.max(0,after-total)/required,3,0xff18694f);
        }
        if(p.over(8,38,301,15))p.tip="En depósito · "+number(after-total)+"\nAporte · "+number(total)+
            "\nFaltarán · "+number(pending)+"\nSe revisan tu inventario y la barra rápida. Se excluyen cofres, equipo puesto y objetos con contenido o mejoras.";
        p.panel(g,8,55,301,106);
        if(byMachine)drawSources(p,g);
        else{
        p.word(g,"Ingrediente",13,59,113,cyan);
        right(p,g,"Hay / pide",182,59,MUTED);
        right(p,g,"Tenés",220,59,MUTED);
        right(p,g,"Aporte",262,59,cyan);
        right(p,g,"Resta",303,59,MUTED);
        if(p.over(9,55,299,14))p.tip="Hay / pide · depósito actual y receta de un lote.\nTenés · unidades disponibles en tu inventario.\nAporte · unidades que se van a mover.\nResta · lo que aún faltará para fabricar.";
        for(int i=0;i<ROWS&&page*ROWS+i<visible.size();i++){
            var row=visible.get(page*ROWS+i);
            int y=69+i*18;
            boolean hover=p.over(10,y,297,18);
            if(hover||i%2==0)p.rect(g,10,y,297,18,hover?0xff34584c:ALT);
            String part=Orbital.item(row.id()).getDescription().getString();
            String amounts=number(row.stored())+"/"+number(row.required());
            p.icon(g,row.id(),1,12,y+1);
            p.word(g,part,32,y+5,145-p.getFont().width(amounts),white);
            right(p,g,amounts,182,y+5,row.missing()==0?cyan:MUTED);
            right(p,g,number(row.carried()),220,y+5,white);
            right(p,g,number(row.moving()),262,y+5,row.moving()>0?cyan:MUTED);
            right(p,g,number(row.pending()),303,y+5,row.pending()>0?AMBER:MUTED);
            if(hover)p.tip=part+"\nTu inventario · "+row.carried()+"\nEn depósito · "+row.stored()+" de "+row.required()+
                "\nSe moverían "+row.moving()+" · quedarían "+(row.carried()-row.moving())+" en tu inventario."+
                (row.blocked()?"\nFalta espacio en las entradas.":"")+
                (row.carried()<row.missing()?p.sourceHint(row.id()):"");
        }
        }
        if(pages>1){
            if(page>0)p.button(g,"◀",8,163,20,15,false,()->turn(-1));
            if(page+1<pages)p.button(g,"▶",85,163,20,15,false,()->turn(1));
            String pageNo=(page+1)+" / "+pages;
            p.word(g,pageNo,56-p.getFont().width(pageNo)/2,167,53,ink);
            if(p.over(8,163,97,15))p.tip="Rueda o flechas para recorrer las piezas.\nEl total incluye todas las páginas.";
        }
        boolean filter=rows.size()>ROWS&&!shortages.isEmpty()&&shortages.size()<rows.size();
        if(!grouped.isEmpty()){
            p.button(g,byMachine?tr("counts"):tr("by_machine"),111,163,96,15,byMachine,()->{
                byMachine=!byMachine;page=0;
            });
            if(p.over(111,163,96,15))p.tip=tr("group_hint");
        }
        if(filter&&!byMachine){
            p.button(g,onlyMissing?"Ver todo":"Ver faltantes",213,163,96,15,onlyMissing,()->{
                onlyMissing=!onlyMissing;page=0;
            });
            if(p.over(213,163,96,15))p.tip="Filtrá las piezas que todavía faltarán.\nLa confirmación incluye todos los aportes, incluso los ocultos.";
        }
        if(shortages.isEmpty())p.word(g,changed?tr("updated"):tr("ready"),pages>1?113:9,167,pages>1?190:298,soft);
        else if(byMachine||!filter)p.word(g,tr("pending",number(byMachine?grouped.stream().mapToInt(Row::toMake).sum():pending)),212,167,97,soft);
        boolean idle=free(p.m);
        String info=!idle?"Máquina ocupada · esperá a que termine el ciclo.":
            blocked?"Falta espacio en las entradas del depósito.":
            pending==0?total==0?"Ya están todos los insumos en el depósito.":"Este aporte completa la receta.":
            total==0?"No tenés los insumos que faltan.":
            pending==1?"Tras el aporte faltará 1 unidad.":"Tras el aporte faltarán "+number(pending)+" unidades.";
        p.word(g,info,9,183,299,idle&&pending==0?0xff1b603e:0xff863813);
        p.button(g,"Volver",8,198,110,19,false,()->p.materials=null);
        if(p.over(8,198,110,19))p.tip="Volvé sin mover nada. También podés pulsar Esc.";
        if(total>0&&idle){
            String units=number(total)+(total==1?" unidad":" unidades");
            p.button(g,"Confirmar · "+units,123,198,186,19,true,()->confirm(p));
            if(p.over(123,198,186,19))p.tip="Pasá "+units+" de tu inventario al depósito."+
                (rows.size()>ROWS?"\nIncluye todas las páginas.":"")+"\nLa fabricación se inicia por separado.";
        }else{
            p.button(g,"Ver entradas",123,198,186,19,false,p::openStorage);
            if(p.over(123,198,186,19))p.tip="Revisá las entradas o mové las pilas a mano.";
        }
    }
    private static String station(String key){
        var cnc=Plans.cnc.get(key);
        if(cnc!=null)return tr("cnc_"+cnc.machine());
        var j=Plans.recipes.get(key);
        if(j==null)return tr("external");
        if(Plans.rolling.contains(j.mode()))return tr("forming");
        return switch(j.mode()){
            case "banco","bastidor","mesa","horno","prc","compactador"->tr(j.mode());
            default->tr("external");
        };
    }
    private void drawSources(PanelScreen p,GuiGraphics g){
        p.word(g,tr("station"),13,59,95,cyan);
        p.word(g,tr("part"),114,59,93,cyan);
        right(p,g,tr("missing"),260,59,AMBER);
        right(p,g,tr("cycles"),303,59,cyan);
        for(int i=0;i<ROWS&&page*ROWS+i<grouped.size();i++){
            var row=grouped.get(page*ROWS+i);
            int y=69+i*18;
            boolean hover=p.over(10,y,297,18);
            if(hover||i%2==0)p.rect(g,10,y,297,18,hover?0xff34584c:ALT);
            String id=row.id(),machine=station(id),part=Orbital.item(id).getDescription().getString();
            var origin=Plans.recipes.get(id);
            int yield=origin==null?0:origin.count();
            int batches=yield==0?0:(row.toMake()-1)/yield+1;
            p.word(g,machine,13,y+5,96,MUTED);
            p.icon(g,id,1,112,y+1);
            p.word(g,part,131,y+5,98,white);
            right(p,g,number(row.toMake()),260,y+5,AMBER);
            right(p,g,yield>0?number(batches):"–",303,y+5,cyan);
            if(hover)p.tip=part+" · "+machine+"\n"+tr("pending",number(row.toMake()))+
                (yield>0?"\n"+tr("batch_count",number(batches),yield,number((long)batches*yield)):"")+p.sourceHint(id)+
                (row.blocked()?"\n"+tr("no_room"):"");
        }
    }
}
