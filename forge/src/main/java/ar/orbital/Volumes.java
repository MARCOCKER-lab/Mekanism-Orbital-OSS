package ar.orbital;


import java.util.*;
import mekanism.common.block.attribute.AttributeHasBounding;
import mekanism.common.tile.TileEntityBoundingBlock;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.shapes.*;

final class Volumes {
    private static final List<BlockPos> PRESS_CELLS=BlockPos.betweenClosedStream(-1,0,-1,1,1,1)
        .map(BlockPos::immutable).toList();
    private static final AttributeHasBounding PRESS=new AttributeHasBounding((p,s,out)->{
        for(var cell:PRESS_CELLS)if(!cell.equals(BlockPos.ZERO))out.add(p.offset(cell));
    });
    // Cada contacto apunta al vecino externo y conserva la cara de salida de la máquina.
    record Contact(BlockPos offset,Direction face){}
    private static final List<Contact> SINGLE_CONTACTS=outside(List.of(BlockPos.ZERO));
    private static final List<Contact> PRESS_CONTACTS=outside(PRESS_CELLS);
    private static List<Contact> outside(List<BlockPos> cells){
        var contacts=new ArrayList<Contact>();
        for(Direction face:Direction.values())for(var cell:cells){
            var offset=cell.relative(face);
            if(!cells.contains(offset))contacts.add(new Contact(offset,face));
        }
        return List.copyOf(contacts);
    }
    static List<Contact> contacts(Machine machine){
        // Los núcleos colocados sin carcasa conservan sus seis vecinos inmediatos.
        if(machine.former()&&machine.getLevel().getBlockEntity(machine.getBlockPos().above()) instanceof TileEntityBoundingBlock proxy
                &&machine.getBlockPos().equals(proxy.getMainPos()))return PRESS_CONTACTS;
        return SINGLE_CONTACTS;
    }
    private static final AttributeHasBounding DISH=new AttributeHasBounding((p,s,out)->{
        for(int y=1;y<=8;y++){
            if(y<=2){out.add(p.above(y));continue;}
            for(int x=-3;x<=3;x++)for(int z=-2;z<=3;z++)
                if(x*x+(y-5.5)*(y-5.5)<13&&(z<2||Math.abs(x)<2&&y>=5))
                    out.add(p.offset(Orient.offset(s,new BlockPos(x,y,z))));
        }
    });
    private static final AttributeHasBounding DESK=new AttributeHasBounding((p,s,out)->out.add(p.above()));
    static AttributeHasBounding shape(String kind){
        return switch(kind){case "laminador"->PRESS;case "parabola"->DISH;case "escritorio"->DESK;default->null;};
    }
    static final VoxelShape BODY=Shapes.or(Block.box(-16,0,-16,32,27,0),Block.box(-16,0,0,32,32,16),
        Block.box(-5,0,16,21,6,32));
    static final VoxelShape ANTENNA=Shapes.or(Block.box(0,0,0,16,13,16),Block.box(3,13,3,13,61,13),
        Block.box(-20,46,-8,36,60,23),Block.box(-40,60,-16,56,111,28),Block.box(-22,111,-23,38,138,18),
        Block.box(2,90,15,14,113,50));
    static final VoxelShape CONSOLE=Shapes.or(Block.box(0,0,1,16,14,16),Block.box(-2,14,3,18,26,7));
    static VoxelShape collision(String type){
        return switch(type){case "laminador"->BODY;case "parabola"->ANTENNA;case "escritorio"->CONSOLE;default->Shapes.block();};
    }
    static BlockPos obstacle(String name,Level l,BlockPos p,BlockState s,Player player){
        var shape=shape(name);if(shape==null)return null;
        return shape.getPositions(p,s).filter(q->l.isOutsideBuildHeight(q)||!l.getWorldBorder().isWithinBounds(q)||!l.hasChunkAt(q)
            ||!l.isEmptyBlock(q)||player!=null&&!l.mayInteract(player,q)).findFirst().orElse(null);
    }
    static void install(String kind,Level l,BlockPos pos,BlockState s){
        var shape=shape(kind);
        if(shape!=null&&!l.isClientSide&&obstacle(kind,l,pos,s,null)==null)shape.placeBoundingBlocks(l,pos,s);
    }
    static void remove(String kind,Level l,BlockPos pos,BlockState s){
        var shape=shape(kind);
        if(shape!=null&&!l.isClientSide)shape.getPositions(pos,s).forEach(q->{
            if(l.getBlockEntity(q) instanceof TileEntityBoundingBlock proxy&&pos.equals(proxy.getMainPos()))l.removeBlock(q,false);
        });
    }
}
