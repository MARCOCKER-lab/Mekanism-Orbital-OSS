package ar.orbital;

import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public class OrientationTests {
    @GameTest(template="empty")
    public static void bunks(GameTestHelper h){
        var level=h.getLevel();
        var head=h.absolutePos(new BlockPos(2,2,2));
        var bunk=(Bunk)Orbital.block("litera");
        for(var facing:Direction.Plane.HORIZONTAL){
            var foot=head.relative(facing.getOpposite());
            var neighbor=head.relative(facing.getClockWise());
            var neighborFoot=foot.relative(facing.getClockWise());
            placeBed(h,neighbor,facing);
            for(var target:new BlockPos[]{head,foot}){
                placeBed(h,head,facing);
                var top=level.getBlockState(head);
                var bottom=level.getBlockState(foot);
                h.assertTrue(top.is(bunk)&&bottom.is(Orbital.block("orb_pie_litera"))
                    &&top.getValue(BedBlock.FACING)==facing&&bottom.getValue(BedBlock.FACING)==facing,
                    "bed placement "+facing);
                h.assertTrue(Bunk.head(bottom,foot).equals(head)&&Bunk.head(top,head).equals(head)
                    &&Bunk.other(bottom,foot).equals(head)&&Bunk.other(top,head).equals(foot),"bed pairing "+facing);
                for(boolean occupied:new boolean[]{true,false}){
                    ((Bunk)bottom.getBlock()).setBedOccupied(bottom,level,foot,null,occupied);
                    h.assertTrue(level.getBlockState(head).getValue(BedBlock.OCCUPIED)==occupied
                        &&level.getBlockState(foot).getValue(BedBlock.OCCUPIED)==occupied
                        &&!level.getBlockState(neighbor).getValue(BedBlock.OCCUPIED),"shared occupancy "+facing);
                }
                level.destroyBlock(target,true);
                h.assertTrue(level.isEmptyBlock(head)&&level.isEmptyBlock(foot),"remaining half at "+target);
                h.assertTrue(level.getBlockState(neighbor)==top&&level.getBlockState(neighborFoot)==bottom,
                    "adjacent bed damaged "+facing);
                var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(head).inflate(1.5));
                int expected=level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)?1:0;
                h.assertTrue(drops.size()==expected&&drops.stream().allMatch(e->e.getItem().is(bunk.asItem())
                    &&e.getItem().getCount()==1),"bed drop count "+drops.size()+" at "+target);
                drops.forEach(ItemEntity::discard);
            }
            level.removeBlock(neighbor,false);
            // La posición donde iría el pie ya pertenece a una cama perpendicular.
            var perpendicular=facing.getClockWise();
            var otherHead=foot.relative(perpendicular);
            placeBed(h,otherHead,perpendicular);
            var context=new DirectionalPlaceContext(level,head,facing.getOpposite(),new ItemStack(bunk),Direction.UP);
            h.assertTrue(bunk.getStateForPlacement(context)==null,"blocked foot accepted "+facing);
            level.setBlockAndUpdate(head,bunk.defaultBlockState().setValue(BedBlock.FACING,facing));
            level.removeBlock(head,false);
            h.assertTrue(level.getBlockState(foot).is(Orbital.block("orb_pie_litera"))
                &&level.getBlockState(otherHead).is(bunk),"removed unrelated foot "+facing);
            level.removeBlock(otherHead,false);
        }
        h.succeed();
    }

    private static void placeBed(GameTestHelper h,BlockPos head,Direction facing){
        var bed=(BlockItem)Orbital.item("litera");
        var context=new DirectionalPlaceContext(h.getLevel(),head,facing.getOpposite(),new ItemStack(bed),Direction.UP);
        h.assertTrue(bed.place(context).consumesAction(),"failed to place bed "+facing+" at "+head);
    }

    @GameTest(template="empty")
    public static void wallMounts(GameTestHelper h){
        var level=h.getLevel();
        var p=h.absolutePos(new BlockPos(2,2,2));
        for(String kind:new String[]{"pasamanos","anclaje_mural"})for(var facing:Direction.Plane.HORIZONTAL){
            var wall=p.relative(facing.getOpposite());
            var block=Orbital.block(kind);
            // El jugador mira de costado. La cara pulsada define la orientación.
            var ctx=new DirectionalPlaceContext(level,p,facing.getClockWise(),new ItemStack(block),facing);
            h.assertTrue(block.getStateForPlacement(ctx)==null,"floating "+kind+" "+facing);
            level.setBlockAndUpdate(wall,Blocks.IRON_BLOCK.defaultBlockState());
            var state=block.getStateForPlacement(ctx);
            h.assertTrue(state!=null&&state.getValue(Orient.FACE)==facing,"wall mount "+kind+" "+facing);
            level.setBlockAndUpdate(p,state);
            var shape=state.getShape(level,p);
            var axis=facing.getAxis();
            boolean positive=facing.getAxisDirection()==Direction.AxisDirection.POSITIVE;
            h.assertTrue(positive?shape.min(axis)==0&&shape.max(axis)<.5:shape.max(axis)==1&&shape.min(axis)>.5,
                "detached outline "+kind+" "+facing);
            h.assertTrue(state.getCollisionShape(level,p).isEmpty(),"blocked passage "+kind+" "+facing);
            level.removeBlock(p,false);
            level.removeBlock(wall,false);
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void orientedMachines(GameTestHelper h){
        var p=h.absolutePos(new BlockPos(2,2,2));
        var dish=Orbital.block("parabola").defaultBlockState();
        var terminal=Orbital.block("terminal_iss").defaultBlockState();
        var volume=Volumes.shape("parabola");
        Set<BlockPos> footprint=volume.getPositions(BlockPos.ZERO,dish).collect(Collectors.toSet());
        h.assertTrue(footprint.contains(new BlockPos(0,6,3))&&!footprint.contains(new BlockPos(0,6,-3)),
            "dish receiver must point south by default");
        for(var rotation:Rotation.values()){
            var facing=rotation.rotate(Direction.SOUTH);
            var rotated=dish.setValue(Orient.FACE,facing);
            var expected=footprint.stream().map(delta->p.offset(delta.rotate(rotation))).collect(Collectors.toSet());
            h.assertTrue(volume.getPositions(p,rotated).collect(Collectors.toSet()).equals(expected),"dish footprint "+facing);
            h.assertTrue(Orient.part(rotated,terminal).getValue(Orient.FACE)==rotation.rotate(Direction.EAST),
                "terminal lost its relative facing "+facing);
            var press=Orbital.block("laminador").defaultBlockState().setValue(Orient.FACE,facing);
            var boxes=press.getCollisionShape(h.getLevel(),p).toAabbs();
            double x=facing.getStepX(),z=facing.getStepZ();
            h.assertTrue(boxes.stream().anyMatch(b->b.contains(.5+x,.2,.5+z))
                &&boxes.stream().noneMatch(b->b.contains(.5+x,1,.5+z))
                &&boxes.stream().anyMatch(b->b.contains(.5-x,1,.5-z)),"press tray collision "+facing);
        }
        h.succeed();
    }
}
