package ar.orbital;

import mekanism.common.registries.MekanismBlocks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import static ar.orbital.MaterialView.tr;
import static ar.orbital.PanelScreen.*;

/** Esquema de las dos redes de oxígeno, con el estado lateral real del controlador. */
final class OxygenFlow implements MaterialView.Guide {
    private static final int LOX=0xff7cc9ff, TRACK=0xff395750, DIM=0xffc4ddd8;
    private final ItemStack rotary=new ItemStack(MekanismBlocks.ROTARY_CONDENSENTRATOR.getBlock());
    private record Port(Direction face,boolean wired){}
    static void init(PanelScreen p){
        p.control(8,198,65,19);
        p.control(77,198,114,19);
        p.control(195,198,114,19);
    }
    private static Port find(Machine m,int channel,Direction avoid){
        Direction empty=null;
        for(Direction dir:new Direction[]{Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST,Direction.UP,Direction.DOWN}){
            if(dir==avoid||(SideConfig.mode(m,channel,dir)&SideConfig.IN)==0)continue;
            var pos=m.getBlockPos().relative(dir);
            if(!m.getLevel().hasChunkAt(pos))continue;
            var next=m.getLevel().getBlockState(pos);
            var key=ForgeRegistries.BLOCKS.getKey(next.getBlock());
            if(key!=null&&key.getNamespace().equals("mekanism")&&key.getPath().endsWith(
                    channel==SideConfig.GAS?"_pressurized_tube":"_mechanical_pipe"))return new Port(dir,true);
            if(empty==null&&next.isAir())empty=dir;
        }
        return empty==null?null:new Port(empty,false);
    }
    private void port(PanelScreen p,GuiGraphics g,Port port,int x,String route,int color,long amount){
        boolean pin=port!=null&&WorkshopPin.matches(p.m,port.face);
        String kind=tr(route);
        String where=port==null?tr("no_face"):tr(port.face.getName());
        p.word(g,kind+"  ·  "+number(amount)+" mB",x+3,156,104,color);
        p.word(g,port==null?where:tr(port.wired?"connected":"free",where),x+3,171,104,white);
        p.button(g,port==null?tr("sides"):pin?tr("unpin"):tr("mark_port",kind),x,198,114,19,pin,()->{
            if(port==null){
                p.sides.open(p,route.equals("gas")?SideConfig.GAS:SideConfig.FLUID);
            }else if(pin)WorkshopPin.clear();
            else WorkshopPin.port(p.m,port.face,kind+" · "+where);
        });
        if(p.over(x,153,114,64))p.tip=port==null?tr("no_face_tip"):tr(port.wired?"wired_tip":"free_tip",where)+"\n"+tr("port_hint");
    }
    private static void stream(PanelScreen p,GuiGraphics g,int from,int to,int y,int color,int step){
        int w=to-from;
        p.rect(g,from,y,w,3,TRACK);
        for(int i=step%11;i<w-2;i+=11)p.rect(g,from+i,y,3,3,color);
    }
    private static void icon(PanelScreen p,GuiGraphics g,String id,int x,int y,String tip){
        p.icon(g,id,1,x,y);
        if(p.over(x,y,16,16))p.tip=Orbital.item(id).getDescription().getString()+"\n"+tr(tip);
    }
    public void draw(PanelScreen p,GuiGraphics g){
        int age=(int)(p.m.getLevel().getGameTime()%240);
        
        p.word(g,tr("title"),9,29,299,ink);
        p.panel(g,8,44,301,103);
        p.word(g,tr("gas_route"),89,50,208,cyan);
        p.word(g,tr("fluid_route"),89,96,208,LOX);
        p.word(g,"H₂O",17,73,27,DIM);
        int step=age/2;
        stream(p,g,38,72,90,cyan,step);
        p.rect(g,72,70,3,47,TRACK);
        for(int i=step%11;i<21;i+=11){
            p.rect(g,72,90-i,3,3,cyan);p.rect(g,72,90+i,3,3,cyan);
        }
        int[] rows={63,109};
        for(int y:rows){
            boolean gas=y==63;
            stream(p,g,74,90,y+7,cyan,step);
            stream(p,g,107,150,y+7,cyan,step);
            stream(p,g,167,211,y+7,gas?cyan:LOX,step);
            stream(p,g,228,276,y+7,gas?cyan:LOX,step);
            icon(p,g,"tubo_gas",90,y,"gas_pipe");
            icon(p,g,gas?"tubo_gas":"tubo_liquido",211,y,gas?"gas_pipe":"fluid_pipe");
            icon(p,g,"controlador",276,y,gas?"gas_input":"fluid_input");
        }
        icon(p,g,"electrolizador",20,84,"electrolysis");
        icon(p,g,"tanque_gas",150,63,"tank");
        g.renderItem(rotary,p.getLeft()+150,p.getTop()+109);
        if(p.over(150,109,16,16))p.tip=rotary.getHoverName().getString()+"\n"+tr("condense");
        p.word(g,tr("water"),14,108,54,DIM);
        p.word(g,tr("ratio"),88,132,213,DIM);
        p.panel(g,8,151,301,42);
        p.word(g,tr("inputs"),14,157,57,cyan);
        p.icon(g,"controlador",1,18,171);
        var gas=find(p.m,SideConfig.GAS,null);
        var liquid=find(p.m,SideConfig.FLUID,gas==null?null:gas.face);
        if(liquid==null&&gas!=null&&!gas.wired){
            var candidate=find(p.m,SideConfig.FLUID,null);
            var alt=candidate==null?null:find(p.m,SideConfig.GAS,candidate.face);
            if(alt!=null){gas=alt;liquid=candidate;}
        }
        port(p,g,gas,77,"gas",cyan,p.m.store.gas[0]);
        port(p,g,liquid,195,"liquid",LOX,p.m.store.fluid[1]);
        p.button(g,tr("back"),8,198,65,19,false,()->p.materials=null);
    }
}
