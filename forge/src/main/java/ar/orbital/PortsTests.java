package ar.orbital;

import java.util.List;
import java.util.UUID;
import mekanism.api.Action;
import mekanism.api.chemical.gas.GasStack;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public class PortsTests {
    private static final List<Capability<?>> INPUTS=List.of(ForgeCapabilities.ENERGY,Capabilities.STRICT_ENERGY,
        ForgeCapabilities.FLUID_HANDLER,Capabilities.GAS_HANDLER,ForgeCapabilities.ITEM_HANDLER);

    private static Machine install(GameTestHelper h,BlockPos pos,String kind,UUID owner){
        Habitat.place(h.getLevel(),pos,kind,owner.toString());
        var machine=(Machine)h.getLevel().getBlockEntity(pos);
        machine.setOwnerUUID(owner);
        return machine;
    }

    @GameTest(template="empty")
    public static void directInputs(GameTestHelper h){
        var pad=install(h,h.absolutePos(new BlockPos(2,2,2)),"controlador",UUID.randomUUID());
        h.assertFalse(Frames.shapes.get("base").values().stream().anyMatch(k->k.startsWith("puerto_")),
            "launch pad still requires separate ports");
        // Sin ningún auxiliar en el mundo. Se usan las vistas laterales, no la vista interna.
        var power=pad.getCapability(ForgeCapabilities.ENERGY,Direction.UP).orElseThrow(IllegalStateException::new);
        var fluid=pad.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.WEST).orElseThrow(IllegalStateException::new);
        var gas=pad.getCapability(Capabilities.GAS_HANDLER,Direction.EAST).orElseThrow(IllegalStateException::new);
        var items=pad.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.DOWN).orElseThrow(IllegalStateException::new);
        h.assertTrue(power.receiveEnergy(60000,true)==60000&&pad.store.fe==0,"FE simulation");
        h.assertTrue(power.receiveEnergy(60000,false)==60000&&pad.store.fe==60000
            &&power.extractEnergy(1,false)==0,"direct FE input");
        h.assertTrue(fluid.getTanks()==4&&fluid.fill(new FluidStack(Fluids.LAVA,250),FluidAction.EXECUTE)==0,
            "unexpected liquid accepted");
        for(int i=0;i<4;i++){
            var stack=new FluidStack(Stores.liquid(i),1000+i);
            h.assertTrue(fluid.fill(stack,FluidAction.SIMULATE)==1000+i&&pad.store.fluid[i]==0,"fill simulation "+i);
            h.assertTrue(fluid.fill(stack,FluidAction.EXECUTE)==1000+i&&pad.store.fluid[i]==1000+i,
                "wrong tank "+i);
        }
        h.assertTrue(fluid.drain(500,FluidAction.EXECUTE).isEmpty(),"input drained");
        var oxygen=new GasStack(Stores.chemical(0),6000);
        h.assertTrue(gas.insertChemical(new GasStack(Stores.chemical(1),500),Action.EXECUTE).getAmount()==500,
            "hydrogen in oxygen tank");
        h.assertTrue(gas.insertChemical(oxygen,Action.SIMULATE).isEmpty()&&pad.store.gas[0]==0,"oxygen simulation");
        h.assertTrue(gas.insertChemical(oxygen,Action.EXECUTE).isEmpty()&&pad.store.gas[0]==6000,"oxygen input");
        var sheet=new ItemStack(Orbital.item("chapa"),3);
        h.assertTrue(items.insertItem(27,sheet,false).getCount()==3&&items.insertItem(0,sheet,true).isEmpty()
            &&pad.store.count("chapa")==0,"item simulation or output injection");
        h.assertTrue(items.insertItem(0,sheet,false).isEmpty()&&items.extractItem(0,1,false).isEmpty()
            &&pad.store.count("chapa")==3,"cargo input");

        for(Direction face:Direction.values()){
            var previous=INPUTS.stream().map(cap->pad.getCapability(cap,face)).toList();
            var neighbor=pad.getCapability(ForgeCapabilities.ENERGY,face.getOpposite());
            h.assertTrue(previous.stream().allMatch(v->v.isPresent()),"missing input "+face);
            h.assertTrue(pad.toggleSide(face)&&previous.stream().noneMatch(v->v.isPresent())
                &&neighbor.isPresent(),"stale or unrelated connection "+face);
            var saved=pad.saveWithoutMetadata().copy();
            pad.load(saved);
            h.assertTrue(pad.state.getBoolean("off"+face.ordinal())&&pad.getUpdateTag().getCompound("state")
                .getBoolean("off"+face.ordinal()),"isolation lost "+face);
            for(var cap:INPUTS)h.assertFalse(pad.getCapability(cap,face).isPresent(),"isolated input "+face);
            h.assertTrue(!pad.toggleSide(face)&&INPUTS.stream().allMatch(cap->pad.getCapability(cap,face).isPresent()),
                "failed to reconnect "+face);
        }
        h.assertTrue(pad.store.fe==60000&&pad.store.gas[0]==6000&&pad.store.count("chapa")==3,
            "buffer changed during configuration");
        for(int i=0;i<4;i++)h.assertTrue(pad.store.fluid[i]==1000+i,"liquid changed during configuration "+i);
        h.succeed();
    }

    @GameTest(template="empty")
    public static void legacyInputs(GameTestHelper h){
        var home=h.absolutePos(new BlockPos(2,2,2));
        var owner=UUID.randomUUID();
        var pad=install(h,home,"controlador",owner);
        var water=install(h,home.west(),"puerto_fluido",owner);
        var fuel=install(h,home.west(2),"puerto_fluido",owner);
        var power=install(h,home.east(),"puerto_fe",owner);
        var oxygen=install(h,home.east(2),"puerto_gas",owner);
        var cargo=install(h,home.east(3),"puerto_datos",owner);
        var ports=List.of(water,fuel,power,oxygen,cargo);
        for(var port:ports){
            h.assertTrue(port.connected()==pad,"legacy connection "+port.kind());
            var pos=port.getBlockPos();
            h.assertTrue(Frames.extension(h.getLevel(),pos,"base",pos.subtract(Frames.axis(pad))),
                "legacy block invalidates platform "+port.kind());
            for(var cap:INPUTS){
                boolean expected=port==power?cap==ForgeCapabilities.ENERGY||cap==Capabilities.STRICT_ENERGY
                    :port==oxygen?cap==Capabilities.GAS_HANDLER
                    :port==cargo?cap==ForgeCapabilities.ITEM_HANDLER:cap==ForgeCapabilities.FLUID_HANDLER;
                h.assertTrue(port.getCapability(cap,Direction.UP).isPresent()==expected,"legacy type "+port.kind());
            }
        }
        var oldPipe=water.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.UP);
        var otherPipe=fuel.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.UP);
        var cable=power.getCapability(ForgeCapabilities.ENERGY,Direction.UP);
        var data=cargo.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP);
        cable.orElseThrow(IllegalStateException::new).receiveEnergy(100,false);
        pad.getCapability(ForgeCapabilities.ENERGY,Direction.UP).orElseThrow(IllegalStateException::new).receiveEnergy(50,false);
        oldPipe.orElseThrow(IllegalStateException::new).fill(new FluidStack(Stores.liquid(0),800),FluidAction.EXECUTE);
        otherPipe.orElseThrow(IllegalStateException::new).fill(new FluidStack(Stores.liquid(0),200),FluidAction.EXECUTE);
        data.orElseThrow(IllegalStateException::new).insertItem(0,new ItemStack(Orbital.item("chapa")),false);
        oxygen.getCapability(Capabilities.GAS_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new)
            .insertChemical(new GasStack(Stores.chemical(0),1000),Action.EXECUTE);
        h.assertTrue(pad.store.fe==150&&pad.store.fluid[0]==1000&&pad.store.gas[0]==1000
            &&pad.store.count("chapa")==1,"legacy buffers not shared exactly once");
        for(var port:ports)h.assertTrue(port.store.fe==0&&port.store.fluid[0]==0&&port.store.gas[0]==0
            &&port.store.count("chapa")==0,"duplicate in "+port.kind());
        water.toggleSide(Direction.UP);
        h.assertTrue(!oldPipe.isPresent()&&otherPipe.isPresent(),"legacy valve changed a second pipe");
        h.getLevel().removeBlock(home,false);
        h.assertTrue(!otherPipe.isPresent()&&!cable.isPresent()&&!data.isPresent(),"port cached removed controller");
        var replacement=install(h,home,"controlador",UUID.randomUUID());
        for(var port:ports){
            h.assertTrue(port.connected()==null,"foreign controller "+port.kind());
            for(var cap:INPUTS)h.assertFalse(port.getCapability(cap,Direction.SOUTH).isPresent(),"foreign access "+port.kind());
        }
        h.assertTrue(replacement.store.fe==0&&replacement.store.fluid[0]==0&&replacement.store.gas[0]==0
            &&replacement.store.count("chapa")==0,"foreign buffers inherited");
        h.succeed();
    }
}
