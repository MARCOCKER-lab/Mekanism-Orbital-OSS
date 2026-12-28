package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static ar.orbital.OrbitalOptics.*;
import static ar.orbital.OrbitalOpticsField.*;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class OrbitalOpticsTests {
    @GameTest(template="empty")
    public static void opticsCycle(GameTestHelper h){
        var base=new BlockPos(2,2,2);var iss=base.east(2);
        h.setBlock(base,Orbital.block("terminal_lunar"));
        h.setBlock(iss,Orbital.block("terminal_iss"));
        Machine ground=(Machine)h.getBlockEntity(base),lab=(Machine)h.getBlockEntity(iss);
        CompoundTag t=new CompoundTag();t.putBoolean("camp",true);t.putBoolean("taller_lunar",true);
        t.putInt("baseFE",500000);t.putInt("issFE",300000);
        var n=create(t);
        var r=new BlockPos(0,74,0);
        ground.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item("impact_glass"),12));
        h.assertTrue(!beginGlass(ground,t,n,false),"started without radiator");
        n.putLong(RAD,r.asLong());
        h.assertTrue(beginGlass(ground,t,n,false)&&!beginGlass(ground,t,n,false),"duplicate glass job");
        h.assertTrue(t.getInt("baseFE")==460000&&ground.store.count("impact_glass")==8,"glass did not pay once");
        for(int i=0;i<30;i++)cool(t,n,0);
        h.assertTrue(n.getInt(GLASS)==20,"passive cooling in sunlight");
        int night=BoosterConfig.nightTicks();
        n.putBoolean(RAD+"Blocked",true);cool(t,n,night);
        n.remove(RAD+"Blocked");t.putInt("nightMode",2);cool(t,n,night);
        h.assertTrue(n.getInt(GLASS)==20,"power or sky block");
        t.putInt("nightMode",0);
        t=t.copy();n=data(t);
        for(int i=0;i<20;i++)cool(t,n,night);
        for(int i=27;i<36;i++)ground.store.inventory.setStackInSlot(i,new ItemStack(Items.STONE,64));
        h.assertTrue(!collect(ground,n,GLASS)&&n.contains(GLASS),"lost blank with full inventory");
        ground.store.inventory.setStackInSlot(27,ItemStack.EMPTY);
        h.assertTrue(collect(ground,n,GLASS)&&!collect(ground,n,GLASS),"duplicate output");
        lab.store.inventory.setStackInSlot(0,ground.store.inventory.extractItem(27,1,false));
        h.assertTrue(beginGlass(ground,t,n,true)&&t.getInt("baseFE")==340000,"active cooling cost");
        for(int i=0;i<30;i++)cool(t,n,0);
        h.assertTrue(collect(ground,n,GLASS),"active cooling in day");
        n.putLong(RAD,new BlockPos(0,57,450).asLong());
        h.assertTrue(!hot(n,0)&&beginGlass(ground,t,n,false),"permanent polar shade");
        for(int i=0;i<30;i++)cool(t,n,0);
        h.assertTrue(collect(ground,n,GLASS)&&t.getInt("baseFE")==300000,"polar cooling");
        h.assertTrue(beginLens(lab,t,n),"blank input");
        polish(t,n);
        h.assertTrue(!centered(n)&&n.getInt(LENS)==30&&t.getInt("issFE")==300000,"calibration required");
        for(String axis:AXES)n.putInt(axis,0);
        n.putBoolean("pause",true);polish(t,n);n.remove("pause");
        t.putInt("issFE",RESERVE);polish(t,n);
        h.assertTrue(n.getInt(LENS)==30&&t.getInt("issFE")==RESERVE,"power floor");
        t.putInt("issFE",300000);
        for(int i=0;i<30;i++)polish(t,n);
        h.assertTrue(collect(lab,n,LENS)&&t.getInt("issFE")==240000,"polishing bill");
        lab.store.inventory.setStackInSlot(0,lab.store.inventory.extractItem(27,1,false));
        t.putBoolean("l01",true);
        h.assertTrue(!align(lab,t,n)&&lab.store.count("lente_orbital")==1,"spent lens offline");
        t.putBoolean("signal",true);
        h.assertTrue(align(lab,t,n)&&enhanced(t)&&lab.store.count("lente_orbital")==0,"lens alignment");
        lab.store.inventory.setStackInSlot(0,ground.store.inventory.extractItem(27,1,false));
        h.assertTrue(beginLens(lab,t,n)&&centered(n),"calibration was not saved");
        var a=new BlockPos(600,74,0);
        n.putLong(A,a.asLong());n.putLong(B,a.south(15).asLong());
        h.assertTrue(quality(n,0)==0,"antenna separation");
        n.putLong(B,a.south(64).asLong());
        h.assertTrue(quality(n,0)==2&&quality(n,night)==3,"night signal gain");
        n.putInt("seconds",30);n.putInt("quality",3);
        listen(n,3,true);listen(n,0,false);
        h.assertTrue(n.getInt("seconds")==30,"noise or obstruction");
        for(int i=0;i<30;i++)listen(n,i==0?2:3,false);
        t.putBoolean("signal",false);transmit(t,n,0);
        h.assertTrue(n.getInt("pending")==2&&radioQuality(t,0)==0,"recording persistence");
        t=t.copy();n=data(t);t.putBoolean("signal",true);
        transmit(t,n,20);transmit(t,n,40);
        h.assertTrue(radioQuality(t,21)==2&&radioQuality(t,20+VALIDITY)==0&&n.getInt("records")==1,"duplicate or expired record");
        h.assertTrue(!t.contains("spectrum")&&!t.contains("burst"),"secret event modified");
        h.succeed();
    }
}
