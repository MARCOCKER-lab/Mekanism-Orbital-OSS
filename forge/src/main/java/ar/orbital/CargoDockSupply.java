package ar.orbital;

import java.util.UUID;
import mekanism.api.Action;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.util.UnitDisplayUtils.EnergyUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/** Transfiere el objeto real. Nunca reconstruye el envío desde una receta o un contador. */
final class CargoDockSupply {
    static final int PRICE=96_000, FLIGHT=3_600;
    private CargoDockSupply(){}

    private static int transfer(ItemStack cube,int requested,boolean simulate){
        if(requested<=0||cube.isEmpty()||cube.getCount()!=1)return 0;
        var strict=cube.getCapability(Capabilities.STRICT_ENERGY).resolve().orElse(null);
        if(strict!=null){
            var unit=EnergyUnit.FORGE_ENERGY;
            var energy=strict.extractEnergy(unit.convertFrom(requested),simulate?Action.SIMULATE:Action.EXECUTE);
            return Math.min(requested,Math.max(0,unit.convertToAsInt(energy)));
        }
        var fe=cube.getCapability(ForgeCapabilities.ENERGY).resolve().orElse(null);
        return fe!=null&&fe.canExtract()?Math.max(0,Math.min(requested,fe.extractEnergy(requested,simulate))):0;
    }
    private static boolean shulker(ItemStack item){
        return item.getItem() instanceof BlockItem bi&&bi.getBlock() instanceof ShulkerBoxBlock;
    }
    static boolean packed(ItemStack item){
        if(item.getCount()!=1)return false;
        if(shulker(item)){
            var data=BlockItem.getBlockEntityData(item);
            return data!=null&&!data.getList("Items",Tag.TAG_COMPOUND).isEmpty();
        }
        return transfer(item,50_000,true)>0;
    }
    static boolean pending(CompoundTag t){return t.contains("dockShipment",Tag.TAG_COMPOUND);}
    static boolean dispatch(Machine m,CompoundTag t,long now,long depart){
        if(pending(t)||!t.getBoolean("muelle")||!t.getBoolean("dockBuilt")||
            t.getInt("issFE")<PRICE||!packed(m.store.inventory.getStackInSlot(0)))return false;
        var item=m.store.inventory.extractItem(0,1,false);
        if(item.isEmpty())return false;
        var order=new CompoundTag();
        order.putUUID("id",UUID.randomUUID());
        order.put("box",item.save(new CompoundTag()));
        order.putLong("depart",Math.max(now,depart));
        t.put("dockShipment",order);
        Book.inc(t,"issFE",-PRICE);
        m.sound("lock",.55f,1.15f);
        return true;
    }
    static boolean due(CompoundTag t,long time){
        return pending(t)&&time>=t.getCompound("dockShipment").getLong("depart")+FLIGHT;
    }
    static boolean receipt(Machine core,CompoundTag t){
        if(!pending(t))return false;
        var order=t.getCompound("dockShipment");
        var item=ItemStack.of(order.getCompound("box"));
        if(item.isEmpty()||!core.store.insert(item,true)||!core.store.insert(item,false))return false;
        t.putUUID("dockReceived",order.getUUID("id"));
        t.putInt("dockReceivedFE",order.getInt("sentFE"));
        t.remove("dockShipment");
        core.sound("lock",.65f,1.1f);
        return true;
    }

    // Un acumulador permanece en la cuna hasta agotarse o hasta que el jugador
    // lo retire. Cada tick contabilizado respeta el caudal y el tope de la base.
    static void unload(Machine core,CompoundTag t){
        if(!pending(t))return;
        var order=t.getCompound("dockShipment");
        order.putBoolean("landed",true);
        var item=ItemStack.of(order.getCompound("box"));
        int room=Math.max(0,LunarNight.capacity(t)-t.getInt("baseFE")),moved=0;
        if(!shulker(item)){
            for(int tick=0;tick<20&&room>0;tick++){
                int n=transfer(item,Math.min(room,8_000),false);
                if(n<=0)break;
                moved+=n;room-=n;
            }
            if(moved>0){
                Book.inc(t,"baseFE",moved);Book.inc(order,"sentFE",moved);
                order.put("box",item.save(new CompoundTag()));
            }
            if(transfer(item,8_000,true)>0){
                order.putBoolean("charging",true);
                return;
            }
        }
        order.remove("charging");
        receipt(core,t);
    }
}
