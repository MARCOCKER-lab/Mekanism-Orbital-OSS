package ar.orbital;

import java.util.Arrays;
import java.util.List;
import mekanism.api.Action;
import mekanism.api.chemical.gas.GasStack;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public class SideConfigTests {
    private static boolean change(Machine m,int channel,Direction face,int mode){
        return SideConfig.configure(m,"side/"+channel+"/"+face.ordinal()+"/"+mode);
    }
    @GameTest(template="empty")
    public static void separateChannels(GameTestHelper h){
        var pos=new BlockPos(2,2,2);
        h.setBlock(pos,Orbital.block("controlador"));
        h.setBlock(pos.west(),Orbital.block("puerto_fluido"));
        var pad=(Machine)h.getBlockEntity(pos);
        var oldPort=(Machine)h.getBlockEntity(pos.west());
        var face=Direction.UP;
        var energy=pad.getCapability(ForgeCapabilities.ENERGY,face);
        var strict=pad.getCapability(Capabilities.STRICT_ENERGY,face);
        var bottom=pad.getCapability(ForgeCapabilities.ENERGY,Direction.DOWN);
        var gas=pad.getCapability(Capabilities.GAS_HANDLER,face);
        var fluid=pad.getCapability(ForgeCapabilities.FLUID_HANDLER,face);
        var items=pad.getCapability(ForgeCapabilities.ITEM_HANDLER,face);
        var heldFE=energy.orElseThrow(IllegalStateException::new);
        h.assertTrue(strict.isPresent()&&change(pad,3,face,0),"energy disabled");
        h.assertTrue(!energy.isPresent()&&!strict.isPresent()&&bottom.isPresent()
            &&gas.isPresent()&&fluid.isPresent()&&items.isPresent(),"only energy on top invalidated");
        h.assertTrue(!heldFE.canReceive()&&heldFE.receiveEnergy(1,false)==0&&pad.store.fe==0,"stale cable");
        var water=new FluidStack(Stores.liquid(0),500);
        var heldFluid=fluid.orElseThrow(IllegalStateException::new);
        h.assertTrue(change(pad,1,face,0)&&!fluid.isPresent()&&heldFluid.fill(water,FluidAction.EXECUTE)==0,"stale pipe");
        h.assertTrue(oldPort.getCapability(ForgeCapabilities.FLUID_HANDLER,face).orElseThrow(IllegalStateException::new)
            .fill(water,FluidAction.EXECUTE)==500&&pad.store.fluid[0]==500,"independent legacy port");
        var sheet=new ItemStack(Orbital.item("chapa"),2);
        h.assertTrue(change(pad,0,face,1)&&!items.isPresent()&&pad.store.insert(sheet.copy(),false),"item input");
        var input=pad.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(IllegalStateException::new);
        h.assertTrue(input.insertItem(0,sheet.copy(),false).isEmpty()&&input.extractItem(27,2,false).isEmpty(),"protected output");
        h.assertTrue(change(pad,0,face,2)&&input.insertItem(1,sheet.copy(),false).getCount()==2,"stale item input");
        var output=pad.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(IllegalStateException::new);
        h.assertTrue(!output.isItemValid(0,sheet)&&output.extractItem(0,2,false).isEmpty()
            &&output.extractItem(27,2,true).getCount()==2&&output.extractItem(27,2,false).getCount()==2
            &&pad.store.count("chapa")==2,"only finished items extracted");
        for(String invalid:List.of("side/4/1/1","side/2/6/1","side/2/1/4","side/3/1/2","side/1/1/3","side/2/1/2",
            "side/0/1/2","side/0//1","side/0/1/0x","side/reset/"))
            h.assertFalse(SideConfig.configure(pad,invalid),"invalid or repeated request "+invalid);
        var saved=pad.saveWithoutMetadata().copy();
        var packet=pad.getUpdateTag();
        h.assertTrue(SideConfig.configure(pad,"side/reset")&&pad.getCapability(Capabilities.STRICT_ENERGY,face).isPresent(),
            "reset energy");
        var replica=new Machine(pad.getBlockPos(),pad.getBlockState());
        for(var tag:List.of(saved,packet)){
            replica.load(tag);
            h.assertTrue(SideConfig.mode(replica,0,face)==2&&SideConfig.mode(replica,1,face)==0
                &&SideConfig.mode(replica,2,face)==1&&SideConfig.mode(replica,3,face)==0,"saved or network side snapshot");
        }
        var broken=new byte[24];
        Arrays.fill(broken,(byte)-1);
        saved.putByteArray("sideModes",broken);
        replica.load(saved);
        h.assertTrue(SideConfig.mode(replica,1,face)==1&&SideConfig.mode(replica,3,face)==1,"bounded saved modes");
        saved.remove("sideModes");
        replica.load(saved);
        h.assertTrue(SideConfig.mode(replica,0,face)==3&&SideConfig.mode(replica,2,face)==1,"legacy defaults");
        h.assertTrue(pad.toggleSide(face)&&change(pad,2,face,1)&&!SideConfig.isolated(pad,face)
            &&!pad.getCapability(ForgeCapabilities.ENERGY,face).isPresent()
            &&!pad.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()
            &&!pad.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent()
            &&pad.getCapability(Capabilities.GAS_HANDLER,face).isPresent(),"opened one channel only");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void reactorFaces(GameTestHelper h){
        var level=h.getLevel();
        var center=h.absolutePos(new BlockPos(2,2,2));
        var front=Direction.EAST;
        var pos=center.relative(front);
        level.setBlockAndUpdate(pos,Orbital.block("nucleo").defaultBlockState().setValue(Orient.FACE,front));
        var core=(Machine)level.getBlockEntity(pos);
        Frames.shapes.get("nucleo").forEach((local,type)->{
            if(type.startsWith("puerto_"))
                level.setBlockAndUpdate(pos.offset(Frames.offset(core,"nucleo",local)),Orbital.block(type).defaultBlockState());
        });
        var left=front.getClockWise();
        var right=left.getOpposite();
        var inlet=(Machine)level.getBlockEntity(center.relative(left));
        var outlet=(Machine)level.getBlockEntity(center.relative(right));
        var stale=outlet.getCapability(Capabilities.GAS_HANDLER,right);
        var cached=stale.orElseThrow(IllegalStateException::new);
        h.assertTrue(change(core,2,left,1)&&change(core,2,right,2)&&!stale.isPresent(),"gas ports follow rotated reactor");
        var input=inlet.getCapability(Capabilities.GAS_HANDLER,left).orElseThrow(IllegalStateException::new);
        var output=outlet.getCapability(Capabilities.GAS_HANDLER,right).orElseThrow(IllegalStateException::new);
        var hydrogen=new GasStack(Stores.chemical(1),2000);
        core.store.gas[3]=1000;
        input.setChemicalInTank(3,GasStack.EMPTY);
        h.assertTrue(input.extractChemical(1000,Action.SIMULATE).isEmpty()&&core.store.gas[3]==1000
            &&input.insertChemical(hydrogen,Action.EXECUTE).isEmpty(),"gas input only");
        h.assertTrue(output.insertChemical(hydrogen,Action.SIMULATE).getAmount()==2000
            &&cached.insertChemical(hydrogen,Action.EXECUTE).getAmount()==2000&&core.store.gas[1]==2000,"gas output only");
        var methane=output.extractChemical(1000,Action.SIMULATE);
        h.assertTrue(methane.getType()==Stores.chemical(3)&&methane.getAmount()==1000
            &&output.extractChemical(methane,Action.EXECUTE).getAmount()==1000&&core.store.gas[3]==0,"methane output");
        var water=level.getBlockEntity(center.below());
        var pipe=water.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.DOWN);
        h.assertTrue(pipe.isPresent()&&!change(core,1,Direction.DOWN,1)&&change(core,1,Direction.DOWN,0)
            &&!pipe.isPresent()&&!water.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.DOWN).isPresent(),"bottom valve");
        core.store.fluid[0]=500;
        h.assertTrue(SideConfig.configure(core,"side/reset")&&water.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.DOWN)
            .orElseThrow(IllegalStateException::new).drain(500,FluidAction.EXECUTE).getAmount()==500,"reconnected water");
        h.succeed();
    }
}
