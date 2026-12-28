package ar.orbital;

import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Revestimiento visual al construir la malla del chunk. No cambia los bloques del mundo. */
@Mod.EventBusSubscriber(modid=Orbital.MOD,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ReactorCasing {
    private static final ResourceLocation CORNER=Orbital.id("block/reactor_corner"),
        BEAM=Orbital.id("block/reactor_beam"),RISER=Orbital.id("block/reactor_riser");
    private static final ModelProperty<BakedModel> CASING=new ModelProperty<>();

    @SubscribeEvent public static void resources(ModelEvent.RegisterAdditional event){
        event.register(CORNER);event.register(BEAM);event.register(RISER);
    }
    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event){
        var models=event.getModels();
        for(String key:List.of("estructura","revestimiento")){
            boolean corner=key.equals("estructura");
            // Desde una esquina, el centro está en una de ocho diagonales. Desde
            // una arista hay doce candidatas. Se calculan una vez por recarga.
            var offsets=BlockPos.betweenClosedStream(-1,-1,-1,1,1,1)
                .filter(p->p.distManhattan(BlockPos.ZERO)==(corner?3:2))
                .map(BlockPos::immutable).toList();
            var horizontal=models.get(corner?CORNER:BEAM);
            var vertical=models.get(RISER);
            if(horizontal==null||vertical==null)continue;
            for(var state:Orbital.block(key).getStateDefinition().getPossibleStates()){
                var id=BlockModelShaper.stateToModelLocation(state);
                models.computeIfPresent(id,(k,m)->new Panel(m,offsets,horizontal,vertical));
            }
        }
    }

    private static final class Panel extends BakedModelWrapper<BakedModel> {
        private final List<BlockPos> offsets;
        private final BakedModel horizontal,vertical;
        Panel(BakedModel model,List<BlockPos> offsets,BakedModel horizontal,BakedModel vertical){
            super(model);this.offsets=offsets;this.horizontal=horizontal;this.vertical=vertical;
        }
        @Override public ModelData getModelData(BlockAndTintGetter level,BlockPos pos,BlockState state,ModelData data){
            var original=super.getModelData(level,pos,state,data);
            var center=new BlockPos.MutableBlockPos();
            for(var offset:offsets){
                center.setWithOffset(pos,offset);
                if(!level.getBlockState(center).is(Orbital.block("controlador")))continue;
                for(var dir:Direction.Plane.HORIZONTAL){
                    var face=level.getBlockState(center.relative(dir));
                    if(face.is(Orbital.block("nucleo"))&&face.getValue(Orient.FACE)==dir){
                        // La toma de calor del frente sigue usando su propio radiador.
                        if(offset.getY()==0&&center.relative(dir).relative(dir.getCounterClockWise()).equals(pos))continue;
                        return original.derive().with(CASING,offset.getY()==0?vertical:horizontal).build();
                    }
                }
            }
            return original;
        }
        @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random,ModelData data,RenderType layer){
            var panel=data.get(CASING);
            return (panel==null?originalModel:panel).getQuads(state,side,random,data,layer);
        }
    }
    private ReactorCasing(){}
}
