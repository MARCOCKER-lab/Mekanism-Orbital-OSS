package ar.orbital;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class LunarRelayTests {
    @GameTest(template="empty")
    public static void lunarRelay(GameTestHelper h){
        var server=h.getLevel().getServer();
        var moon=server.getLevel(Orbital.MOON);
        var orbit=server.getLevel(Orbital.ORBIT);
        var pos=new BlockPos(5,232,101);
        var survival=h.makeMockSurvivalPlayer();
        var creative=h.makeMockPlayer();
        Worlds.track(moon,pos);
        moon.getChunkAt(pos);
        h.assertTrue(moon.isEmptyBlock(pos),"lunar test site occupied");
        for(var level:new ServerLevel[]{moon,orbit}){
            var panel=Orbital.block(level==moon?"ala_solar":"orb_ala_oro").defaultBlockState();
            survival.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            h.assertTrue(!LunarRelay.restriction(level,pos,panel,survival).isEmpty(),"manual removal");
            h.assertTrue(LunarRelay.restriction(level,pos,panel,creative).isEmpty(),"creative blocked");
            survival.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));
            h.assertTrue(LunarRelay.restriction(level,pos,panel,survival).isEmpty(),"pickaxe blocked");
            survival.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Orbital.item("paxel")));
            h.assertTrue(LunarRelay.restriction(level,pos,panel,survival).isEmpty(),"paxel blocked");
        }
        survival.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        var stone=Orbital.block("lunar_regolith").defaultBlockState();
        h.assertTrue(LunarRelay.restriction(moon,pos,stone,survival).isEmpty(),"regolith protected");
        for(String key:new String[]{"terminal_nave","terminal_lunar","orb_baliza_lunar","orb_cupula_lunar","antena"}){
            var state=Orbital.block(key).defaultBlockState();
            h.assertTrue(!LunarRelay.restriction(moon,pos,state,survival).isEmpty(),"manual removal "+key);
            h.assertTrue(LunarRelay.restriction(moon,pos,state,creative).isEmpty(),"creative blocked "+key);
        }
        String team="relay-"+UUID.randomUUID();
        h.runAfterDelay(5,()->{
            Habitat.place(moon,pos,"baliza_rv",team);
            var m=(Machine)moon.getBlockEntity(pos);
            var c=Craft.spawn(moon,team,"rv01",pos.east(2));
            try{
                var removal=new BlockEvent.BreakEvent(moon,pos,m.getBlockState(),survival);
                h.assertTrue(MinecraftForge.EVENT_BUS.post(removal),"unprotected lunar beacon");
                h.assertTrue(LunarRelay.restriction(moon,pos,m.getBlockState(),creative).isEmpty(),"creative beacon blocked");
                survival.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));
                h.assertTrue(!LunarRelay.restriction(moon,pos,m.getBlockState(),survival).isEmpty(),"lost mission device");
                var data=new CompoundTag();
                data.putUUID("rv",c.getUUID());data.putLong("rvPos",c.blockPosition().asLong());
                data.putInt("samples",2);
                c.energy(99900);m.store.fe=65;
                LunarRelay.charge(moon,m,data);
                h.assertTrue(c.battery()==99965&&m.store.fe==0,"partial charge");
                m.store.fe=100;
                LunarRelay.charge(moon,m,data);LunarRelay.charge(moon,m,data);
                h.assertTrue(c.battery()==100000&&m.store.fe==65,"capacity or duplicate payment");
                h.assertTrue(m.display[0].contains("100000")&&m.display[2].contains("2/3"),"stale rover readings");
                c.energy(10);c.team="other";
                LunarRelay.charge(moon,m,data);
                h.assertTrue(c.battery()==10&&m.store.fe==65,"foreign rover charged");
                c.team=team;data.putUUID("rv",UUID.randomUUID());
                LunarRelay.charge(moon,m,data);
                h.assertTrue(c.battery()==10&&m.store.fe==65,"wrong UUID charged");
                data.putUUID("rv",c.getUUID());
                c.setPos(c.getX(),c.getY()-33,c.getZ());
                LunarRelay.charge(moon,m,data);
                h.assertTrue(c.battery()==10&&m.store.fe==65,"out of range");
            }finally{
                c.discard();
                moon.removeBlock(pos,false);
                moon.getChunkSource().removeRegionTicket(Worlds.RV_TICKET,new ChunkPos(pos),2,pos);
            }
            h.succeed();
        });
    }
}
