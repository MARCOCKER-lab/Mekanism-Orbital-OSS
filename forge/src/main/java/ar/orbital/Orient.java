package ar.orbital;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** El estado por defecto conserva la pose usada por las estructuras y partidas previas. */
final class Orient {
    static final net.minecraft.world.level.block.state.properties.DirectionProperty FACE=BlockStateProperties.HORIZONTAL_FACING;
    private static final Map<BlockState,VoxelShape> rotated=new ConcurrentHashMap<>();
    static Direction initial(String key,boolean machine){
        return switch(key){
            case "terminal_iss","terminal_nave","terminal_lunar","puesto_radio","orb_rack_terreno","orb_rack_datos","puerta_estanca" -> Direction.EAST;
            case "orb_rack_ciencias","orb_rack_aire" -> Direction.WEST;
            default -> machine?Direction.SOUTH:Direction.NORTH;
        };
    }
    static int steps(BlockState state){
        if(!state.hasProperty(FACE))return 0;
        return (state.getValue(FACE).get2DDataValue()-state.getBlock().defaultBlockState().getValue(FACE).get2DDataValue())&3;
    }
    private static Rotation rotation(BlockState state){
        return switch(steps(state)){
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }
    static BlockPos offset(BlockState state,BlockPos delta){return delta.rotate(rotation(state));}
    static BlockState part(BlockState state,BlockState part){return part.rotate(rotation(state));}
    static VoxelShape shape(BlockState state,VoxelShape original){
        int turns=steps(state);
        if(turns==0||original==Shapes.block()||original.isEmpty())return original;
        return rotated.computeIfAbsent(state,key->{
            var result=original;
            for(int i=0;i<turns;i++){
                var next=new VoxelShape[]{Shapes.empty()};
                result.forAllBoxes((x,y,z,X,Y,Z)->next[0]=Shapes.or(next[0],Shapes.box(1-Z,y,x,1-z,Y,X)));
                result=next[0].optimize();
            }
            return result;
        });
    }
    static boolean wall(String key){return "pasamanos".equals(key)||"anclaje_mural".equals(key);}
    private Orient(){}
}
