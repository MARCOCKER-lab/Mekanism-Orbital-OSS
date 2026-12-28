package ar.orbital;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import static ar.orbital.PanelScreen.*;

/** El depósito sigue siendo el mismo menú de Mekanism al entrar y salir de Proyectos. */
final class ProjectView {
    private final LunarConvoyRadar routeMap=new LunarConvoyRadar();
    private List<ProjectLink.Task> tasks=List.of();
    private boolean active,still;
    private String current="",receipt="";
    private long poll,until;
    private int page;
    private ProjectLink.Snapshot previous;
    private boolean en(){return Minecraft.getInstance().getLanguageManager().getSelected().startsWith("en");}
    private String ui(String es,String english){return en()?english:es;}
    boolean visible(){return active;}
    int forecastPower(PanelScreen p){
        if(!active||!ProjectLink.NIGHT.id().equals(current))return -1;
        var report=still?previous:p.getMenu().project;
        if(report==null||!current.equals(report.id())||report.detail().isBlank())return -1;
        return LunarForecastView.power(p,report.detail());
    }
    boolean available(){return !tasks.isEmpty();}
    void init(PanelScreen p){
        tasks=ProjectLink.tasks(p.m);
        if(!available())return;
        p.control(8,5,56,16);p.control(8,5,30,16);
        p.control(8,26,61,16);
        p.control(269,26,19,16);p.control(290,26,19,16);
        for(int i=0;i<tasks.size();i++)p.control(8+152*(i%2),48+37*(i/2),149,32);
        for(int cols=1;cols<=3;cols++){
            int w=304/cols-3;
            for(int i=0;i<4*cols;i++)p.control(8+(w+3)*(i%cols),119+20*(i/cols),w,18);
        }
        if(tasks.contains(ProjectLink.NIGHT))LunarForecastView.init(p);
        if(tasks.contains(ProjectLink.MAP))LunarMapView.init(p);
    }
    void shortcut(PanelScreen p,GuiGraphics g,boolean shortLabel){
        int w=shortLabel?30:56;
        String name=shortLabel?ui("Plan","Plan"):ui("Proyectos","Projects");
        p.button(g,active?(shortLabel?"←":ui("Volver","Back")):name,8,5,w,16,active,()->{
            if(active)close();
            else{
                if(p.remote)p.link.close(p);
                p.tuning=false;
                open(p,tasks.size()==1?tasks.get(0).id():"");
            }
        });
        if(p.over(8,5,w,16))p.tip=active?ui("Volver a la terminal","Back to terminal"):
            ui("Proyectos · ","Projects · ")+p.m.getDisplayName().getString()+"\n"+
            String.join("\n",tasks.stream().map(t->t.label(en())).toList());
    }
    void open(PanelScreen p,String id){
        still=false;active=true;page=0;current=id;poll=0;until=0;receipt="";previous=null;
        p.getMenu().project=null;
        if(!id.isBlank())send(p,"");
    }
    void preview(String id,String detail,String status){
        active=true;still=true;current=id;page=0;
        previous=new ProjectLink.Snapshot(0,id,status,detail,List.of(status),List.of());
    }
    void close(){active=false;current="";still=false;}
    boolean back(PanelScreen p){
        if(!active)return false;
        if(current.isEmpty()||tasks.size()==1)close();else open(p,"");
        return true;
    }
    private void send(PanelScreen p,String op){
        if(still||current.isEmpty())return;
        p.send("pr/"+current+(op.isEmpty()?"":"/"+op));
        poll=p.m.getLevel().getGameTime()+20;
    }
    private void footer(PanelScreen p,GuiGraphics g,String label){
        p.panel(g,8,200,301,17);p.word(g,label,13,205,291,white);
    }
    private void catalog(PanelScreen p,GuiGraphics g){
        p.panel(g,8,26,301,16);
        p.word(g,p.m.getDisplayName().getString(),13,30,218,cyan);
        p.word(g,tasks.size()+ui(" proyectos"," projects"),234,30,71,white);
        for(int n=0;n<tasks.size();n++){
            var task=tasks.get(n);
            int x=8+152*(n%2),y=48+37*(n/2);
            p.button(g,task.label(en()),x,y,149,32,true,()->open(p,task.id()));
            if(p.over(x,y,149,32))p.tip=en()?task.help():task.desc();
        }
        footer(p,g,ui("Elegí un proyecto. Los insumos van en Depósito.","Select a project. Place supplies in Storage."));
    }
    void draw(PanelScreen p,GuiGraphics g){
        if(current.isEmpty()){catalog(p,g);return;}
        var task=tasks.stream().filter(t->t.id().equals(current)).findFirst().orElse(null);
        if(task==null){close();return;}
        long now=p.m.getLevel().getGameTime();
        if(!still&&now>=poll)send(p,"");
        var report=still?previous:p.getMenu().project;
        boolean single=tasks.size()==1;
        if(!single)p.button(g,ui("Proyectos","Projects"),8,26,61,16,true,()->back(p));
        p.panel(g,single?8:72,26,single?258:194,16);p.word(g,task.label(en()),single?13:77,30,single?248:184,cyan);
        if(report==null||!report.id().equals(current)){footer(p,g,ui("Leyendo terminal…","Reading terminal…"));return;}
        if(report!=previous){
            if(!report.status().isBlank()){until=now+90;receipt=report.status();}
            previous=report;
        }
        var lines=report.lines();
        String status=until>now?receipt:!report.status().isEmpty()?report.status():en()?task.help():task.desc();
        boolean graphic=!report.detail().isBlank()&&(task==ProjectLink.NIGHT||task==ProjectLink.MAP);
        if(graphic){
            if(task==ProjectLink.NIGHT)LunarForecastView.draw(p,g,report.detail(),s->send(p,s),()->back(p));
            else LunarMapView.draw(p,g,report.detail(),s->send(p,s),()->back(p));
            if(until<=now&&!lines.isEmpty())status=lines.get(0);
        }else{
            p.panel(g,8,46,301,70);
            boolean convoy=task==ProjectLink.CONVOY&&!report.detail().isEmpty();
            if(convoy)routeMap.draw(p,g,report.detail(),en());
            if(task==ProjectLink.SCOPE&&!report.detail().isEmpty()){convoy=true;OrbitalScopeDisplay.draw(p,g,report.detail(),en());}
            for(int i=0;i<lines.size();i++){
                int x=convoy?104:14,y=50+i*11;
                p.word(g,lines.get(i),x,y,303-x,i==0?cyan:white);
                if(convoy&&p.over(x,y,303-x,10))p.tip=lines.get(i);
            }
            int pages=Math.max(1,(report.actions().size()+11)/12);
            page=Mth.clamp(page,0,pages-1);
            if(pages>1){
                p.button(g,"‹",269,26,19,16,page>0,()->page=Math.max(page-1,0));
                p.button(g,"›",290,26,19,16,page<pages-1,()->page=Math.min(page+1,pages-1));
                p.word(g,(page+1)+"/"+pages,233,30,30,white);
            }
            int n=Math.min(12,report.actions().size()-page*12);
            int cols=Math.max(1,(n+3)/4),w=304/cols-3;
            for(int i=0;i<n;i++){
                var a=report.actions().get(i+page*12);
                int x=8+(w+3)*(i%cols),y=119+20*(i/cols);
                p.button(g,a.name(),x,y,w,18,a.enabled(),()->{if(a.enabled())send(p,a.id());});
                if(p.over(x,y,w,18))p.tip=a.name()+(a.hint().isBlank()?"":"\n"+a.hint());
            }
        }
        footer(p,g,status);
    }
}
