package ar.orbital;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.*;

/** Cada observador sigue las posiciones replicadas por el servidor. No se crean
 * entidades ni bloques, no se piden chunks y no hace falta ser el conductor. */
@Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class RoverTracks {
    private static final RenderType SHADOW=RenderType.entityShadow(ResourceLocation.fromNamespaceAndPath("minecraft","textures/misc/white.png"));
    private static final int MAX_TILES=384,LIFE=4800;
    private static final Map<Craft,WheelPath> paths=new IdentityHashMap<>();
    private static final Map<BlockPos,Tile> tiles=new LinkedHashMap<>(64,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<BlockPos,Tile> entry){return size()>MAX_TILES;}
    };
    private static ClientLevel world;

    private static final class Tile {
        final byte[] pixels=new byte[256];
        final Block ground;
        final AABB bounds;
        long touched;
        Tile(BlockPos pos,Block ground){
            this.ground=ground;
            bounds=new AABB(pos).inflate(0,.01,0);
        }
    }

    private static void level(ClientLevel next){
        if(next==world)return;
        paths.clear();tiles.clear();world=next;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        level(mc.level);
        if(world==null||world.dimension()!=Orbital.MOON||mc.isPaused())return;
        paths.keySet().removeIf(c->c.isRemoved()||c.level()!=world||c.sealed()||c.payload());
        for(var e:world.entitiesForRendering())if(e instanceof Craft c)sample(c);
        long now=world.getGameTime();
        tiles.entrySet().removeIf(e->{
            var p=e.getKey();var tile=e.getValue();
            return now-tile.touched>=LIFE||!world.hasChunkAt(p)
                ||!world.getBlockState(p).is(tile.ground)||!world.isEmptyBlock(p.above());
        });
    }

    static void sample(Craft car){
        if(!(car.level() instanceof ClientLevel client)||client.dimension()!=Orbital.MOON
                ||car.isRemoved()||car.sealed()||car.payload())return;
        level(client);
        paths.computeIfAbsent(car,c->new WheelPath())
            .sample(car.type(),car.getX(),car.getY(),car.getZ(),car.getYRot(),RoverTracks::dot);
    }
    private static boolean soil(Block block){
        return block==Orbital.block("lunar_regolith")||block==Orbital.block("lunar_megaregolith")
            ||block==Orbital.block("ice_rich_regolith")||block==Orbital.block("impact_breccia")
            ||block==Orbital.block("highland_anorthosite")||block==Orbital.block("mare_basalt");
    }
    private static void dot(int x,int a,int b,int z,int tone){
        // En un escalón sólo se admiten los dos planos que tocaron las ruedas.
        for(int y=Math.max(a,b);y>=Math.min(a,b);y--){
            var pos=new BlockPos(x>>4,y-1,z>>4);
            if(!world.hasChunkAt(pos))return;
            var block=world.getBlockState(pos).getBlock();
            if(!soil(block)||!world.isEmptyBlock(pos.above()))continue;
            var tile=tiles.get(pos);
            if(tile==null||tile.ground!=block)tiles.put(pos,tile=new Tile(pos,block));
            tile.touched=world.getGameTime();
            int index=(z&15)*16+(x&15);
            tile.pixels[index]=(byte)tone;
            return;
        }
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||tiles.isEmpty()
                ||world!=Minecraft.getInstance().level)return;
        var eye=event.getCamera().getPosition();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var pose=event.getPoseStack().last().pose();
        VertexConsumer out=null;
        for(var entry:tiles.entrySet()){
            var p=entry.getKey();var tile=entry.getValue();
            double distance=p.distToCenterSqr(eye);
            if(distance>48*48||!event.getFrustum().isVisible(tile.bounds))continue;
            // Evita un cuadro suspendido si se picó el bloque después del tick.
            if(!world.hasChunkAt(p)||!world.getBlockState(p).is(tile.ground)||!world.isEmptyBlock(p.above()))continue;
            float fade=Math.min(1,(LIFE-(world.getGameTime()-tile.touched)-event.getPartialTick())/200f);
            fade*=Math.min(1,(48-(float)Math.sqrt(distance))/12f);
            if(fade<=0)continue;
            if(out==null)out=buffers.getBuffer(SHADOW);
            float x=(float)(p.getX()-eye.x),y=(float)(p.getY()+1.001-eye.y),z=(float)(p.getZ()-eye.z);
            // Una sola capa por cara. Unir píxeles contiguos evita miles de quads
            // y dos vehículos que cruzan la misma calle no se suman en profundidad.
            for(int i=0;i<256;){
                int tone=tile.pixels[i]&255;
                if(tone==0){i++;continue;}
                int end=i+1;
                while((end&15)!=0&&tile.pixels[end]==tile.pixels[i])end++;
                float x0=x+(i&15)/16f,x1=x0+(end-i)/16f,z0=z+(i>>4)/16f,z1=z0+1/16f;
                int alpha=(int)(tone*fade);
                vertex(out,pose,x0,y,z0,alpha);vertex(out,pose,x0,y,z1,alpha);
                vertex(out,pose,x1,y,z1,alpha);vertex(out,pose,x1,y,z0,alpha);
                i=end;
            }
        }
        if(out!=null)buffers.endBatch(SHADOW);
    }
    private static void vertex(VertexConsumer out,Matrix4f pose,float x,float y,float z,int alpha){
        out.vertex(pose,x,y,z).color(4,5,8,alpha).uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
            .uv2(0).normal(0,1,0).endVertex();
    }
}
