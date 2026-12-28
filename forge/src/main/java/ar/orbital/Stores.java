package ar.orbital;

import java.util.*;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.gas.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.*;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.RangedWrapper;
import net.minecraftforge.registries.ForgeRegistries;

final class Stores {
    static final int ENERGY=30000000,GAS=128000,LIQUID=128000;
    static final String[] G={"mekanism:oxygen","mekanism:hydrogen","mekorbital:carbon_dioxide","mekorbital:methane"};
    static final String[] F={"minecraft:water","mekanism:oxygen","mekorbital:methane","mekorbital:aviation_fuel"};
    final Machine be;
    final SideConfig sides;
    final int[] gas=new int[4], fluid=new int[4];
    int fe;
    boolean eject;
    private boolean transfer(int slot,IItemHandler target){
        var product=inventory.getStackInSlot(slot);
        if(product.isEmpty())return false;
        var rest=ItemHandlerHelper.insertItemStacked(target,product.copy(),false);
        if(rest.getCount()>=product.getCount())return false;
        inventory.setStackInSlot(slot,rest);
        return true;
    }
    boolean collect(Inventory player){
        // Incluye la barra rápida. El sobrante se queda en la salida, sin ocupar equipo ni caer al suelo.
        var target=new RangedWrapper(new InvWrapper(player),0,player.items.size());
        boolean empty=true;
        for(int i=27;i<36;i++){
            transfer(i,target);
            if(!inventory.getStackInSlot(i).isEmpty())empty=false;
        }
        return empty;
    }
    boolean canEject(){return be.former()||be.kind().equals("compactador")||be.kind().equals("banco");}
    void ejectOutput(){
        if(!eject||!canEject())return;
        var level=be.getLevel();
        List<Volumes.Contact> contacts=null;
        for(int i=27;i<(singleOutput()?28:36);i++){
            var product=inventory.getStackInSlot(i);
            if(product.isEmpty())continue;
            if(contacts==null){
                if(be.blocked())return;
                contacts=Volumes.contacts(be);
            }
            for(var contact:contacts){
                Direction face=contact.face();
                if(!permits(face,SideConfig.ITEM,SideConfig.OUT))continue;
                var pos=be.getBlockPos().offset(contact.offset());
                if(!level.hasChunkAt(pos))continue;
                var next=level.getBlockEntity(pos);
                if(next==null||next==be)continue;
                if(next instanceof mekanism.common.tile.TileEntityBoundingBlock proxy&&be.getBlockPos().equals(proxy.getMainPos()))continue;
                var target=next.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,face.getOpposite()).orElse(null);
                if(target!=null&&transfer(i,target))return;
            }
        }
    }
    int redstone; // 0 ignorar, 1 señal alta, 2 señal baja
    final ItemStackHandler battery=new ItemStackHandler(1){
        @Override public int getSlotLimit(int i){return 1;}
        @Override public boolean isItemValid(int i,ItemStack s){
            return s.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY)
                .map(IEnergyStorage::canExtract).orElse(false);
        }
        @Override protected void onContentsChanged(int i){mark();}
    };
    void charge(){
        var cell=battery.getStackInSlot(0);
        int room=be.upgrades.capacity()-fe;
        if(room<=0||cell.isEmpty())return;
        cell.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).ifPresent(source->{
            int n=source.extractEnergy(Math.min(256_000,room),false);
            if(n>0){fe+=Math.min(room,n);mark();}
        });
    }
    // Las dos filas de la receta son las dos entradas físicas, incluso al automatizar.
    int inputLimit(){
        return switch(be.kind()){
            case "laminador","compactador"->2;
            case "fundidor_hielo"->1;
            case "nucleo"->0;
            default->27;
        };
    }
    boolean compact(){return inputLimit()<27;}
    private boolean singleOutput(){return be.former()||be.kind().equals("banco")||be.kind().equals("compactador");}
    boolean accepts(int slot,ItemStack s){
        if(slot<0||slot>=inputLimit())return false;
        if(!be.former())return true;
        if(slot<0||slot>1||s.isEmpty()||!material(s))return false;
        for(var job:Plans.jobs("laminador")){
            int i=0;
            for(String k:job.needs().keySet())if(i++==slot&&s.is(Orbital.item(k)))return true;
        }
        return false;
    }
    Plans.Job forming(){
        var top=inventory.getStackInSlot(0);
        var bottom=inventory.getStackInSlot(1);
        if(top.isEmpty()||bottom.isEmpty()||!material(top)||!material(bottom))return null;
        for(var job:Plans.jobs("laminador")){
            int i=0;
            for(String k:job.needs().keySet()){
                if(!(i==0?top:bottom).is(Orbital.item(k)))break;
                i++;
            }
            if(i==2)return job;
        }
        return null;
    }
    void refillLegacy(){
        // Los mundos anteriores tenían 27 entradas y nueve salidas. Se recuperan sin duplicar pilas.
        int inputs=inputLimit();
        for(int i=inputs;i<36;i++){
            if(i==27)continue;
            var s=inventory.getStackInSlot(i);
            if(s.isEmpty())continue;
            int dest=i>=28||inputs==0?27:inputs==2&&accepts(1,s)&&(!accepts(0,s)||!inventory.getStackInSlot(0).isEmpty())?1:0;
            if(inventory.getStackInSlot(dest).isEmpty()){
                inventory.setStackInSlot(dest,s);
                inventory.setStackInSlot(i,ItemStack.EMPTY);
            }
        }
    }
    Stores(Machine be){this.be=be;sides=new SideConfig(be);}
    boolean dirty;
    void mark(){dirty=true;be.setChanged();}
    final ItemStackHandler inventory=new ItemStackHandler(36){
        protected void onContentsChanged(int i){mark();}
    };
    // La vista sin dirección sirve al panel y a las recetas. Las vistas de red vuelven
    // a comprobar la cara incluso si un tubo conservó el handler tras su invalidación.
    private boolean permits(Direction face,int channel,int transfer){
        return face==null||!be.isRemoved()&&(SideConfig.mode(be,channel,face)&transfer)!=0;
    }
    final IItemHandler io=items(null);
    IItemHandler items(Direction face){return new IItemHandler(){
        private boolean visible(int slot){
            return slot>=0&&slot<36&&(slot<27?slot<inputLimit():!singleOutput()||slot==27)&&permits(face,SideConfig.ITEM,slot<27?SideConfig.IN:SideConfig.OUT);
        }
        public int getSlots(){return 36;}
        public ItemStack getStackInSlot(int slot){return visible(slot)?inventory.getStackInSlot(slot):ItemStack.EMPTY;}
        public int getSlotLimit(int slot){return visible(slot)?64:0;}
        public boolean isItemValid(int slot,ItemStack s){return visible(slot)&&accepts(slot,s);}
        public ItemStack insertItem(int slot,ItemStack s,boolean sim){return isItemValid(slot,s)?inventory.insertItem(slot,s,sim):s;}
        public ItemStack extractItem(int slot,int n,boolean sim){return slot>=27&&n>0&&visible(slot)?inventory.extractItem(slot,n,sim):ItemStack.EMPTY;}
    };}
    final IEnergyStorage power=energy(null);
    IEnergyStorage energy(Direction face){return new IEnergyStorage(){
        public int receiveEnergy(int n,boolean sim){
            if(!canReceive())return 0;
            int accepted=Math.min(Math.max(n,0),Math.max(0,getMaxEnergyStored()-fe));
            if(!sim&&accepted>0){fe+=accepted;mark();}
            return accepted;
        }
        public int extractEnergy(int n,boolean sim){return 0;}
        public int getEnergyStored(){return fe;}
        public int getMaxEnergyStored(){return be.upgrades.capacity();}
        public boolean canReceive(){return permits(face,SideConfig.ENERGY,SideConfig.IN);}
        public boolean canExtract(){return false;}
    };}
    static Fluid liquid(int i){return ForgeRegistries.FLUIDS.getValue(new ResourceLocation(F[i]));}
    static Gas chemical(int i){return MekanismAPI.gasRegistry().getValue(new ResourceLocation(G[i]));}
    final IFluidHandler liquids=fluids(null);
    IFluidHandler fluids(Direction face){return new IFluidHandler(){
        public int getTanks(){
            return switch(be.kind()){
                case "controlador"->4;
                case "nucleo","fundidor_hielo"->1;
                default->0;
            };
        }
        public FluidStack getFluidInTank(int i){return i<0||i>=getTanks()||fluid[i]==0?FluidStack.EMPTY:new FluidStack(liquid(i),fluid[i]);}
        public int getTankCapacity(int i){return i>=0&&i<getTanks()?LIQUID:0;}
        public boolean isFluidValid(int i,FluidStack s){
            return i>=0&&i<fluid.length&&be.kind().equals("controlador")&&permits(face,SideConfig.FLUID,SideConfig.IN)
                &&!s.isEmpty()&&!s.hasTag()&&s.getFluid()==liquid(i);
        }
        public int fill(FluidStack s,FluidAction action){
            for(int i=0;i<4;i++)if(isFluidValid(i,s)){
                int n=Math.min(LIQUID-fluid[i],s.getAmount());
                if(n>0&&action.execute()){fluid[i]+=n;mark();}
                return n;
            }
            return 0;
        }
        public FluidStack drain(FluidStack s,FluidAction a){
            if(s.isEmpty()||s.hasTag()||s.getFluid()!=liquid(0))return FluidStack.EMPTY;
            return drain(s.getAmount(),a);
        }
        public FluidStack drain(int amount,FluidAction a){
            if(getTanks()!=1||!permits(face,SideConfig.FLUID,SideConfig.OUT))return FluidStack.EMPTY;
            int n=Math.min(fluid[0],amount);
            if(n<=0)return FluidStack.EMPTY;
            if(a.execute()){fluid[0]-=n;mark();}
            return new FluidStack(liquid(0),n);
        }
    };}
    final IGasHandler gases=gases(null);
    IGasHandler gases(Direction face){return new IGasHandler(){
        // El reactor conserva los índices de H₂, CO₂ y CH₄ de las partidas existentes.
        public int getTanks(){return be.kind().equals("nucleo")?4:1;}
        public long getTankCapacity(int i){
            if(!(be.kind().equals("nucleo")?i>=1&&i<=3:i==0))return 0;
            return permits(face,SideConfig.GAS,i==3?SideConfig.OUT:SideConfig.IN)?GAS:0;
        }
        public GasStack getChemicalInTank(int i){return getTankCapacity(i)==0||gas[i]==0?GasStack.EMPTY:new GasStack(chemical(i),gas[i]);}
        public void setChemicalInTank(int i,GasStack s){
            // La automatización solo puede insertar y extraer, nunca sobrescribir el depósito.
            if(face!=null||getTankCapacity(i)==0||!s.isEmpty()&&s.getType()!=chemical(i))return;
            int n=s.isEmpty()?0:(int)Math.min(GAS,s.getAmount());
            if(n!=gas[i]){gas[i]=n;mark();}
        }
        public boolean isValid(int i,GasStack s){
            return i!=3&&getTankCapacity(i)>0&&!s.isEmpty()&&s.getType()==chemical(i);
        }
        public GasStack insertChemical(int i,GasStack s,Action a){
            if(!isValid(i,s))return s;
            int n=(int)Math.min(GAS-gas[i],s.getAmount());
            if(n>0&&a.execute()){gas[i]+=n;mark();}
            return n==s.getAmount()?GasStack.EMPTY:new GasStack(s,s.getAmount()-n);
        }
        public GasStack extractChemical(int i,long amount,Action a){
            if(i!=3||amount<=0||getTankCapacity(i)==0||gas[i]==0)return GasStack.EMPTY;
            int n=(int)Math.min(gas[i],amount);
            if(a.execute()){gas[i]-=n;mark();}
            return new GasStack(chemical(i),n);
        }
    };}
    // No usar como insumo de un lote una máquina cargada, un contenedor ocupado
    // ni un equipo personal. El NBT por defecto de los artículos nuevos es válido.
    static boolean material(ItemStack stack){
        return !stack.isEmpty()&&(!stack.hasTag()||ItemStack.isSameItemSameTags(stack,new ItemStack(stack.getItem())));
    }
    int count(String key){
        int n=0;
        Item item=Orbital.item(key);
        for(int i=0;i<27;i++){
            ItemStack s=inventory.getStackInSlot(i);
            if(s.is(item)&&material(s))n+=s.getCount();
        }
        return n;
    }
    String missing(Map<String,Integer> bill) {
        for(var entry:bill.entrySet()){
            int n=entry.getValue()-count(entry.getKey());
            if(n>0){
                for(int i=0;i<27;i++){
                    var s=inventory.getStackInSlot(i);
                    if(s.is(Orbital.item(entry.getKey()))&&!material(s))return "Usá "+s.getHoverName().getString()+" sin contenido ni mejoras";
                }
                return "Falta "+n+" × "+entry.getKey();
            }
        }
        return "";
    }
    boolean pay(Map<String,Integer> bill){
        if(!missing(bill).isEmpty())return false;
        for(var e:bill.entrySet()){
            int left=e.getValue();
            Item item=Orbital.item(e.getKey());
            for(int i=0;i<27&&left>0;i++)if(inventory.getStackInSlot(i).is(item)&&material(inventory.getStackInSlot(i)))
                left-=inventory.extractItem(i,left,false).getCount();
        }
        return true;
    }
    boolean insert(ItemStack s,boolean simulate){
        ItemStack rest=s;
        for(int i=27;i<(singleOutput()?28:36)&&!rest.isEmpty();i++)rest=inventory.insertItem(i,rest,simulate);
        return rest.isEmpty();
    }
    void save(CompoundTag n){
        sides.save(n);
        n.putInt("fe",fe);n.putIntArray("fluid",fluid.clone());n.putIntArray("gas",gas.clone());
        n.put("items",inventory.serializeNBT());
        n.put("cell",battery.serializeNBT());
    }
    private static void loadTanks(int[] saved,int[] tanks,int limit){
        for(int i=0;i<tanks.length;i++)tanks[i]=i<saved.length?Math.min(limit,Math.max(0,saved[i])):0;
    }
    void load(CompoundTag n){
        sides.load(n);
        eject=n.getBoolean("ejectItems");
        redstone=n.contains("rsControl")?Math.max(0,Math.min(2,n.getInt("rsControl"))):2;
        if(n.contains("cell",Tag.TAG_COMPOUND)){
            var cell=n.getCompound("cell").copy();cell.putInt("Size",1);battery.deserializeNBT(cell);
        }
        fe=Math.min(be.upgrades.capacity(),Math.max(0,n.getInt("fe")));
        loadTanks(n.getIntArray("gas"),gas,GAS);
        loadTanks(n.getIntArray("fluid"),fluid,LIQUID);
        if(n.contains("items",Tag.TAG_COMPOUND)){
            var items=n.getCompound("items");
            if(items.getInt("Size")!=inventory.getSlots()){
                items=items.copy();
                items.putInt("Size",inventory.getSlots());
            }
            inventory.deserializeNBT(items);
        }
    }
}
