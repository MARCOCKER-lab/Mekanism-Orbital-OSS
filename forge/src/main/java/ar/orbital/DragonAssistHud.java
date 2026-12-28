package ar.orbital;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static ar.orbital.DragonAssist.*;

@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class DragonAssistHud {
    private DragonAssistHud(){}
    private static final int MINT=0xff79f3c6, AMBER=0xffffc27a, WHITE=0xfff3fbfa, PALE=0xffb6cfcf;
    private static boolean held=true;
    private static int previous=-1;

    @SubscribeEvent public static void controls(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        boolean down=mc.options.keyJump.isDown(),pressed=down&&!held;
        held=down;
        if(mc.player==null||!(mc.player.getVehicle() instanceof Craft c)||!c.type().equals("dragon_up")
            ||c.getEntityData().get(Craft.NAV)!=Craft.APPROACH){previous=-1;return;}
        boolean mounted=previous==c.getId();
        previous=c.getId();
        // Tomar el mando exige una pulsación nueva dentro de la ventana.
        if(!mounted||!pressed||mc.screen!=null||!pilot(c,mc.player))return;
        int age=c.getEntityData().get(Craft.TIME),stage=stage(c.getEntityData().get(Craft.DRAGON_TRIM));
        if(manual(stage)||!mc.options.hideGui&&stage==AUTO&&age>=OFFER&&age<LAST)
            Wire.CHANNEL.sendToServer(new Toggle(c.getId(),stage==AUTO));
    }
    static String text(String key,Object... args){
        return Component.translatable("mekorbital.dock."+key,args).getString();
    }
    private static String key(KeyMapping mapping){
        return mapping.isUnbound()?"—":mapping.getTranslatedKeyMessage().getString();
    }
    private static void label(GuiGraphics g,Font f,String value,int x,int y,int width,int color){
        float size=Math.min(1,width/(float)Math.max(1,f.width(value)));
        g.pose().pushPose();
        g.pose().translate(x,y+4*(1-size),0);
        g.pose().scale(size,size,1);
        g.drawString(f,value,0,0,color,false);
        g.pose().popPose();
    }
    static void draw(Craft c,GuiGraphics g,int left,int top,int width,int age,int scan){
        int mode=stage(scan);
        var mc=Minecraft.getInstance();
        var keys=mc.options;
        boolean pilot=pilot(c,mc.player),offer=mode==AUTO;
        if(offer&&(!pilot||keys.keyJump.isUnbound()||age<OFFER||age>=LAST))return;
        boolean active=mode==FLYING;
        int height=active?62:offer||mode==ARMED?29:16;
        int start=left+7;
        var font=mc.font;
        g.fill(left,top,left+width,top+height,0xe10b191e);
        if(active){
            int cx=left+31,cy=top+31;
            int dx=x(scan),dy=y(scan);
            boolean onTarget=aligned(dx,dy);
            int color=onTarget?MINT:AMBER;
            g.fill(cx-27,cy-27,cx+28,cy+28,0xff102b31);
            g.fill(cx-25,cy,cx+26,cy+1,0xff407474);
            g.fill(cx,cy-25,cx+1,cy+26,0xff407474);
            for(int k=-1;k<=1;k+=2){
                g.fill(cx-3,cy+4*k,cx+4,cy+4*k+1,MINT);
                g.fill(cx+4*k,cy-3,cx+4*k+1,cy+4,MINT);
            }
            int px=cx-Math.round(dx/25f),py=cy-Math.round(dy/25f);
            g.fill(px-2,py-2,px+3,py+3,0xff0b191e);
            g.fill(px-1,py-1,px+2,py+2,color);
            int x=left+64,w=width-70;
            int cm=(int)Math.round(Math.hypot(dx,dy)/10);
            label(g,font,text(onTarget?"hold":"center")+" · "+cm+" cm",x,top+6,w,color);
            if(pilot){
                label(g,font,text("axes",key(keys.keyLeft),text("left"),key(keys.keyRight),text("right")),x,top+19,w,WHITE);
                label(g,font,text("axes",key(keys.keyUp),text("up"),key(keys.keyDown),text("down")),x,top+31,w,WHITE);
                label(g,font,text("restore",key(keys.keyJump)),x,top+47,w,PALE);
            }else label(g,font,text("observer"),x,top+25,w,PALE);
        }else if(offer||mode==ARMED){
            label(g,font,offer?text("offer",key(keys.keyJump)):text("armed"),start,top+4,width-14,MINT);
            String help=offer?text("auto"):pilot?text("restore",key(keys.keyJump)):text("observer");
            label(g,font,help,start,top+16,width-14,PALE);
        }else{
            String status=switch(mode){
                case CENTER->"locked";
                case BACK->"hold5";
                case RETRY->"retry";
                default->"cancel";
            };
            label(g,font,text(status),start,top+4,width-14,mode==BACK?AMBER:MINT);
        }
    }
}
