package ar.orbital;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Recupera las cuatro piezas de un inventario o lote pagado anterior a la separación de las recetas. */
final class EvaMigration extends Item {
    EvaMigration(){super(new Item.Properties().stacksTo(1));}

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> tip,TooltipFlag flag){
        tip.add(Component.translatable("mekorbital.eva.migration"));
    }

    @Override public void inventoryTick(ItemStack stack,Level level,Entity owner,int slot,boolean selected){
        if(!(owner instanceof ServerPlayer player)||stack.isEmpty())return;
        var inv=player.getInventory();
        boolean offhand=player.getOffhandItem()==stack;
        if(!offhand&&!inv.items.contains(stack))return;
        // Reservar primero todos los destinos. No soltar piezas ni quitar otros objetos si está lleno.
        int[] target=new int[Plans.suits.size()];
        int found=0;
        if(offhand&&stack.getCount()==1)target[found++]=-1;
        for(int i=0;i<inv.items.size()&&found<target.length;i++){
            var current=inv.items.get(i);
            if(current.isEmpty()||current==stack&&stack.getCount()==1)target[found++]=i;
        }
        if(found<target.length)return;
        stack.shrink(1);
        for(int i=0;i<target.length;i++){
            var piece=new ItemStack(Orbital.item(Plans.suits.get(i)));
            if(target[i]<0)player.setItemInHand(InteractionHand.OFF_HAND,piece);
            else inv.setItem(target[i],piece);
        }
        inv.setChanged();
    }
}
