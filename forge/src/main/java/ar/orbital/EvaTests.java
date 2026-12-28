package ar.orbital;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public class EvaTests {
    private static Machine bench(GameTestHelper h){
        var pos=new BlockPos(2,1,3);
        h.setBlock(pos,Orbital.block("banco"));
        var m=(Machine)h.getBlockEntity(pos);
        Frames.shapes.get("banco").forEach((local,part)->
            h.setBlock(pos.offset(Frames.offset(m,"banco",local)),Orbital.block(part)));
        return m;
    }

    private static void supply(GameTestHelper h,Machine m,Plans.Job job){
        var input=new ArrayList<ItemStack>();
        job.needs().forEach((id,count)->{
            for(int i=0;i<count;i++)input.add(new ItemStack(Orbital.item(id)));
        });
        h.assertTrue(Machine.transferInputs(job,input,m.store.inventory)==input.size(),"Entradas de "+job.id());
        h.assertTrue(m.store.missing(job.needs()).isEmpty(),"Carga incompleta de "+job.id());
    }

    @GameTest(template="empty")
    public static void evaPieces(GameTestHelper h){
        var m=bench(h);
        var level=h.getLevel();
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"EvaPieces"));
        var hatch=Plans.get("banco","iss_esclusa");
        for(int i=0;i<Plans.suits.size();i++){
            String key=Plans.suits.get(i);
            String cabin=Plans.cabin.get(i);
            var job=Plans.recipes.get(key);
            h.assertTrue(job!=null&&job.mode().equals("mesa")&&job.needs().getOrDefault(cabin,0)==1,key);
            h.assertTrue(Plans.get("banco",key)==null&&Catalog.featured.contains(key),"Ruta de mesa · "+key);
            h.assertTrue(hatch!=null&&hatch.needs().getOrDefault(key,0)==2,"Esclusa · "+key);
            var recipes=level.getRecipeManager();
            var recipe=(CraftingRecipe)recipes.byKey(Orbital.id(key)).orElseThrow();
            int width=recipe instanceof ShapedRecipe shaped?shaped.getWidth():3;
            var stacks=NonNullList.withSize(9,ItemStack.EMPTY);
            var base=new ItemStack(Orbital.item(cabin));
            var inputs=recipe.getIngredients();
            for(int n=0;n<inputs.size();n++){
                var ingredient=inputs.get(n);
                if(ingredient.isEmpty())continue;
                var item=ingredient.getItems()[0];
                stacks.set(n/width*3+n%width,item.is(base.getItem())?base:item.copy());
            }
            var grid=new TransientCraftingContainer(player.inventoryMenu,3,3,stacks);
            var matches=recipes.getRecipesFor(RecipeType.CRAFTING,grid,level);
            h.assertTrue(matches.size()==1&&matches.get(0)==recipe,"Receta de mesa sin conflictos · "+key);
            var piece=recipe.assemble(grid,level.registryAccess());
            h.assertTrue(piece.is(Orbital.item(key))&&piece.getCount()==1,"Salida de "+key);
            if(cabin.equals("pecho")){
                base.getOrCreateTag().putInt("o2",120);
                h.assertFalse(recipe.matches(grid,level),"Conservar la mochila de cabina cargada");
            }
            player.setItemSlot(((Gear)piece.getItem()).getEquipmentSlot(),piece);
        }
        h.assertTrue(Gear.eva(player),"Las cuatro mejoras de mesa forman un traje EVA");
        var chest=player.getItemBySlot(EquipmentSlot.CHEST);
        player.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND,chest);
        m.store.gas[0]=1200;m.store.fe=30_000;
        h.assertTrue(m.service(player,InteractionHand.MAIN_HAND)&&m.store.gas[0]==0&&m.store.fe==0,"Recarga de mochila");
        h.assertFalse(Stores.material(chest),"No consumir una mochila cargada como material de la esclusa");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST,chest);
        h.assertTrue(Airlock.ready(player),"Preparación para EVA");
        supply(h,m,hatch);
        h.assertTrue(m.begin(hatch,null).isEmpty(),"La esclusa admite dos juegos sin cargar");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void evaLegacy(GameTestHelper h){
        for(String key:List.of("traje_eva","canje_eva")){
            h.assertFalse(Plans.ordered.contains(key)||Catalog.featured.contains(key)||Catalog.searchableParts().contains(key),key);
            h.assertTrue(Plans.current("banco",key,0)==null,"No repetir el lote anterior");
        }
        var m=bench(h);
        var tag=m.saveWithoutMetadata();
        tag.putString("recipe","traje_eva");tag.putInt("work",400);tag.putInt("progress",399);
        tag.putBoolean("live",true);tag.putBoolean("loop",true);tag.putInt("fe",180);
        m.load(tag);
        Machine.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
        var receipt=m.store.io.extractItem(27,64,false);
        h.assertTrue(receipt.is(Orbital.LEGACY_EVA.get())&&receipt.getCount()==1&&m.work==0&&m.store.fe==0,"Lote anterior pagado");
        var player=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"EvaLegacy"));
        var inv=player.getInventory();
        inv.setItem(0,receipt);
        h.assertFalse(m.service(player,InteractionHand.MAIN_HAND),"Se retiró el uso del equipo sobre la máquina");
        for(int i=3;i<inv.items.size();i++)inv.setItem(i,new ItemStack(Items.IRON_INGOT));
        inv.tick();
        h.assertTrue(inv.getItem(0)==receipt&&!receipt.isEmpty(),"No perder piezas si sólo quedan dos huecos");
        inv.setItem(3,ItemStack.EMPTY);
        inv.tick();inv.tick();
        h.assertTrue(receipt.isEmpty()&&inv.countItem(Items.IRON_INGOT)==inv.items.size()-4,"Canje sin pérdidas");
        for(String key:Plans.suits)h.assertTrue(inv.countItem(Orbital.item(key))==1,"Canje único · "+key);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Orbital.LEGACY_EVA.get()));
        for(int i=4;i<7;i++)inv.setItem(i,ItemStack.EMPTY);
        inv.tick();inv.tick();
        h.assertTrue(player.getOffhandItem().is(Orbital.item("eva_casco")),"Canje en mano secundaria con tres huecos");
        for(String key:Plans.suits)h.assertTrue(inv.countItem(Orbital.item(key))==2,"Segundo canje único · "+key);
        h.succeed();
    }
}
