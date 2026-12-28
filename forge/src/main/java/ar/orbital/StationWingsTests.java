package ar.orbital;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class StationWingsTests {
    @GameTest(template="empty",timeoutTicks=400)
    public static void stationSolarTruss(GameTestHelper h){
        var server=h.getLevel().getServer();
        var level=server.getLevel(Orbital.ORBIT);
        var team="solar-"+UUID.randomUUID();
        var data=Book.get(server).read(team);
        var origin=Book.iss(data);
        h.assertTrue(Habitat.addISS(level,data,"iss_centro",team),"station core");
        h.assertTrue(Habitat.addISS(level,data,"iss_nodo",team),"station node");
        var plan=new LinkedHashMap<BlockPos,String>();
        StationWings.wings(plan,origin,0);

        // Ninguna de las dos ménsulas puede transmitir la carga al cristal.
        for(int x:new int[]{-4,4}){
            var foot=origin.offset(x,5,0);
            var base=level.getBlockState(foot);
            h.assertTrue(base.is(Orbital.block("orb_chasis"))&&base.isCollisionShapeFullBlock(level,foot),"truss foot "+x);
            h.assertTrue(level.getBlockState(foot.above()).is(Orbital.block("orb_celosia")),"missing roof strut "+x);
            level.setBlock(foot,Orbital.block("cristal_mek").defaultBlockState(),3);
            rejected(h,level,data,team,foot,0);
            level.setBlock(foot,base,3);
        }
        h.assertTrue(Habitat.addISS(level,data,"iss_energia",team),"first wing pair");
        for(String cargo:Book.station.subList(3,Book.station.size()))
            h.assertTrue(Habitat.addISS(level,data,cargo,team),"station assembly "+cargo);
        h.assertTrue(Book.station(data),"incomplete station before expansion");
        checkStructure(h,level,data,plan);

        var extension=new LinkedHashMap<BlockPos,String>();
        StationWings.wings(extension,origin,1);
        // El empalme queda fuera del volumen nuevo. Debe comprobarse incluso si
        // el espacio de las dos alas adicionales está completamente despejado.
        for(int x:new int[]{-54,54}){
            var seam=origin.offset(x,10,-3);
            var joint=level.getBlockState(seam);
            level.setBlock(seam,Blocks.AIR.defaultBlockState(),3);
            rejected(h,level,data,team,seam,1);
            level.setBlock(seam,joint,3);
        }
        // Un obstáculo en el último extremo tampoco debe dejar media viga.
        var end=origin.offset(-85,10,29);
        h.assertTrue(extension.containsKey(end)&&level.isEmptyBlock(end),"wingtip test position");
        level.setBlock(end,Blocks.STONE.defaultBlockState(),3);
        rejected(h,level,data,team,end,1);
        h.assertTrue(level.getBlockState(end).is(Blocks.STONE),"overwrote obstruction");
        level.setBlock(end,Blocks.AIR.defaultBlockState(),3);
        for(var at:extension.keySet()){
            if(plan.containsKey(at)||!level.isEmptyBlock(at)||OrbitalStation.contains(data,at))
                h.fail("overlap or partial extension at "+at);
        }
        h.assertTrue(Habitat.addISS(level,data,"iss_energia",team),"retry after repair");
        h.assertTrue(data.getInt("powerSets")==2&&!data.contains("obstruction"),"stale wing reservation");
        plan.putAll(extension);
        checkStructure(h,level,data,plan);
        h.assertTrue(OrbitalStation.sealed(level,data,0),"damaged cabin after wing extension");
        h.succeed();
    }

    private static void rejected(GameTestHelper h,ServerLevel level,CompoundTag data,String team,BlockPos where,int sets){
        int energy=data.getInt("issFE"),stage=data.getInt("iss");
        h.assertTrue(!Habitat.addISS(level,data,"iss_energia",team),"unsafe assembly at "+where);
        h.assertTrue(where.toShortString().equals(data.getString("obstruction")),"wrong obstruction at "+where);
        h.assertTrue(data.getInt("powerSets")==sets&&data.getInt("issFE")==energy&&data.getInt("iss")==stage,
            "rejected delivery altered station state");
    }

    private static void checkStructure(GameTestHelper h,ServerLevel level,CompoundTag data,Map<BlockPos,String> plan){
        var origin=Book.iss(data);
        int gold=0,blue=0;
        for(var entry:plan.entrySet()){
            var pos=entry.getKey();var id=entry.getValue();
            if(!level.getBlockState(pos).is(Orbital.block(id))||!OrbitalStation.contains(data,pos))
                h.fail("missing or unprotected truss piece "+id+" at "+pos);
            if(!id.equals(plan.get(pos.offset(2*(origin.getX()-pos.getX()),0,0))))
                h.fail("asymmetric truss at "+pos);
            if(id.equals("orb_ala_oro"))gold++;
            if(id.equals("orb_ala_azul"))blue++;
        }
        h.assertTrue(gold==4*2*5*30*data.getInt("powerSets")&&blue==gold,"incomplete solar blankets");
        // Recorrer por caras, sin usar los bloques de las salas como atajo.
        // Los dos apoyos deben pertenecer a una misma pieza continua.
        var isolated=new HashSet<>(plan.keySet());
        var queue=new ArrayDeque<BlockPos>();
        var left=origin.offset(-4,7,0);var right=origin.offset(4,7,0);
        h.assertTrue(isolated.remove(left)&&isolated.contains(right),"detached roof supports");
        queue.add(left);
        while(!queue.isEmpty()){
            var pos=queue.removeFirst();
            for(var d:Direction.values()){
                var next=pos.relative(d);
                if(isolated.remove(next))queue.addLast(next);
            }
        }
        if(!isolated.isEmpty())h.fail("floating station component at "+isolated.iterator().next());
    }
}
