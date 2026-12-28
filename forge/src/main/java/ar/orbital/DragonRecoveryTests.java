package ar.orbital;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class DragonRecoveryTests {
    @GameTest(template="empty")
    public static void dragonRecovery(GameTestHelper h){
        var level=h.getLevel();
        BlockPos origin=new BlockPos(1,1,1),spot=new BlockPos(3,2,3);
        h.setBlock(origin,Orbital.block("controlador"));
        var pad=(Machine)h.getBlockEntity(origin);
        pad.team="dragon-recovery-"+UUID.randomUUID();
        var team=Book.data(pad);
        team.putInt("iss",7);
        var site=h.absolutePos(spot);
        for(boolean sea:new boolean[]{false,true}){
            h.setBlock(spot.below(),sea?Blocks.WATER:Blocks.GRASS_BLOCK);
            var hull=Craft.spawn(level,pad.team,"dragon_down",site);
            var flight=UUID.randomUUID();
            team.putUUID("flight_dragon",flight);
            team.putUUID("flight_dragon_craft",hull.getUUID());
            team.putUUID("dragonRecoveryFlight",flight);
            team.putLong("dragonRecovery",site.asLong());
            hull.extra.putBoolean("arrival",true);
            hull.extra.putUUID("flight",flight);
            hull.getEntityData().set(Craft.WATER,sea);
            h.assertTrue(DragonRecovery.park(level,team,pad.team,site,hull),"no recovery");
            team.remove("flight_dragon_craft");
            team.putBoolean("returned",true);
            var pos=Vec3.atBottomCenterOf(site);
            if(sea)pos=pos.add(0,-.23,0);
            hull.tick();
            h.assertTrue(hull.isAlive()&&hull.canBeCollidedWith()&&hull.getBbWidth()>2.5f
                &&hull.position().distanceTo(pos)<.01&&hull.getDeltaMovement().equals(Vec3.ZERO)
                &&team.getUUID("parkedDragon").equals(hull.getUUID()),"landing position or collision");
            var restored=new Craft(Orbital.CRAFT.get(),level);
            restored.load(hull.saveWithoutId(new CompoundTag()));
            h.assertTrue(restored.parked()&&restored.canBeCollidedWith()&&restored.getUUID().equals(hull.getUUID())
                &&restored.position().distanceTo(pos)<.01&&restored.getEntityData().get(Craft.TIME)==DragonReturn.END
                &&DragonReturn.water(restored)==sea,"lost recovered Dragon after load");
            h.assertTrue(!Launch.prepare(pad,"revuelo_dragon").isEmpty()&&hull.isAlive()&&team.getBoolean("returned"),
                "failed assembly consumed the recovered capsule");
            pad.state.putBoolean("first",true);
            h.assertTrue(Launch.prepare(pad,"revuelo_dragon").isEmpty(),"reuse unavailable");
            Launch.reserve(pad,"revuelo_dragon");
            DragonRecovery.validate(restored);
            h.assertTrue(hull.isRemoved()&&restored.isRemoved()&&!team.hasUUID("parkedDragon")
                &&!team.getBoolean("returned"),"duplicate after reserving Dragon");
            pad.state.putBoolean("first",true);
            h.assertTrue(!Launch.prepare(pad,"revuelo_dragon").isEmpty(),"second reservation");
            pad.state.putBoolean("first",false);
            pad.recipe="revuelo_dragon";pad.work=100;
            DragonRecovery.cancelAssembly(pad);
            var returned=team.getUUID("parkedDragon");
            DragonRecovery.cancelAssembly(pad);
            h.assertTrue(team.getBoolean("returned")&&returned.equals(team.getUUID("parkedDragon"))
                &&level.getEntity(returned) instanceof Craft c&&c.parked(),"interrupted assembly lost or doubled capsule");
            pad.work=0;pad.recipe="";
            DragonRecovery.take(level,team);
        }
        h.succeed();
    }
}
