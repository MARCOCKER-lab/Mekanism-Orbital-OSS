package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Un mismo perfil en el piso, en los pilares y en la parte alta del puente. */
final class AssemblyRail extends Orbital.Fitting {
    static final BooleanProperty VERTICAL=BooleanProperty.create("vertical");
    private static final VoxelShape FLOOR=Shapes.or(
        Block.box(0,0,4,16,1.5,12),Block.box(4,1.5,0,12,2.5,16),
        Block.box(7,2.5,0,9,4.5,16),Block.box(6,4.5,0,10,6,16),
        Block.box(4,2.5,6,6,3.5,10),Block.box(10,2.5,6,12,3.5,10));
    private static final VoxelShape WALL=verticalShape();

    AssemblyRail(){
        super("riel");
        registerDefaultState(defaultBlockState().setValue(VERTICAL,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        super.createBlockStateDefinition(builder);builder.add(VERTICAL);
    }
    private static VoxelShape verticalShape(){
        // Mismo giro X=90 que la variante del modelo. La cara norte queda libre.
        VoxelShape[] result={Shapes.empty()};
        FLOOR.forAllBoxes((x,y,z,X,Y,Z)->result[0]=Shapes.or(result[0],Shapes.box(x,z,1-Y,X,Z,1-y)));
        return result[0].optimize();
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos p,CollisionContext context){
        return Orient.shape(state,state.getValue(VERTICAL)?WALL:FLOOR);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        Direction side=ctx.getClickedFace();
        var support=ctx.getLevel().getBlockState(ctx.getClickedPos().relative(side.getOpposite()));
        if(support.is(this)){
            // Continuar el eje de la vía sin exigir una orientación precisa de la cámara.
            boolean vertical=support.getValue(VERTICAL);
            if(vertical&&side.getAxis().isVertical()||
                !vertical&&side.getAxis()==support.getValue(Orient.FACE).getAxis())return support;
        }
        if(side.getAxis().isHorizontal()&&!ctx.isSecondaryUseActive())
            return defaultBlockState().setValue(VERTICAL,true).setValue(Orient.FACE,side);
        return defaultBlockState().setValue(Orient.FACE,ctx.getHorizontalDirection().getOpposite());
    }
    static BlockState profile(String group,BlockPos local){
        var base=Orbital.block("riel").defaultBlockState();
        if(group.equals("torre"))return base.setValue(VERTICAL,true).setValue(Orient.FACE,Direction.EAST);
        if(group.equals("portico"))return local.getY()==61?base.setValue(Orient.FACE,Direction.EAST):
            base.setValue(VERTICAL,true).setValue(Orient.FACE,Direction.SOUTH);
        return base;
    }
}
