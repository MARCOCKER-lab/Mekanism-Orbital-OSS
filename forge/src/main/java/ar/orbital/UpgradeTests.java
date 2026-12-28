package ar.orbital;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mekanism.api.Upgrade;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static mekanism.api.Upgrade.*;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public class UpgradeTests {
    private static Machine place(GameTestHelper h,String kind,int x,int z){
        var pos=new BlockPos(x,1,z);
        h.setBlock(pos,Orbital.block(kind));
        return (Machine)h.getBlockEntity(pos);
    }
    private static void install(GameTestHelper h,Machine m,Upgrade type,int n){
        var items=UpgradeUtils.getStack(type,n);
        h.assertTrue(m.upgrades.install(items,true)==n&&items.isEmpty()
            &&m.getComponent().getUpgrades(type)==n,"install "+type+" x"+n+" on "+m.kind());
    }
    private record Batch(int ticks,int spent){}

    @GameTest(template="empty")
    public static void upgradeCycles(GameTestHelper h){
        var job=Plans.get("compactador","fibra");
        var base=run(h,job,false,false);
        var fast=run(h,job,true,false);
        var eco=run(h,job,false,true);
        var both=run(h,job,true,true);
        h.assertTrue(base.ticks==job.ticks()&&base.spent==job.ticks()*job.cost(),"original cycle "+base);
        h.assertTrue(fast.ticks<base.ticks&&fast.spent>base.spent,"speed "+fast+" vs "+base);
        h.assertTrue(eco.ticks==base.ticks&&eco.spent<base.spent,"energy "+eco+" vs "+base);
        h.assertTrue(both.ticks==fast.ticks&&both.spent<fast.spent,"combined "+both+" vs "+fast);
        h.succeed();
    }
    // Medir el lote a través del ticker y el almacén, incluida una recarga a mitad de camino.
    private static Batch run(GameTestHelper h,Plans.Job job,boolean fast,boolean eco){
        var m=place(h,Plans.rolling.contains(job.mode())?"laminador":"compactador",fast?4:1,eco?4:1);
        // Las cinco recetas base se ensayan seguidas en la misma posición.
        m.store.fe=0;
        if(fast)install(h,m,SPEED,SPEED.getMax());
        if(eco)install(h,m,ENERGY,ENERGY.getMax());
        int supply=m.store.power.receiveEnergy(Stores.ENERGY,false);
        int slot=0;
        for(var item:job.needs().entrySet())
            h.assertTrue(m.store.io.insertItem(slot++,new ItemStack(Orbital.item(item.getKey()),item.getValue()),false).isEmpty(),"input");
        int duration=m.upgrades.ticks(job),cost=m.upgrades.cost(job);
        int speed=fast?SPEED.getMax():0,energy=eco?ENERGY.getMax():0;
        h.assertTrue(duration==m.upgrades.ticks(job,speed)&&cost==m.upgrades.cost(job,speed,energy)
            &&m.store.power.getMaxEnergyStored()==m.upgrades.capacity(energy),"preview differs from actual batch");
        var reason=m.begin(job,null);
        h.assertTrue(reason.isEmpty()&&m.work==duration&&cost>0,"start "+reason);
        var extra=UpgradeUtils.getStack(MUFFLING);
        h.assertTrue(m.upgrades.install(extra,false)==0&&extra.getCount()==1,"changed a running batch");
        if(fast){
            m.getComponent().removeUpgrade(SPEED,true);
            h.assertTrue(m.upgrades.count(SPEED)==speed&&m.getComponent().getUpgradeOutputSlot().isEmpty(),"running batch stripped");
        }
        int ticks=0;
        while(m.work>0&&ticks<job.ticks()){
            if(ticks==duration/2){
                m.load(m.saveWithoutMetadata().copy());
                h.assertTrue(m.work==duration&&m.progress==ticks&&m.upgrades.cost(job)==cost,"resumed batch");
            }
            Machine.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
            ticks++;
            h.assertTrue(supply-m.store.fe==ticks*cost,"energy at tick "+ticks);
        }
        h.assertTrue(ticks==duration&&m.work==0&&m.progress==0,"duration "+ticks+"/"+duration+" "+m.status);
        var result=m.store.io.extractItem(27,64,false);
        h.assertTrue(ItemStack.matches(result,new ItemStack(Orbital.item(job.id()),job.count())),"wrong yield "+result);
        Machine.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
        for(int i=0;i<36;i++)h.assertTrue(m.store.inventory.getStackInSlot(i).isEmpty(),"unpaid input or duplicate output "+i);
        return new Batch(ticks,supply-m.store.fe);
    }

    @GameTest(template="empty")
    public static void formingCycles(GameTestHelper h){
        var energy=Map.of("panel",108000,"larguero",90000,"aporte",54000,"ligera",90000,"tejido",63000);
        var jobs=Plans.jobs("laminador");
        h.assertTrue(jobs.size()==energy.size(),"formadora · catálogo inesperado");
        for(var job:jobs){
            h.assertTrue(job.ticks()==45*20&&energy.containsKey(job.id()),"ciclo base · "+job.id());
            var base=run(h,job,false,false);
            h.assertTrue(base.ticks==900&&base.spent==energy.get(job.id()),"tiempo o energía · "+job.id()+" "+base);
        }
        var panel=Plans.get("laminador","panel");
        var fast=run(h,panel,true,false);
        var eco=run(h,panel,false,true);
        var both=run(h,panel,true,true);
        h.assertTrue(fast.ticks<900&&fast.spent>108000,"velocidad · "+fast);
        h.assertTrue(eco.ticks==900&&eco.spent<108000,"energía · "+eco);
        h.assertTrue(both.ticks==fast.ticks&&both.spent<fast.spent,"combinadas · "+both);
        h.succeed();
    }

    private static FakePlayer player(GameTestHelper h,Machine m){
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"UpgradeTest"));
        p.setPos(Vec3.atCenterOf(m.getBlockPos().south(2)));
        return p;
    }
    private static int held(Inventory inv,Upgrade type){
        return inv.countItem(UpgradeUtils.getStack(type).getItem());
    }
    @GameTest(template="empty")
    public static void upgradeInventory(GameTestHelper h){
        var m=place(h,"banco",2,2);
        var p=player(h,m);
        var inv=p.getInventory();
        inv.setItem(0,UpgradeUtils.getStack(SPEED,2));
        for(var action:List.of("upgrade/add","upgrade/max/speed/1","upgrade/foo/speed","upgrade/add/filter"))
            m.press(p,action);
        h.assertTrue(held(inv,SPEED)==2&&m.upgrades.count(SPEED)==0,"invalid panel request");
        inv.clearContent();
        for(var u:List.of(SPEED,ENERGY,MUFFLING)){
            int n=u.getMax()+2;
            String key=u.getRawName();
            inv.setItem(0,UpgradeUtils.getStack(u,n));
            m.press(p,"upgrade/add/"+key);
            h.assertTrue(m.upgrades.count(u)==1&&held(inv,u)==n-1,"single "+key);
            m.press(p,"upgrade/max/"+key);
            m.press(p,"upgrade/add/"+key);
            h.assertTrue(m.upgrades.count(u)==u.getMax()&&held(inv,u)==2,"limit "+key);
            if(u==MUFFLING)h.assertTrue(m.upgrades.volume(1)==0,"full muffling");
            m.press(p,"upgrade/remove/"+key);
            h.assertTrue(held(inv,u)==3&&m.upgrades.count(u)==u.getMax()-1,"return one "+key);
            m.press(p,"upgrade/all/"+key);
            m.press(p,"upgrade/all/"+key);
            h.assertTrue(held(inv,u)==n&&m.upgrades.count(u)==0,"duplicate or missing "+key);
            inv.clearContent();
        }
        h.assertTrue(m.upgrades.volume(1)==1,"sound after removal");
        for(var u:List.of(FILTER,GAS,ANCHOR,STONE_GENERATOR)){
            var item=UpgradeUtils.getStack(u);
            h.assertTrue(!m.getComponent().supports(u)&&m.upgrades.install(item,true)==0&&item.getCount()==1,"unsupported "+u);
        }
        var custom=UpgradeUtils.getStack(SPEED);
        custom.getOrCreateTag().putString("test","keep");
        h.assertTrue(m.upgrades.install(custom,false)==0&&custom.getCount()==1,"custom stack consumed");
        var pad=place(h,"controlador",4,4);
        var speed=UpgradeUtils.getStack(SPEED);
        h.assertTrue(!pad.supportsUpgrades()&&pad.upgrades.install(speed,false)==0&&speed.getCount()==1,"launch controller upgraded");
        install(h,m,SPEED,2);
        for(int i=0;i<inv.items.size();i++)inv.setItem(i,new ItemStack(Items.STONE,64));
        m.press(p,"upgrade/all/"+SPEED.getRawName());
        h.assertTrue(m.upgrades.count(SPEED)==2&&held(inv,SPEED)==0,"full inventory lost upgrades");
        inv.setItem(0,ItemStack.EMPTY);
        m.press(p,"upgrade/all/"+SPEED.getRawName());
        h.assertTrue(m.upgrades.count(SPEED)==0&&held(inv,SPEED)==2,"retry withdrawal");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void upgradeStorage(GameTestHelper h){
        var m=place(h,"fundidor_hielo",2,2);
        var before=m.saveWithoutMetadata().copy();
        var inv=h.makeMockSurvivalPlayer().getInventory();
        // La ranura nativa conserva el ítem durante los 20 ticks de instalación de Mekanism.
        m.getComponent().getUpgradeSlot().setStack(UpgradeUtils.getStack(ENERGY));
        m.load(m.saveWithoutMetadata().copy());
        for(int i=0;i<20;i++)Machine.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
        h.assertTrue(m.getComponent().getUpgradeSlot().getCount()==1&&m.upgrades.count(ENERGY)==0,"native upgrade pending");
        Machine.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
        h.assertTrue(m.getComponent().getUpgradeSlot().isEmpty()&&m.upgrades.count(ENERGY)==1,"native upgrade install");
        install(h,m,SPEED,2);
        install(h,m,MUFFLING,1);
        var cable=m.getCapability(ForgeCapabilities.ENERGY,Direction.UP).orElseThrow(IllegalStateException::new);
        int capacity=cable.getMaxEnergyStored();
        var job=Plans.get(m.kind(),"agua_lunar_mb");
        h.assertTrue(m.upgrades.ticks(job,2)==m.upgrades.ticks(job)&&m.upgrades.cost(job,2,1)==m.upgrades.cost(job)
            &&m.upgrades.capacity(1)==capacity,"partial upgrade preview");
        h.assertTrue(capacity>Stores.ENERGY&&cable.receiveEnergy(Integer.MAX_VALUE,false)==capacity,"upgraded FE capacity");
        var saved=m.saveWithoutMetadata().copy();
        var expected=Map.of(ENERGY,1,SPEED,2,MUFFLING,1);
        h.assertTrue(expected.equals(Upgrade.buildMap(saved.getCompound("componentUpgrade"))),"Mekanism saved format");
        for(var tag:List.of(saved,m.getUpdateTag())){
            var copy=new Machine(m.getBlockPos(),m.getBlockState());
            copy.load(tag.copy());
            expected.forEach((u,n)->h.assertTrue(copy.upgrades.count(u)==n,"upgrade snapshot "+u));
            h.assertTrue(copy.store.fe==capacity&&copy.store.power.getMaxEnergyStored()==capacity,"FE truncated on load");
            h.assertTrue(copy.upgrades.volume(1)>0&&copy.upgrades.volume(1)<1,"partial muffling");
        }
        h.assertTrue(m.upgrades.remove(ENERGY,true,inv)==0&&held(inv,ENERGY)==0&&m.store.fe==capacity,"lost excess FE");
        m.consume(capacity-Stores.ENERGY);
        h.assertTrue(m.upgrades.remove(ENERGY,true,inv)==1&&held(inv,ENERGY)==1
            &&cable.getMaxEnergyStored()==Stores.ENERGY&&cable.getEnergyStored()==Stores.ENERGY,"remove energy at limit");
        var damaged=saved.copy();
        Upgrade.saveMap(Map.of(SPEED,999,ENERGY,-2,GAS,1),damaged.getCompound("componentUpgrade"));
        m.load(damaged);
        h.assertTrue(m.upgrades.count(SPEED)==SPEED.getMax()&&m.upgrades.count(ENERGY)==0&&m.upgrades.count(GAS)==0
            &&m.store.fe==Stores.ENERGY,"unbounded upgrade NBT");
        // Un type ausente o textual se lee como 0 (SPEED) si no se valida antes de llamar a Mekanism.
        var levels=damaged.getCompound("componentUpgrade").getList("upgrades",Tag.TAG_COMPOUND);
        levels.clear();
        var missing=SPEED.getTag(2);
        var text=ENERGY.getTag(3);
        var bytes=MUFFLING.getTag(1);
        missing.remove("type");
        text.putString("type","energy");
        bytes.putByte("amount",(byte)1);
        levels.add(missing);
        levels.add(text);
        levels.add(bytes);
        m.load(damaged);
        h.assertTrue(m.getComponent().getInstalledTypes().isEmpty(),"malformed NBT granted upgrades");
        m.load(saved);
        before.remove("componentUpgrade");
        m.load(before);
        h.assertTrue(m.upgrades.count(SPEED)==0&&m.upgrades.volume(1)==1,"legacy data retained upgrades");
        h.succeed();
    }

    private static boolean click(FakePlayer p,BlockPos pos){
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.SOUTH,pos,false);
        var event=new RightClickBlock(p,InteractionHand.MAIN_HAND,pos,hit);
        Upgrades.interact(event);
        return event.isCanceled();
    }
    @GameTest(template="empty")
    public static void upgradeProxy(GameTestHelper h){
        var m=place(h,"laminador",2,2);
        var pos=m.getBlockPos();
        var proxy=pos.south().above();
        Volumes.install(m.kind(),h.getLevel(),pos,m.getBlockState());
        var p=player(h,m);
        m.claim(p);
        p.setItemInHand(InteractionHand.MAIN_HAND,UpgradeUtils.getStack(SPEED,1));
        h.assertTrue(!click(p,pos)&&m.upgrades.count(SPEED)==0,"ordinary click installed an upgrade");
        p.setShiftKeyDown(true);
        h.assertTrue(click(p,pos)&&p.getMainHandItem().isEmpty()&&m.upgrades.count(SPEED)==1,"sneak install");
        var stranger=player(h,m);
        stranger.setShiftKeyDown(true);
        stranger.setItemInHand(InteractionHand.MAIN_HAND,UpgradeUtils.getStack(SPEED));
        click(stranger,proxy);
        h.assertTrue(stranger.getMainHandItem().getCount()==1&&m.upgrades.count(SPEED)==1,"bypassed ownership at proxy");
        p.setItemInHand(InteractionHand.MAIN_HAND,UpgradeUtils.getStack(SPEED,SPEED.getMax()));
        h.assertTrue(click(p,proxy)&&p.getMainHandItem().getCount()==1&&m.upgrades.count(SPEED)==SPEED.getMax(),"proxy cap");
        h.getLevel().removeBlock(pos,false);
        var drops=h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(1.5));
        int count=drops.stream().map(ItemEntity::getItem).filter(s->s.is(UpgradeUtils.getStack(SPEED).getItem()))
            .mapToInt(ItemStack::getCount).sum();
        h.assertTrue(count==SPEED.getMax(),"unexpected upgrades after breaking press "+count);
        drops.forEach(ItemEntity::discard);
        h.succeed();
    }
}
