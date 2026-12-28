package ar.orbital;

import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraftforge.items.SlotItemHandler;

final class Panel extends AbstractContainerMenu {
    final Machine machine;
    // Los primeros 72 índices conservan su numeración. La batería se agrega al final.

    boolean full=true,process,upgrading,picking;
    int installProgress;
    mekanism.common.inventory.container.slot.VirtualInventoryContainerSlot upgradeInput,upgradeOutput;
    String checked="",preflight="";
    private long lastCheck=-1;
    long projectAt=-1, projectCommandAt=-1;
    ProjectLink.Snapshot project;
    void preflight(net.minecraft.server.level.ServerPlayer player,String key){
        if(!machine.kind().equals("controlador")||machine.vehicle.isEmpty()||machine.flight>0||machine.service>0)return;
        long now=player.level().getGameTime();
        if(now==lastCheck||key.equals("sin_auto")||!Worlds.actions(machine).contains(key))return;
        lastCheck=now;
        String why=Worlds.flightPermission(machine,player,key);
        if(why.isEmpty()&&!key.equals("abortar"))why=Launch.check(machine,player,key);
        Wire.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->player),new Wire.Check(containerId,key,why));
    }
    // Primero el centro de la fila, luego filas superior e inferior y por último los extremos.
    private static final int[] CELLS={12,13,14,3,4,5,21,22,23,11,15,2,6,20,24,10,16,1,7,19,25,9,17,0,8,18,26};
    int bankInputs;
    private boolean visible(int slot){
        if(machine.kind().equals("banco"))return full&&!picking&&(slot==27||slot<27&&(slot<bankInputs||!machine.store.inventory.getStackInSlot(slot).isEmpty()));
        if(machine.former())return (full||process)&&(slot<2||slot==27);
        if(full)return !picking||slot>=27;
        if(!process)return false;
        return switch(machine.kind()){
            case "laminador","compactador"->slot==0||slot==1||slot==27;
            case "fundidor_hielo"->slot==0;
            default->false;
        };
    }
    Panel(int id, Inventory inv, Machine m) {
        super(Orbital.MENU.get(),id);
        machine=m;
        for(int i=0;i<36;i++){
            int slot=i;
            int x=i<27?28+18*(i%9):224+18*((i-27)%3);
            int y=65+18*(i<27?i/9:(i-27)/3);
            if(m.kind().equals("banco")){
                int cell=i<27?CELLS[i]:0;
                x=i<27?8+cell%9*18:152;
                y=i<27?36+18*(cell/9):101;
            }
            if(m.store.compact()){
                x=slot==27?116:64;
                y=slot==0?17:slot==1?53:35;
                if(m.kind().equals("fundidor_hielo")){x=46;y=35;}
            }
            addSlot(new SlotItemHandler(m.store.inventory,i,x,y){
                @Override public boolean isActive(){return visible(slot);}
                public boolean mayPlace(ItemStack s){return m.store.accepts(slot,s);}
            });
        }
        for(int i=0;i<36;i++){
            int y=i<27?143+(i/9)*18:201;
            if(m.store.compact())y=i<27?84+(i/9)*18:142;
            boolean bank=m.kind().equals("banco");
            if(bank)y=i<27?138+18*(i/9):196;
            addSlot(new Slot(inv,(i+9)%36,(m.store.compact()||bank?8:28)+(i%9)*18,y){
                @Override public boolean isActive(){return full||machine.store.compact()&&process;}
            });
        }
        if(m.former())addSlot(new SlotItemHandler(m.store.battery,0,39,35){
            @Override public boolean isActive(){return full||process;}
        });
        if(m.supportsUpgrades()){
            var component=m.upgrades.component();
            addSlot(upgradeInput=component.getUpgradeSlot().createContainerSlot());
            addSlot(upgradeOutput=component.getUpgradeOutputSlot().createContainerSlot());
            addDataSlot(new DataSlot(){
                public int get(){return (int)(component.getScaledUpgradeProgress()*1000);}
                public void set(int value){installProgress=value;}
            });
        }
    }
    public boolean stillValid(Player p){
        return !machine.isRemoved()&&p.level()==machine.getLevel()&&p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(machine.getBlockPos()))<=64&&machine.allowed(p);
    }
    public ItemStack quickMoveStack(Player p,int i){
        if(i<0||i>=slots.size()||!stillValid(p))return ItemStack.EMPTY;
        var s=getSlot(i);if(!s.hasItem())return ItemStack.EMPTY;
        var value=s.getItem();var old=value.copy();
        if(i<36||i>=72){
            if(!moveItemStackTo(value,36,72,true))return ItemStack.EMPTY;
        }else if(upgrading&&upgradeInput!=null){
            if(!upgradeInput.mayPlace(value)||!moveItemStackTo(value,upgradeInput.index,upgradeInput.index+1,false))return ItemStack.EMPTY;
        }else if(machine.former()){
            if(!moveItemStackTo(value,0,2,false)&&!moveItemStackTo(value,72,73,false))return ItemStack.EMPTY;
        }else if(machine.store.inputLimit()==0||!moveItemStackTo(value,0,machine.store.inputLimit(),false))return ItemStack.EMPTY;
        if(value.isEmpty())s.set(ItemStack.EMPTY);else s.setChanged();
        s.onTake(p,value);return old;
    }
}
