package ar.orbital;

import java.util.UUID;
import mekanism.common.lib.security.ISecurityTile;
import mekanism.common.registries.MekanismBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class OrbitalAnnexTests {
    @GameTest(template="empty",timeoutTicks=400)
    public static void orbitalAssembly(GameTestHelper h){
        var server=h.getLevel().getServer();
        var orbit=server.getLevel(Orbital.ORBIT);
        String team="p_"+UUID.randomUUID();
        var t=Book.get(server).read(team);
        var base=Book.iss(t);
        for(int x=-4;x<=1;x++)for(int z=-1;z<=2;z++)
            orbit.getChunkAt(base.offset(16*x,0,16*z));
        t.putInt("issCabinFitting",1);
        for(String k:Book.station)
            h.assertTrue(OrbitalStation.add(orbit,t,k,team),"ISS "+k);
        var desk=(Machine)orbit.getBlockEntity(OrbitalStation.station(t,0));
        h.assertTrue(orbit.getBlockState(base.offset(-13,0,20)).is(Blocks.BARREL),"missing requested furnishing");
        h.assertTrue(orbit.isEmptyBlock(base.offset(19,0,20)),"dorm preference leaked to another delivery");
        h.assertTrue(OrbitalAnnexSurvey.record(orbit,t)&&t.getInt("issPressureGood")==6,"initial cabin check");
        var earth=server.overworld();
        t.putLong("home",h.absolutePos(BlockPos.ZERO).asLong());
        int energy=t.getInt("issFE");
        h.assertTrue(OrbitalAnnexSurvey.expose(earth,t,0),"core camera");
        var image=earth.getMapData(MapItem.makeKey(t.getInt("issPhoto0")));
        h.assertTrue(image!=null&&image.locked&&t.getInt("issPhoto0Pct")>0,"the map should be a real snapshot");
        h.assertTrue(OrbitalAnnexSurvey.expose(earth,t,0)&&energy-t.getInt("issFE")==2000,"double camera debit");
        var a=OrbitalAnnex.ports.get(0);
        var b=OrbitalAnnex.ports.get(1);
        h.assertTrue(!OrbitalAnnex.deploy(orbit,t,b,desk,true,true).isEmpty(),"port B without lab");
        build(h,orbit,t,team,desk,a);
        h.assertTrue(OrbitalStation.add(orbit,t,"iss_lab",team),"reserved west port obstructs lab");
        build(h,orbit,t,team,desk,b);
        h.assertTrue(OrbitalStation.add(orbit,t,"iss_habitat",team),"west habitat expansion");
        h.assertTrue(OrbitalStation.add(orbit,t,"iss_nodo",team),"node expansion");
        h.assertTrue(OrbitalStation.add(orbit,t,"iss_cupula",team),"cupola expansion");
        h.assertTrue(t.getInt("iss")==7&&Book.station(t),"annex must not replace a mandatory delivery");
        h.assertTrue(OrbitalAnnexSurvey.record(orbit,t)&&t.getInt("issPressureGood")==t.getInt("rooms"),"expansion leak");
        h.succeed();
    }
    private static void build(GameTestHelper h,ServerLevel l,CompoundTag t,String team,Machine desk,OrbitalAnnex.Port port){
        int initial=t.getInt("rooms");
        int energy=t.getInt("issFE");
        var o=port.origin(t);
        var shell=port.source(t).relative(port.side(),5).above();
        var wall=l.getBlockState(shell);
        String which="port "+port.letter()+": ";
        desk.store.inventory.setStackInSlot(0,new ItemStack(Orbital.item("iss_nodo")));
        desk.store.inventory.setStackInSlot(1,new ItemStack(Orbital.item("puerta")));
        l.setBlockAndUpdate(o,Blocks.STONE.defaultBlockState());
        h.assertTrue(!OrbitalAnnex.deploy(l,t,port,desk,false,true).isEmpty()&&l.getBlockState(o).is(Blocks.STONE)
                &&energy==t.getInt("issFE")&&desk.store.count("iss_nodo")==1,which+"obstruction consumed supplies");
        l.removeBlock(o,false);
        String deploy=OrbitalAnnex.deploy(l,t,port,desk,false,true);
        h.assertTrue(deploy.isEmpty(),which+deploy);
        h.assertTrue(desk.store.count("iss_nodo")==0&&desk.store.count("puerta")==0&&energy-t.getInt("issFE")==24000,
                which+"frame bill");
        h.assertTrue(l.getBlockState(shell)==wall&&t.getInt("rooms")==initial&&OrbitalStation.sealed(l,t,port.parentRoom(t)),
                which+"unsealed parent during construction");
        var p=o.above(5);
        h.assertTrue(OrbitalStation.contains(t,p)&&OrbitalStation.roomAt(t,p)<0,which+"frame in pressure network too soon");
        for(int x=-2;x<=2;x++)for(int y=-1;y<=1;y++){
            if(x!=0||y!=0)l.setBlockAndUpdate(o.offset(y,5,x),Blocks.IRON_BLOCK.defaultBlockState());
            for(var d:Direction.Plane.HORIZONTAL)if(d!=port.side().getOpposite())
                l.setBlockAndUpdate(o.relative(d,5).relative(d.getClockWise(),x).above(2+y),Blocks.GLASS.defaultBlockState());
        }
        h.assertTrue(!OrbitalAnnex.inspect(l,t,port,0,true).isEmpty()&&t.getLong(port.key()+"Leak")==p.asLong(),
                which+"smoke at "+BlockPos.of(t.getLong(port.key()+"Leak"))+" instead of "+p);
        l.setBlockAndUpdate(p,Blocks.IRON_BLOCK.defaultBlockState());
        String pressure=OrbitalAnnex.inspect(l,t,port,10,true);
        h.assertTrue(pressure.isEmpty(),which+pressure);
        l.removeBlock(p,false);
        h.assertTrue(!OrbitalAnnex.open(l,t,port,true).isEmpty()&&l.getBlockState(shell)==wall,which+"stale seal test");
        l.setBlockAndUpdate(p,Blocks.IRON_BLOCK.defaultBlockState());
        h.assertTrue(OrbitalAnnex.inspect(l,t,port,20,true).isEmpty(),which+"retest");
        h.assertTrue(port.draft(t.copy()),which+"draft persistence");
        String result=OrbitalAnnex.open(l,t,port,true);
        h.assertTrue(result.isEmpty(),which+result);
        h.assertTrue(l.isEmptyBlock(shell)&&!Breach.pressurized(t,initial)&&!OrbitalStation.sealed(l,t,initial),
                which+"no pump cycle");
        int air=t.getInt("issO2"),fe=t.getInt("issFE");
        for(int i=0;i<60;i++)Breach.tick(l,team,t,i);
        h.assertTrue(Breach.pressurized(t,initial)&&OrbitalStation.sealed(l,t,initial)&&fe-t.getInt("issFE")==600
                &&air==t.getInt("issO2")&&OrbitalAnnex.panorama(l,t),which+"commissioning");
        l.setBlockAndUpdate(o.offset(2,0,1),Blocks.BREWING_STAND.defaultBlockState());
        h.assertTrue(OrbitalAnnex.lab(l,t),which+"lab not active");
        var socket=o.offset(2,0,2);
        Habitat.place(l,socket,"compactador",team);
        int before=t.getInt("issFE");
        var work=(Machine)l.getBlockEntity(socket);
        h.assertTrue(OrbitalAnnex.supply(l,"outsider",t,port)==0&&work.store.fe==0,which+"foreign connection");
        h.assertTrue(OrbitalAnnex.supply(l,team,t,port)==4000&&work.store.fe==4000&&t.getInt("issFE")==before-4000,which+"power ledger");
        t.putInt("issFE",120001);
        h.assertTrue(OrbitalAnnex.supply(l,team,t,port)==1&&OrbitalAnnex.supply(l,team,t,port)==0,which+"reserve");
        t.putInt("issFE",before-4001);
        h.assertTrue(SideConfig.configure(work,"side/3/0/0")&&OrbitalAnnex.supply(l,team,t,port)==0,which+"blocked bottom face");
        l.setBlockAndUpdate(socket,MekanismBlocks.ENRICHMENT_CHAMBER.getBlock().defaultBlockState());
        var chamber=(ISecurityTile)l.getBlockEntity(socket);
        chamber.setOwnerUUID(UUID.fromString(team.substring(2)));
        h.assertTrue(OrbitalAnnex.supply(l,"outsider",t,port)==0,which+"foreign machine");
        before=t.getInt("issFE");
        int sent=OrbitalAnnex.supply(l,team,t,port);
        h.assertTrue(sent>0&&sent<=4000&&before-t.getInt("issFE")==sent,which+"Mekanism chamber input");
        h.assertTrue(!OrbitalAnnex.open(l,t,port,true).isEmpty()&&t.getInt("rooms")==initial+1,
                which+"duplicate connection");
        l.removeBlock(p,false);Breach.inspect(t,initial);
        for(int i=0;i<80;i++)Breach.tick(l,team,t,i);
        h.assertTrue(Breach.isolated(t,initial)&&air-t.getInt("issO2")==400&&OrbitalStation.sealed(l,t,port.parentRoom(t)),
                which+"breach escaped the new module");
        l.setBlockAndUpdate(p,Blocks.GLASS.defaultBlockState());Breach.inspect(t,initial);
        for(int i=0;i<60;i++)Breach.tick(l,team,t,i);
        h.assertTrue(OrbitalStation.sealed(l,t,initial),which+"repair");
    }
}
