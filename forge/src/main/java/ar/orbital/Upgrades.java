package ar.orbital;

import java.util.*;
import mekanism.api.*;
import mekanism.api.math.FloatingLong;
import mekanism.common.config.MekanismConfig;
import mekanism.common.item.interfaces.IUpgradeItem;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.tile.TileEntityBoundingBlock;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.*;

import static mekanism.api.Upgrade.*;

/** Mejoras de los equipos de producción. La plataforma funciona con los tiempos de Launch. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class Upgrades {
    private static final String TAG="componentUpgrade";
    private static final Set<Upgrade> TYPES=EnumSet.of(SPEED,ENERGY,MUFFLING);
    private final Machine machine;
    private final boolean enabled;
    private Component component;
    private boolean loading;

    Upgrades(Machine machine){
        this.machine=machine;
        enabled=switch(machine.kind()){
            case "banco","laminador","nucleo","compactador","fundidor_hielo"->true;
            default->false;
        };
    }
    boolean enabled(){return enabled;}
    TileComponentUpgrade component(){
        if(enabled&&component==null)component=new Component();
        return component;
    }
    int count(Upgrade type){return component==null?0:component.getUpgrades(type);}

    // En 10.4.16 el constructor de TileComponentUpgrade exige un TileEntityMekanism.
    // Este soporte sin nivel usa un tipo de Mekanism sin mejoras propias. Nunca se
    // inserta en el mundo ni publica capacidades. El dueño del inventario sigue siendo Machine.
    private final class Host extends TileEntityMekanism {
        Host(){
            super(MekanismBlocks.SUPERHEATING_ELEMENT,machine.getBlockPos(),
                MekanismBlocks.SUPERHEATING_ELEMENT.getBlock().defaultBlockState());
        }
        @Override public Set<Upgrade> getSupportedUpgrade(){return TYPES;}
        @Override public void recalculateUpgrades(Upgrade type){
            if(component!=null)component.invalidateRates();
            if(!loading)machine.recalculateUpgrades(type);
        }
        @Override public void sendUpdatePacket(){/* recalculateUpgrades ya sincroniza todas las mejoras */}
        @Override protected void setChanged(boolean updateComparator){
            if(!loading)machine.setChanged();
        }
    }

    private boolean editable(){
        return enabled&&!machine.isRemoved()&&machine.work==0&&machine.getLevel()!=null&&!machine.getLevel().isClientSide;
    }
    private boolean canRemove(Upgrade type,boolean all){
        int installed=count(type);
        return editable()&&installed>0&&(type!=ENERGY||machine.store.fe<=capacity(all?0:installed-1));
    }
    private final class Component extends TileComponentUpgrade {
        private int multiplier,baseCost,cost,capacity;
        Component(){super(new Host());}
        @Override public int addUpgrades(Upgrade type,int n){
            if(!editable()||!TYPES.contains(type)||!supports(type)||n<=0)return 0;
            return super.addUpgrades(type,n);
        }
        @Override public void removeUpgrade(Upgrade type,boolean all){
            if(canRemove(type,all))super.removeUpgrade(type,all);
        }
        @Override public void tickServer(){
            if(editable()&&(getUpgradeSlot().isEmpty()||typeOf(getUpgradeSlot().getStack())!=null))super.tickServer();
        }
        // Las consultas de los cables se repiten varias veces por tick. Evitar el
        // cálculo con FloatingLong mientras no cambien las mejoras ni la configuración.
        private void invalidateRates(){
            baseCost=capacity=0;
        }
        private void checkConfig(){
            int current=MekanismConfig.general.maxUpgradeMultiplier.get();
            if(multiplier!=current){invalidateRates();multiplier=current;}
        }
        int energyPerTick(int base){
            checkConfig();
            if(baseCost!=base){
                cost=wholeFE(MekanismUtils.getEnergyPerTick(machine,FloatingLong.create(base)));
                baseCost=base;
            }
            return cost;
        }
        int maxEnergy(){
            checkConfig();
            if(capacity==0)capacity=MekanismUtils.getMaxEnergy(machine,FloatingLong.create(Stores.ENERGY)).intValue();
            return capacity;
        }
    }
    void tick(){
        if(component!=null&&(!component.getUpgradeSlot().isEmpty()||component.getScaledUpgradeProgress()>0))
            component.tickServer();
    }

    // Para el trabajo real se usa la configuración y el cálculo de Mekanism.
    // Las sobrecargas de vista previa evalúan un nivel hipotético sin mutar la máquina.
    private static double multiplier(double exponent){
        return Math.pow(MekanismConfig.general.maxUpgradeMultiplier.get(),exponent);
    }
    private static double fraction(int level,Upgrade type){
        return Math.min(type.getMax(),Math.max(0,level))/(double)type.getMax();
    }
    int ticks(Plans.Job j){
        if(!enabled||j.vehicle()||j.ticks()==0||count(SPEED)==0)return j.ticks();
        return Math.max(1,MekanismUtils.getTicks(machine,j.ticks()));
    }
    int ticks(Plans.Job j,int speed){
        if(!enabled||j.vehicle()||j.ticks()==0)return j.ticks();
        return Math.max(1,(int)(j.ticks()*multiplier(-fraction(speed,SPEED))));
    }
    private static int wholeFE(FloatingLong value){
        return Math.max(1,(int)Math.ceil(value.doubleValue()));
    }
    int cost(Plans.Job j){
        if(!enabled||j.vehicle()||j.cost()==0||count(SPEED)==0&&count(ENERGY)==0)return j.cost();
        return component.energyPerTick(j.cost());
    }
    int cost(Plans.Job j,int speed,int energy){
        if(!enabled||j.vehicle()||j.cost()==0)return j.cost();
        return wholeFE(FloatingLong.create(j.cost()).multiply(multiplier(2*fraction(speed,SPEED)-fraction(energy,ENERGY))));
    }
    int capacity(){
        if(count(ENERGY)==0)return Stores.ENERGY;
        return component.maxEnergy();
    }
    int capacity(int energy){
        if(!enabled||energy<=0)return Stores.ENERGY;
        return FloatingLong.create(Stores.ENERGY).multiply(multiplier(fraction(energy,ENERGY))).intValue();
    }
    float volume(float v){return volume(v,count(MUFFLING));}
    float volume(float v,int muffling){return enabled?v*(float)(1-fraction(muffling,MUFFLING)):v;}

    // Solo se convierten a contador los objetos que se pueden devolver idénticos.
    private static Upgrade typeOf(ItemStack stack){
        if(stack.isEmpty()||!(stack.getItem() instanceof IUpgradeItem item))return null;
        Upgrade type=item.getUpgradeType(stack);
        return TYPES.contains(type)&&ItemStack.isSameItemSameTags(stack,UpgradeUtils.getStack(type))?type:null;
    }
    int install(ItemStack stack,boolean all){
        if(!editable())return 0;
        Upgrade type=typeOf(stack);
        if(type==null)return 0;
        int n=component().addUpgrades(type,all?stack.getCount():1);
        if(n>0)stack.shrink(n);
        return n;
    }
    int remove(Upgrade type,boolean all,Inventory inventory){
        if(!canRemove(type,all))return 0;
        int n=all?count(type):1;
        var output=component.getUpgradeOutputSlot();
        var dest=new RangedWrapper(new InvWrapper(inventory),0,inventory.items.size());
        var stack=UpgradeUtils.getStack(type,n);
        if(!output.insertItem(stack,Action.SIMULATE,AutomationType.INTERNAL).isEmpty()
                ||!ItemHandlerHelper.insertItemStacked(dest,stack,true).isEmpty())return 0;
        int before=count(type);
        component.removeUpgrade(type,all);
        int moved=before-count(type);
        if(moved<=0)return 0;
        var returned=output.extractItem(moved,Action.EXECUTE,AutomationType.MANUAL);
        var rest=ItemHandlerHelper.insertItemStacked(dest,returned,false);
        // Dejar en la salida nativa cualquier resto si cambió el destino durante la entrega.
        if(!rest.isEmpty())output.insertItem(rest,Action.EXECUTE,AutomationType.INTERNAL);
        inventory.setChanged();
        return moved-rest.getCount();
    }
    void press(ServerPlayer player,String key){
        if(!enabled||!machine.allowed(player)||player.isSpectator())return;
        String[] parts=key.split("/",-1);
        if(parts.length!=3||!parts[0].equals("upgrade"))return;
        Upgrade type=TYPES.stream().filter(u->u.getRawName().equals(parts[2])).findFirst().orElse(null);
        if(type==null)return;
        if(!editable()){machine.warn(player,"Esperá a que termine el lote");return;}
        var inventory=player.getInventory();
        int moved=0;
        switch(parts[1]){
            case "add","max"->{
                if(count(type)>=type.getMax()){machine.warn(player,"Máximo de mejoras alcanzado");return;}
                boolean all=parts[1].equals("max");
                for(var stack:inventory.items)if(typeOf(stack)==type){
                    moved+=install(stack,all);
                    if(!all||count(type)>=type.getMax())break;
                }
                if(moved==0){machine.warn(player,"Necesitás la mejora sin personalizar en tu inventario");return;}
            }
            case "uninstall","uninstallAll"->{
                if(!(player.containerMenu instanceof Panel menu)||menu.machine!=machine||!menu.upgrading)return;
                boolean all=parts[1].equals("uninstallAll");
                if(!canRemove(type,all)){machine.warn(player,"Revisá la capacidad de energía antes de retirar la mejora");return;}
                int before=count(type);
                component.removeUpgrade(type,all);
                if(before==count(type))machine.warn(player,"Vaciá la salida de mejoras");
            }
            case "remove","all"->{
                boolean all=parts[1].equals("all");
                if(count(type)==0)return;
                if(!canRemove(type,all)){machine.warn(player,"Consumí energía antes de reducir la capacidad");return;}
                moved=remove(type,all,inventory);
                if(moved==0){machine.warn(player,"Hacé espacio en el inventario");return;}
            }
            default->{return;}
        }
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
    }

    // ItemUpgrade.useOn instala directamente sobre cualquier IUpgradeTile. Interceptar el
    // mismo atajo en el núcleo y sus bloques auxiliares para aplicar permisos antes de tocarlo.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(!event.getEntity().isShiftKeyDown()||!(event.getItemStack().getItem() instanceof IUpgradeItem))return;
        var tile=event.getLevel().getBlockEntity(event.getPos());
        if(tile instanceof TileEntityBoundingBlock proxy)tile=proxy.getMainTile();
        if(!(tile instanceof Machine machine)||!machine.supportsUpgrades())return;
        boolean denied=event.getUseItem()==Event.Result.DENY||event.getUseBlock()==Event.Result.DENY;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if(denied||!(event.getEntity() instanceof ServerPlayer player)||player.isSpectator())return;
        if(!machine.allowed(player)||!player.mayBuild()||!event.getLevel().mayInteract(player,machine.getBlockPos())){
            machine.warn(player,"Acceso reservado al equipo");return;
        }
        var upgrades=machine.upgrades;
        if(!upgrades.editable()){machine.warn(player,"Esperá a que termine el lote");return;}
        var stack=event.getItemStack();
        var type=typeOf(stack);
        if(type==null){machine.warn(player,"Usá una mejora compatible sin personalizar");return;}
        if(upgrades.install(stack,true)==0){machine.warn(player,"Máximo de mejoras alcanzado");return;}
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        machine.warn(player,UpgradeUtils.getStack(type).getHoverName().getString()+" · "+upgrades.count(type)+"/"+type.getMax());
    }

    void save(CompoundTag tag){
        if(component!=null&&(!component.getInstalledTypes().isEmpty()||!component.getUpgradeSlot().isEmpty()
                ||!component.getUpgradeOutputSlot().isEmpty()))component.write(tag);
    }
    void syncTag(CompoundTag tag){
        if(component==null||component.getInstalledTypes().isEmpty())return;
        var levels=new EnumMap<Upgrade,Integer>(Upgrade.class);
        for(var u:component.getInstalledTypes())levels.put(u,count(u));
        var data=new CompoundTag();
        Upgrade.saveMap(levels,data);
        tag.put(TAG,data);
    }
    void load(CompoundTag tag){
        if(!enabled||component==null&&!tag.contains(TAG,Tag.TAG_COMPOUND))return;
        var data=tag.getCompound(TAG).copy();
        var levels=data.getList("upgrades",Tag.TAG_COMPOUND);
        levels.removeIf(entry->{
            var upgrade=(CompoundTag)entry;
            if(!upgrade.contains("type",Tag.TAG_INT)||!upgrade.contains("amount",Tag.TAG_INT))return true;
            int index=upgrade.getInt("type");
            return index<0||index>=Upgrade.values().length||!TYPES.contains(Upgrade.byIndexStatic(index));
        });
        var sanitized=new CompoundTag();
        sanitized.put(TAG,data);
        loading=true;
        try{
            var nativeComponent=component();
            // El paquete del bloque sincroniza niveles. Las ranuras viajan con el menú,
            // incluso si otro jugador cambia un ajuste mientras se instala una mejora.
            boolean client=machine.getLevel()!=null&&machine.getLevel().isClientSide;
            var input=client?nativeComponent.getUpgradeSlot().getStack().copy():ItemStack.EMPTY;
            var output=client?nativeComponent.getUpgradeOutputSlot().getStack().copy():ItemStack.EMPTY;
            nativeComponent.getUpgradeSlot().setStack(ItemStack.EMPTY);
            nativeComponent.getUpgradeOutputSlot().setStack(ItemStack.EMPTY);
            nativeComponent.read(sanitized);
            if(client){
                nativeComponent.getUpgradeSlot().setStack(input);
                nativeComponent.getUpgradeOutputSlot().setStack(output);
            }
            for(var slot:List.of(nativeComponent.getUpgradeSlot(),nativeComponent.getUpgradeOutputSlot())){
                var stack=slot.getStack();
                if(!stack.isEmpty()&&(!slot.isItemValid(stack)||stack.getCount()>slot.getLimit(stack)))slot.setStack(ItemStack.EMPTY);
            }
        }finally{loading=false;}
    }
    void drop(){
        if(component==null||machine.getLevel()==null||machine.getLevel().isClientSide)return;
        List<ItemStack> drops=new ArrayList<>();
        for(var u:component.getInstalledTypes())drops.add(UpgradeUtils.getStack(u,count(u)));
        drops.add(component.getUpgradeSlot().getStack().copy());
        drops.add(component.getUpgradeOutputSlot().getStack().copy());
        load(new CompoundTag());
        var p=machine.getBlockPos();
        for(var stack:drops)if(!stack.isEmpty())Containers.dropItemStack(machine.getLevel(),p.getX(),p.getY(),p.getZ(),stack);
    }
}
