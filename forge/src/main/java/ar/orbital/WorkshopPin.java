package ar.orbital;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static ar.orbital.MaterialView.tr;

/** Una única marca voluntaria de 60 s. No instala entidades, no modifica bloques ni emite paquetes. */
@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class WorkshopPin {
    private WorkshopPin(){}
    private record Pin(WeakReference<ClientLevel> level,long until,BlockPos pos,Direction face,String group,
                       BlockPos local,String expected,String label,boolean resolve){}
    private static Pin pin;
    static void block(Machine m,BlockPos pos,String group,BlockPos local,String key,String label,boolean resolve){
        mark(m,pos,null,group,local,key,label,resolve);
    }
    static void port(Machine m,Direction face,String label){
        mark(m,m.getBlockPos(),face,"",BlockPos.ZERO,m.kind(),label,false);
    }
    private static void mark(Machine m,BlockPos pos,Direction face,String group,BlockPos local,String key,String label,boolean resolve){
        if(m.getLevel() instanceof ClientLevel l)
            pin=new Pin(new WeakReference<>(l),l.getGameTime()+1200,pos.immutable(),face,group,local,key,label,resolve);
    }
    static boolean matches(Machine m,BlockPos pos){
        return pin!=null&&pin.level.get()==m.getLevel()&&pin.pos.equals(pos)&&pin.until>m.getLevel().getGameTime();
    }
    static boolean matches(Machine m,Direction face){return matches(m,m.getBlockPos())&&pin.face==face;}
    static void clear(){pin=null;}
    private static boolean active(Minecraft mc){
        if(pin==null)return false;
        ClientLevel l=mc.level;
        if(l==null||mc.player==null||pin.level.get()!=l||l.getGameTime()>=pin.until||
            !mc.player.blockPosition().closerThan(pin.pos,128)){
            clear();return false;
        }
        if(l.hasChunkAt(pin.pos)&&(
            pin.resolve&&(Frames.matches(l,pin.pos,pin.expected)||Frames.extension(l,pin.pos,pin.group,pin.local))||
            pin.face!=null&&!Frames.matches(l,pin.pos,pin.expected))){
            clear();return false;
        }
        return mc.screen==null&&!mc.options.hideGui;
    }
    @SubscribeEvent public static void select(ScreenEvent.MouseButtonPressed.Pre e){
        if(e.getButton()!=0||!(e.getScreen() instanceof PanelScreen p)||p.materials==null||
            !(p.materials.guide instanceof LayerPlan view)||p.storage||p.tuning||p.sides.open||p.upgrades.open)return;
        if(view.click((int)e.getMouseX()-p.getLeft(),(int)e.getMouseY()-p.getTop()))e.setCanceled(true);
    }
    private static AABB target(){
        var box=new AABB(pin.pos);
        if(pin.face==null)return box.inflate(.012);
        var n=pin.face;
        var center=box.getCenter().add(n.getStepX()*.51,n.getStepY()*.51,n.getStepZ()*.51);
        return AABB.ofSize(center,n.getStepX()==0?.73:.035,n.getStepY()==0?.73:.035,n.getStepZ()==0?.73:.035);
    }
    @SubscribeEvent public static void outline(RenderLevelStageEvent e){
        if(pin==null||e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();
        if(!active(mc)||!mc.level.hasChunkAt(pin.pos))return;
        var stack=e.getPoseStack();
        var camera=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var lines=RenderType.lines();
        var box=target().move(-camera.x,-camera.y,-camera.z);
        float glow=.65f+.24f*Mth.sin((mc.level.getGameTime()%80+e.getPartialTick())*Mth.PI/20);
        var vertex=buffers.getBuffer(lines);
        LevelRenderer.renderLineBox(stack,vertex,box,.33f,1f,.78f,1f);
        LevelRenderer.renderLineBox(stack,vertex,box.inflate(.025),.92f,1f,.95f,glow);
        buffers.endBatch(lines);
    }
    @SubscribeEvent public static void guide(RenderGuiEvent.Post e){
        if(pin==null)return;
        var mc=Minecraft.getInstance();
        if(!active(mc)||mc.options.renderDebug)return;
        var delta=target().getCenter().subtract(mc.player.getEyePosition());
        double yaw=Mth.wrapDegrees(Math.toDegrees(Math.atan2(-delta.x,delta.z))-mc.player.getYRot());
        String arrow=delta.horizontalDistance()<.65?delta.y<0?"↓":"↑":Math.abs(yaw)<10?"◆":yaw<0?"◀":"▶";
        String d=arrow+"  "+(int)Math.ceil(delta.length())+" m   ·   "+pin.pos.toShortString();
        var font=mc.font;var g=e.getGuiGraphics();
        int width=Math.min(Math.max(126,g.guiWidth()/2-8),Math.max(font.width(d),font.width(pin.label))+12);
        int x=(g.guiWidth()-width)/2;
        g.fill(x,6,x+width,33,0xce122321);
        g.fill(x,6,x+2,33,PanelScreen.cyan);
        g.drawString(font,font.plainSubstrByWidth(pin.label,width-10),x+6,10,PanelScreen.cyan,false);
        g.drawString(font,font.plainSubstrByWidth(d,width-10),x+6,21,PanelScreen.white,false);
    }
}
