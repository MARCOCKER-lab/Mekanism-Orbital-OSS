package ar.orbital;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static ar.orbital.SuitModel.*;

/** El evento de brazo conserva el movimiento de la mano y deja el objeto a su renderer. */
@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class Glove {
    private Glove(){}
    private record Sleeves(ModelPart suit,ModelPart trim,RenderType texture) {
        static Sleeves bake(boolean eva){
            // Instancia independiente. El modelo de tercera persona puede estar posando
            // para el inventario, un soporte de armadura u otro jugador del servidor.
            var suit=SuitModel.model(eva,EquipmentSlot.CHEST);
            var seams=new MeshDefinition();
            for(int s:new int[]{-1,1}){
                String name=s<0?"right_arm":"left_arm";
                var arm=suit.getChild(name);
                arm.setPos(5*s,2,0);
                AnimationUtils.bobModelPart(arm,0,-s);
                seams.getRoot().addOrReplaceChild(name,detail(eva,s),arm.storePose());
            }
            var trim=LayerDefinition.create(seams,256,128).bakeRoot();
            var image=Orbital.id("textures/models/armor/"+(eva?"eva":"cabina")+"_1.png");
            return new Sleeves(suit,trim,RenderType.armorCutoutNoCull(image));
        }
    }
    private static final class Models {
        static final Sleeves EVA=Sleeves.bake(true), CABIN=Sleeves.bake(false);
    }
    private static void outside(CubeListBuilder b,int mat,int sign,float x,float y,float z,float w,float h,float d){
        box(b,mat,sign<0?-x-w:x,y,z,w,h,d);
    }
    private static CubeListBuilder detail(boolean eva,int s){
        var b=CubeListBuilder.create();
        // Costuras de los nudillos y refuerzo de la palma, reflejados para cada mano.
        for(int i=0;i<4;i++)outside(b,METAL,s,3.30f,eva?9.10f:8.52f,-1.86f+i*.97f,.18f,1.16f,.79f);
        box(b,MESH,s*2.02f-.72f,eva?8.95f:8.45f,-2.56f,1.44f,1.38f,.27f);
        if(eva){
            // Cierre de presión con dos pilotos y presilla naranja.
            outside(b,SEAL,s,3.27f,5.34f,-1.64f,.26f,1.90f,3.28f);
            outside(b,METAL,s,3.51f,5.49f,-1.48f,.12f,1.60f,2.96f);
            outside(b,SEAL,s,3.61f,5.69f,-1.28f,.08f,1.20f,2.56f);
            for(int i=0;i<2;i++)outside(b,LAMP,s,3.68f,6.02f,-1.02f+.71f*i,.07f,.52f,.49f);
            outside(b,ACCENT,s,3.68f,5.93f,.56f,.09f,.72f,.48f);
            box(b,BAND,s-2.16f,7.21f,-2.43f,4.32f,.31f,.12f);
        }else{
            outside(b,SEAL,s,3.25f,5.64f,-1.37f,.19f,1.08f,2.74f);
            outside(b,LAMP,s,3.42f,5.98f,-.91f,.07f,.39f,1.82f);
        }
        return b;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void render(RenderArmEvent event){
        var player=event.getPlayer();
        var mc=Minecraft.getInstance();
        if(player!=mc.player||player.isInvisible()||player.isSpectator()||!mc.options.getCameraType().isFirstPerson())return;
        var chest=player.getItemBySlot(EquipmentSlot.CHEST);
        if(!(chest.getItem() instanceof Gear piece)||piece.getEquipmentSlot()!=EquipmentSlot.CHEST)return;
        var sleeve=piece.eva?Models.EVA:Models.CABIN;
        String name=event.getArm()==HumanoidArm.RIGHT?"right_arm":"left_arm";
        var buffer=ItemRenderer.getArmorFoilBuffer(event.getMultiBufferSource(),sleeve.texture,false,chest.hasFoil());
        sleeve.suit.getChild(name).render(event.getPoseStack(),buffer,event.getPackedLight(),OverlayTexture.NO_OVERLAY);
        sleeve.trim.getChild(name).render(event.getPoseStack(),buffer,event.getPackedLight(),OverlayTexture.NO_OVERLAY);
        event.setCanceled(true);
    }
}
