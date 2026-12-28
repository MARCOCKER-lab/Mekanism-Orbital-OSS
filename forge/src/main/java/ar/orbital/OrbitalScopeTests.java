package ar.orbital;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static ar.orbital.OrbitalScopeFrame.*;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class OrbitalScopeTests {
    @GameTest(template="empty",timeoutTicks=200)
    public static void scopeSegments(GameTestHelper h){
        var orbit=h.getLevel().getServer().getLevel(Orbital.ORBIT);
        var o=new BlockPos(504,224,-70); // El plan entero cabe en este único chunk.
        var all=plan(FULL,FULL,3);
        Worlds.track(orbit,o);orbit.getChunkAt(o);
        h.runAfterDelay(5,()->{
            var t=new CompoundTag();
            var anchor=o.offset(ROOT);
            h.assertTrue(orbit.isEmptyBlock(anchor),"scope anchor taken");
            for(var q:all.keySet())h.assertTrue(orbit.isEmptyBlock(o.offset(q)),"scope site taken");
            try{
                OrbitalScope.delivery(t);
                h.assertTrue(OrbitalScope.supply(t)==0,"legacy satellite became a pallet");
                t.putBoolean("telescopio",true);OrbitalScope.delivery(t);
                h.assertTrue(OrbitalScope.supply(t)==3,"first 3 folded mirrors");
                var foundation=current(t);
                h.assertTrue(!assemble(orbit,o,Map.of(),foundation).isEmpty(),"unsupported telescope");
                orbit.setBlock(anchor,Orbital.block("orb_chasis").defaultBlockState(),3);
                h.assertTrue(assemble(orbit,o,Map.of(),foundation).isEmpty(),"frame installation");
                t.putBoolean("scopeFrame",true);t.putInt("issFE",100000);
                var blocked=o.offset(PINS[0]).above();orbit.setBlock(blocked,Blocks.OBSIDIAN.defaultBlockState(),3);
                OrbitalScope.install(orbit,o,t,0);
                h.assertTrue(orbit.getBlockState(blocked).is(Blocks.OBSIDIAN)&&t.getInt("issFE")==100000
                    &&t.getInt("scopeFaces")==0,"obstruction charged or replaced");
                orbit.removeBlock(blocked,false);
                for(int pin:new int[]{3,0,5,0,1,6})OrbitalScope.install(orbit,o,t,pin);
                h.assertTrue(OrbitalScope.supply(t)==0&&t.getInt("issFE")==97000
                    &&t.getInt("scopeRad")==0,"overdraw, duplicate pin or early cooling");
                var book=new Book();book.teams.put("qa",t);
                t=Book.load(book.save(new CompoundTag()).copy()).read("qa");
                OrbitalScope.delivery(t);
                for(int pin:new int[]{1,2,4,6,7,7})OrbitalScope.install(orbit,o,t,pin);
                h.assertTrue(!OrbitalScope.ready(t)&&t.getInt("scopeFaces")==FULL
                    &&t.getInt("scopeRad")==3&&t.getInt("issFE")==92000,"radiator locking");
                t.putBoolean("scopeFocus",true);
                h.assertTrue(OrbitalScope.ready(t),"6-facet first light");
                OrbitalScope.install(orbit,o,t,0);
                h.assertTrue(t.getInt("scopeWings")==0,"unpaid expansion");
                OrbitalScope.delivery(t);
                for(int i=0;i<6;i++)OrbitalScope.install(orbit,o,t,i);
                h.assertTrue(!OrbitalScope.ready(t)&&t.getInt("scopeWings")==FULL
                    &&t.getInt("issFE")==86000&&intact(orbit,o,all),"18-facet expansion");
                sweep(h,t);
            }finally{
                for(var q:all.keySet())orbit.removeBlock(o.offset(q),false);
                orbit.removeBlock(anchor,false);
                orbit.getChunkSource().removeRegionTicket(Worlds.RV_TICKET,new ChunkPos(o),2,o);
            }
            h.succeed();
        });
    }
    private static void sweep(GameTestHelper h,CompoundTag t){
        OrbitalScopeSurvey.start(t,2,true);
        var original=t.getCompound("scopeScan");
        var resumed=original.copy();
        for(int i=0;i<16;i++){
            OrbitalScopeSurvey.step(original,77104L);
            if(i==7)resumed=resumed.copy();
            OrbitalScopeSurvey.step(resumed,77104L);
        }
        h.assertTrue(original.equals(resumed)&&original.getInt("done")==16
            &&!original.getList("peaks",Tag.TAG_COMPOUND).isEmpty(),"resumed lunar exposure");
        var pair=new ListTag();
        for(int i=0;i<2;i++){
            var peak=new CompoundTag();peak.putInt("kind",4+i);peak.putInt("x",-21+12*i);peak.putInt("z",18);
            pair.add(peak);
        }
        original.put("peaks",pair);original.putBoolean("expanded",false);
        var basic=String.join("/",OrbitalScopeSurvey.report(original));
        original.putBoolean("expanded",true);
        var advanced=String.join("/",OrbitalScopeSurvey.report(original));
        h.assertTrue(basic.contains("doble")&&!basic.contains("Cobre")&&advanced.contains("Cobre")
            &&advanced.contains("Estaño")&&advanced.contains("±4 m"),"unresolved mineral pair");
    }
}
