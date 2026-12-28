package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

/** Lámparas integradas en las bandejas. El balance energético lo cobra LunarNight una sola vez. */
final class GreenhouseLights extends Orbital.Fitting {
    private static final int[] ROWS={-1,0,1,2,3};
    GreenhouseLights(){
        super("cultivo");
        registerDefaultState(defaultBlockState().setValue(LIT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }
    private static boolean inside(BlockPos pos,CompoundTag t){
        if(!t.getBoolean("huerta")||!t.contains("site"))return false;
        var anchor=Book.site(t).offset(-1,0,-13);
        int dz=anchor.getZ()-pos.getZ();
        return pos.getX()==anchor.getX()&&pos.getY()==anchor.getY()&&dz>=0&&dz%7==0&&dz/7<t.getInt("modules");
    }
    // El controlador ya lee las reservas del equipo una vez por segundo. Con
    // corriente los módulos se encienden por pares. El corte sí es instantáneo.
    static void update(Machine m,CompoundTag t,boolean active){
        if(!(m.getLevel() instanceof ServerLevel level)||level.dimension()!=Orbital.MOON||!inside(m.getBlockPos(),t))return;
        for(int i=0;i<ROWS.length;i++)for(int dx=0;dx<=2;dx+=2){
            var p=m.getBlockPos().offset(dx,0,ROWS[i]);
            if(!level.hasChunkAt(p))continue;
            var state=level.getBlockState(p);
            if(!(state.getBlock() instanceof GreenhouseLights light)||state.getValue(LIT)==active)continue;
            if(!active)level.setBlock(p,state.setValue(LIT,false),Block.UPDATE_CLIENTS);
            else level.scheduleTick(p,light,1+i*3);
        }
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(level.dimension()!=Orbital.MOON||state.getValue(LIT))return;
        for(int dz:ROWS)for(int dx=0;dx<=2;dx+=2){
            var controller=pos.offset(-dx,0,-dz);
            if(!level.hasChunkAt(controller)||!(level.getBlockEntity(controller) instanceof Machine m)
                ||!m.kind().equals("cultivos")||!WorkshopEffects.ACTIVE.equals(m.info))continue;
            var t=Book.get(level.getServer()).teams.getCompound(m.team);
            if(!inside(controller,t)||!t.getBoolean("huertaLit"))continue;
            level.setBlock(pos,state.setValue(LIT,true),Block.UPDATE_CLIENTS);
            return;
        }
    }
}
