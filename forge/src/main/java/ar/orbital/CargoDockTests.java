package ar.orbital;

import java.util.UUID;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.util.UnitDisplayUtils.EnergyUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class CargoDockTests {
    private static ItemStack box(){
        var box=new ItemStack(Items.BLUE_SHULKER_BOX);
        var ice=new ItemStack(Items.BLUE_ICE,17).save(new CompoundTag());
        ice.putByte("Slot",(byte)4);
        var contents=new ListTag();contents.add(ice);
        var data=new CompoundTag();data.put("Items",contents);
        BlockItem.setBlockEntityData(box,BlockEntityType.SHULKER_BOX,data);
        return box;
    }

    @GameTest(template="empty")
    public static void cargoDock(GameTestHelper h){
        var source=new BlockPos(1,1,1);var target=new BlockPos(4,1,1);
        h.setBlock(source,Orbital.block("terminal_iss"));h.setBlock(target,Orbital.block("terminal_lunar"));
        var station=(Machine)h.getBlockEntity(source);var colony=(Machine)h.getBlockEntity(target);
        String team="dock-"+UUID.randomUUID();
        station.team=colony.team=team;
        var book=new Book();var t=book.read(team);
        t.putBoolean("muelle",true);t.putBoolean("dockBuilt",true);t.putInt("issFE",2*CargoDockSupply.PRICE);
        station.store.inventory.setStackInSlot(0,new ItemStack(Items.BLUE_SHULKER_BOX));
        h.assertTrue(!CargoDockSupply.dispatch(station,t,200,800),"empty box accepted");
        var sample=box();
        station.store.inventory.setStackInSlot(0,sample.copy());
        h.assertTrue(CargoDockSupply.dispatch(station,t,200,800)&&station.store.inventory.getStackInSlot(0).isEmpty(),"actual crate not reserved");
        h.assertTrue(!CargoDockSupply.dispatch(station,t,200,800)&&t.getInt("issFE")==CargoDockSupply.PRICE,"double dispatch");
        long eta=800+CargoDockSupply.FLIGHT;
        var id=t.getCompound("dockShipment").getUUID("id");
        var restored=Book.load(book.save(new CompoundTag()).copy()).read(team);
        h.assertTrue(!CargoDockSupply.due(restored,eta-1)&&CargoDockSupply.due(restored,eta),"ETA changed on reload");
        for(int i=27;i<36;i++)colony.store.inventory.setStackInSlot(i,new ItemStack(Items.IRON_INGOT,64));
        CargoDock.advance(h.getLevel(),restored,team,colony,eta,true,false,"");
        h.assertTrue(id.equals(restored.getUUID("dockMoving")),"cargo ID changed during transfer");
        restored=restored.copy();
        CargoDock.advance(h.getLevel(),restored,team,colony,eta+CargoDockHoist.CYCLE,true,false,"");
        h.assertTrue(CargoDockSupply.pending(restored)&&restored.getCompound("dockShipment").getBoolean("landed"),"full storage lost cargo");
        colony.store.inventory.setStackInSlot(27,ItemStack.EMPTY);
        CargoDockSupply.unload(colony,restored);
        CargoDockSupply.unload(colony,restored);
        h.assertTrue(id.equals(restored.getUUID("dockReceived"))&&!CargoDockSupply.pending(restored)&&
            ItemStack.matches(sample,colony.store.inventory.getStackInSlot(27)),"box contents or serial changed");
        h.assertTrue(!CargoDockSupply.receipt(colony,restored),"twice delivered");

        // Real Mekanism battery, including the NBT round trip from a scheduled job.
        var battery=new ItemStack(MekanismBlocks.BASIC_ENERGY_CUBE.getBlock());
        var energy=battery.getCapability(Capabilities.STRICT_ENERGY).resolve().orElseThrow();
        energy.setEnergy(0,EnergyUnit.FORGE_ENERGY.convertFrom(10_000));
        station.store.inventory.setStackInSlot(0,battery);
        h.assertTrue(CargoDockSupply.dispatch(station,restored,eta,eta),"charged Mekanism cube refused");
        restored=restored.copy();
        for(int i=0;i<20;i++)CargoDockSupply.unload(colony,restored);
        h.assertTrue(restored.getInt("baseFE")==10_000,"battery lost or produced energy");
        colony.store.inventory.setStackInSlot(28,ItemStack.EMPTY);
        CargoDockSupply.unload(colony,restored);
        var returned=colony.store.inventory.getStackInSlot(28);
        h.assertTrue(!CargoDockSupply.pending(restored)&&returned.is(battery.getItem())&&!CargoDockSupply.packed(returned),"drained battery must be returned");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void cargoHoist(GameTestHelper h){
        var pos=new BlockPos(2,1,2);
        for(int x:new int[]{-2,0,2})h.setBlock(pos.east(x).below(),Blocks.STONE);
        var moon=h.getLevel();var o=h.absolutePos(pos);
        var first=CargoDockHoist.plan(moon,o);
        h.assertTrue(first.blocked()==null&&first.bill().get("estructura")==10&&first.bill().get("cuna")==2
            &&first.bill().get("grua")==1&&first.bill().get("estante")==1,"incorrect crane bill");
        h.setBlock(pos.above(2),Blocks.GLASS);
        h.assertTrue(CargoDockHoist.plan(moon,o).blocked()!=null,"obstruction not detected");
        h.setBlock(pos.above(2),Blocks.AIR);
        String team="gantry-"+UUID.randomUUID();
        first.missing().forEach((p,k)->Habitat.place(moon,p,k,team));
        h.assertTrue(CargoDockHoist.plan(moon,o).complete(),"built crane invalid");
        h.setBlock(pos.above(4),Blocks.AIR);
        h.assertTrue(CargoDockHoist.plan(moon,o).bill().equals(java.util.Map.of("grua",1)),"repair must pay for missing parts only");

        var padPos=new BlockPos(2,1,4);
        h.setBlock(padPos,Orbital.block("controlador"));
        var pad=(Machine)h.getBlockEntity(padPos);pad.team=team;pad.mission="red_lunar";
        var t=Book.data(pad);
        t.putBoolean("camp",true);t.putInt("modules",1);
        var launch=UUID.randomUUID();pad.state.putUUID("launch",launch);
        h.assertTrue(Worlds.deliver(pad)&&Worlds.deliver(pad)&&launch.equals(t.getUUID("cargoId")),"lost pallet identity");
        h.assertTrue(!CargoDock.unlocked(t),"crane unlocked before manual receipt");
        CargoDock.complete(t);
        h.assertTrue(CargoDock.unlocked(t)&&Worlds.deliver(pad)&&t.getString("cargo").isBlank()&&
            launch.equals(t.getUUID("dockLastId"))&&t.getInt("dockCount")==1,"replayed first delivery");
        h.succeed();
    }
}
