package ar.orbital;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import static ar.orbital.MaterialView.tr;
import static ar.orbital.PanelScreen.*;

/** La plantilla del servidor, girada por la orientación real de la máquina. No construye bloques. */
final class LayerPlan implements MaterialView.Guide {
    private static final int EMPTY=0xff324740, OK=0xff49bd8e, NEEDED=0xffffbd78, REMOVE=0xffff8168, UNKNOWN=0xff809399;
    private static final int MAP_X=8,MAP_Y=47,MAP_W=151,MAP_H=132;
    private record Cell(BlockPos local,BlockPos pos,String id,int color){
        boolean pending(){return color!=OK&&color!=EMPTY;}
        String part(){return id.equals("aire")?tr("air"):Orbital.item(id).getDescription().getString();}
        String state(){
            return tr(switch(color){
                case NEEDED->"place";case REMOVE->"remove";case UNKNOWN->"unloaded";case EMPTY->"empty";default->"placed";
            });
        }
    }
    private final String group;
    private final int[] heights;
    private final List<Cell> cells=new ArrayList<>();
    private final int x0,z0,sx,sz,minX,minZ;
    private int index=-1,remaining;
    private BlockPos selected;
    private long lastCheck=Long.MIN_VALUE;
    private boolean linked;

    LayerPlan(Machine m,String group){
        this.group=group;
        var offsets=Frames.shapes.get(group).keySet().stream().map(v->Frames.offset(m,group,v)).toList();
        heights=offsets.stream().mapToInt(BlockPos::getY).distinct().sorted().toArray();
        IntSummaryStatistics xs=offsets.stream().mapToInt(BlockPos::getX).summaryStatistics();
        IntSummaryStatistics zs=offsets.stream().mapToInt(BlockPos::getZ).summaryStatistics();
        minX=xs.getMin();minZ=zs.getMin();
        int w=xs.getMax()-minX+1,h=zs.getMax()-minZ+1;
        int xFit=(MAP_W-8)/w,zFit=(MAP_H-8)/h;
        // En la línea de 48 m, un poco más de ancho hace que se distingan ambas vías.
        sx=Math.min(24,Math.min(xFit,zFit*3));sz=Math.min(24,Math.min(zFit,xFit*3));
        x0=MAP_X+(MAP_W-w*sx)/2;z0=MAP_Y+(MAP_H-h*sz)/2;
        update(m);
    }
    static void init(PanelScreen p){
        p.control(164,26,20,17);p.control(289,26,20,17);
        p.control(8,198,69,19);p.control(81,198,105,19);p.control(190,198,119,19);
    }
    private void update(Machine m){
        var level=m.getLevel();
        long now=level.getGameTime();
        if(lastCheck!=Long.MIN_VALUE&&now>=lastCheck&&now-lastCheck<6)return;
        lastCheck=now;
        var origin=Frames.axis(m);
        boolean wasLinked=linked;
        linked=group.equals("radio")&&m.state.getBoolean("linked");
        cells.clear();remaining=0;
        if(linked)return;
        for(var e:Frames.shapes.get(group).entrySet()){
            String key=e.getValue();
            var local=Frames.offset(m,group,e.getKey());
            var pos=origin.offset(local);
            boolean air=key.equals("aire");
            int color;
            if(!level.hasChunkAt(pos))color=UNKNOWN;
            else if(Frames.movedSlot(m,group,e.getKey()))color=EMPTY;
            else if(group.equals("base")&&key.equals("controlador")&&!pos.equals(m.getBlockPos()))color=REMOVE;
            else if(Frames.matches(level,pos,key)||Frames.extension(level,pos,group,e.getKey()))color=air?EMPTY:OK;
            else color=air||!level.getBlockState(pos).isAir()?REMOVE:NEEDED;
            Cell cell=new Cell(local,pos,key,color);
            cells.add(cell);
            if(cell.pending())remaining++;
        }
        if(index<0||wasLinked){
            var first=cells.stream().filter(Cell::pending).findFirst();
            if(first.isPresent())select(first.get());
            else index=0;
        }
    }
    private void select(Cell cell){
        selected=cell.pos;
        index=Arrays.binarySearch(heights,cell.local.getY());
    }
    public void turn(int n){
        if(!linked){
            index=Math.max(0,Math.min(heights.length-1,index+n));
            selected=null;
        }
    }
    private boolean layer(Cell cell){return cell.local.getY()==heights[index];}
    private int x(Cell cell){return x0+(cell.local.getX()-minX)*sx;}
    private int y(Cell cell){return z0+(cell.local.getZ()-minZ)*sz;}
    private Cell at(int px,int py){
        for(Cell c:cells)if(layer(c)&&px>=x(c)&&px<x(c)+sx&&py>=y(c)&&py<y(c)+sz)return c;
        return null;
    }
    boolean click(int px,int py){
        var hit=at(px,py);
        if(hit==null)return false;
        select(hit);return true;
    }
    private void next(Cell current){
        int from=cells.indexOf(current);
        for(int j=1;j<=cells.size();j++){
            Cell c=cells.get((from+j)%cells.size());
            if(c.pending()){select(c);return;}
        }
    }
    public void draw(PanelScreen p,GuiGraphics g){
        update(p.m);
        p.word(g,p.label(group),9,30,148,ink);
        p.button(g,tr("back"),8,198,69,19,false,()->p.materials=null);
        if(linked){
            p.panel(g,8,47,301,132);
            p.icon(g,"parabola",1,18,63);
            p.word(g,tr("radio",FrequencyView.digits(p.m.state.getInt("frequency"))),40,67,252,cyan);
            p.word(g,tr("linked"),18,96,281,white);
            p.word(g,tr("network"),18,112,281,white);
            return;
        }
        if(index>0)p.button(g,"◀",164,26,20,17,false,()->turn(-1));
        if(index+1<heights.length)p.button(g,"▶",289,26,20,17,false,()->turn(1));
        int level=Frames.axis(p.m).getY()+heights[index];
        String title=tr("layer",index+1,heights.length);
        p.word(g,title,236-p.getFont().width(title)/2,30,103,ink);
        if(p.over(164,26,145,17))p.tip=tr("wheel");
        p.panel(g,MAP_X,MAP_Y,MAP_W,MAP_H);
        p.panel(g,164,47,145,132);
        Cell selectedCell=null,first=null;
        int count=0;
        for(Cell c:cells)if(layer(c)){
            if(c.pending()){count++;if(first==null)first=c;}
            if(c.pos.equals(selected))selectedCell=c;
            int w=sx>2?sx-1:sx,h=sz>2?sz-1:sz;
            p.rect(g,x(c),y(c),w,h,c.color);
            if(sx>=19&&sz>=19&&!c.id.equals("aire"))p.icon(g,c.id,1,x(c)+(w-16)/2,y(c)+(h-16)/2);
            if(sx>=6&&sz>=6&&c.color==NEEDED)p.rect(g,x(c)+2,y(c)+2,w-4,h-4,deep);
        }
        Cell cell=selectedCell==null?first:selectedCell;
        Cell hover=at(p.mx,p.my);
        if(hover!=null)p.tip=hover.part()+" · "+hover.state()+"\n"+hover.pos.toShortString()+"\n"+tr("select");
        else if(p.over(MAP_X,MAP_Y,MAP_W,MAP_H))p.tip=tr("orientation");
        if(cell!=null){
            int a=x(cell)-1,b=y(cell)-1,w=sx+1,h=sz+1;
            p.rect(g,a,b,w,1,white);p.rect(g,a,b+h-1,w,1,white);
            p.rect(g,a,b,1,h,white);p.rect(g,a+w-1,b,1,h,white);
        }
        p.word(g,"Y "+level,170,54,58,cyan);
        p.word(g,"↑ N   ·   E →",235,54,69,white);
        p.word(g,tr("on_layer",count),170,70,133,count>0?NEEDED:cyan);
        p.rect(g,170,84,132,1,0xff55736a);
        if(cell==null){
            p.word(g,tr("complete"),170,103,132,cyan);
            p.word(g,tr("select"),170,125,132,white);
        }else{
            if(!cell.id.equals("aire"))p.icon(g,cell.id,1,170,92);
            p.word(g,cell.state(),190,96,112,cell.color==EMPTY?white:cell.color);
            p.word(g,cell.part(),170,116,132,white);
            p.word(g,cell.pos.toShortString(),170,130,132,cyan);
            if(p.over(168,90,136,54))p.tip=cell.part()+"\n"+cell.state()+" · "+cell.pos.toShortString()+p.sourceHint(cell.id);
            String message=switch(cell.color){
                case REMOVE->tr("obstruction",p.m.getLevel().getBlockState(cell.pos).getBlock().getName().getString());
                case NEEDED->tr("needed_here",cells.stream().filter(v->layer(v)&&v.color==NEEDED&&v.id.equals(cell.id)).count());
                default->tr("select");
            };
            p.word(g,message,170,156,132,white);
            boolean active=WorkshopPin.matches(p.m,cell.pos);
            p.button(g,tr(active?"unpin":"pin"),190,198,119,19,active,()->{
                if(active)WorkshopPin.clear();
                else WorkshopPin.block(p.m,cell.pos,group,cell.local,cell.id,cell.part(),cell.pending());
            });
            if(p.over(190,198,119,19))p.tip=tr("pin_hint");
        }
        int left=9;
        for(int color:new int[]{OK,NEEDED,REMOVE,UNKNOWN}){
            String key=switch(color){case OK->"ok";case NEEDED->"needed";case REMOVE->"blocked";default->"unknown";};
            p.rect(g,left,184,8,8,color);
            String label=tr(key);
            p.word(g,label,left+11,184,68,ink);left+=Math.min(68,p.getFont().width(label))+23;
        }
        if(remaining>0){
            p.button(g,tr("next",remaining),81,198,105,19,false,()->next(cell));
            if(p.over(81,198,105,19))p.tip=tr("next_hint");
        }
    }
}
