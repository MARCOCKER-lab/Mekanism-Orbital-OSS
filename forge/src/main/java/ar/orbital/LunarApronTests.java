package ar.orbital;

import java.util.UUID;
import mekanism.common.registries.MekanismBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class LunarApronTests {
    @GameTest(template="empty",timeoutTicks=240)
    public static void lunarApron(GameTestHelper h){
        var level=h.getLevel().getServer().getLevel(Orbital.MOON);
        var center=new BlockPos(244,188,-68);
        var console=new BlockPos(2,2,2);
        h.setBlock(console,Orbital.block("controlador"));
        var controller=(Machine)h.getBlockEntity(console);
        var team="apron-"+UUID.randomUUID();
        controller.team=team;
        Worlds.track(level,center);
        for(int z=-10;z<=14;z+=8)level.getChunkAt(center.south(z));
        h.runAfterDelay(5,()->{
            try{
                verify(h,controller,level,center,false);
                verify(h,controller,level,center,true);
            }finally{
                level.getChunkSource().removeRegionTicket(Worlds.RV_TICKET,new ChunkPos(center),2,center);
                Book.get(level.getServer()).teams.remove(team);
            }
            h.succeed();
        });
    }
    private static void verify(GameTestHelper h,Machine controller,ServerLevel level,BlockPos o,boolean vehicle){
        var t=new CompoundTag();
        var team=controller.team;
        Book.get(level.getServer()).teams.put(team,t);
        t.putLong("site",o.south(12).asLong());
        h.assertTrue(Habitat.control(t).equals(o.offset(-1,0,-1)),"legacy console");
        var min=o.offset(-2,-2,-10);
        var max=o.offset(8,4,14);
        var bay=Habitat.buggy(o);
        var zone=new AABB(bay).inflate(3);
        for(var p:BlockPos.betweenClosed(min,max))h.assertTrue(level.isEmptyBlock(p),"test site occupied");
        try{
            var ground=Orbital.block("lunar_regolith").defaultBlockState();
            for(var p:BlockPos.betweenClosed(min.above(),max.below(5)))level.setBlock(p,ground,2);
            // Un bache justo ante la puerta y una obra en la antigua pasarela.
            level.removeBlock(o.south(7).below(),false);
            var marker=o.offset(2,0,9);
            level.setBlock(marker,Blocks.IRON_BLOCK.defaultBlockState(),2);
            var inlet=o.offset(2,0,-3);
            level.setBlock(inlet.north(),ground,2);
            level.setBlock(inlet.east(),ground,2);
            level.setBlock(bay.south(2),ground,2);
            var slots=controller.store.inventory;
            slots.setStackInSlot(0,new ItemStack(Orbital.item("m01")));
            slots.setStackInSlot(1,new ItemStack(Orbital.item("filtro")));
            if(vehicle)slots.setStackInSlot(2,new ItemStack(Orbital.item("r01")));
            var bill=Launch.manifest(controller,"luna",t);
            h.assertTrue(bill.containsKey("r01")==vehicle&&controller.store.pay(bill),"optional cargo");
            h.assertTrue(controller.store.count("r01")==0,"unpaid vehicle");
            if(vehicle){
                t.putBoolean("auto",true);
                level.setBlock(bay,Blocks.GOLD_BLOCK.defaultBlockState(),2);
                h.assertTrue(!Habitat.addLunar(level,t,"m01",team)&&!t.getBoolean("camp")&&level.isEmptyBlock(o.north(2))
                    &&level.getBlockState(bay).is(Blocks.GOLD_BLOCK)&&t.getBoolean("auto"),"non-atomic obstruction");
                level.removeBlock(bay,false);
            }
            h.assertTrue(Habitat.addLunar(level,t,"m01",team),"deployment "+t.getString("obstruction"));
            h.assertTrue(!Habitat.addLunar(level,t,"m01",team),"duplicate deployment");
            h.assertTrue(level.getBlockState(marker).is(Blocks.IRON_BLOCK),"overwrote a build");
            h.assertTrue(level.getBlockState(o.south(7).below()).is(ground.getBlock())&&level.isEmptyBlock(o.south(7)),"threshold");
            var control=Habitat.control(t.copy());
            h.assertTrue(control.equals(o.north(2))&&level.getBlockState(control).getValue(Orient.FACE)==Direction.SOUTH,"keyboard");
            var tool=level.getBlockState(o.offset(1,0,2));
            h.assertTrue(tool.is(Orbital.block("compactador"))&&tool.getValue(Orient.FACE)==Direction.WEST,"lateral tool");
            h.assertTrue(level.isEmptyBlock(bay.south(2))==vehicle,"natural launch clearance");
            h.assertTrue(Habitat.sealed(level,o)&&Airlock.sealed(level,o),"airlock seal");
            h.assertTrue(level.getBlockState(inlet).is(Orbital.block("puerto_fe"))
                &&level.isEmptyBlock(inlet.north())&&level.isEmptyBlock(inlet.east()),"covered inlet");
            var cable=MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState();
            if(vehicle){
                level.setBlock(inlet.north(),cable,3);
                h.assertTrue(!Habitat.addLunar(level,t,"nodo_lunar",team)
                    &&level.getBlockState(inlet.north()).is(cable.getBlock())&&t.getInt("modules")==1,
                    "extension severed the cable");
                level.removeBlock(inlet.north(),false);
            }
            level.setBlock(inlet.east(),cable,3);
            h.assertTrue(Habitat.addLunar(level,t,"nodo_lunar",team),"expansion");
            h.assertTrue(level.getBlockState(inlet.east()).is(cable.getBlock())
                &&level.getBlockState(inlet).is(Orbital.block("puerto_fe")),"lateral cable after expansion");
            h.assertTrue(Habitat.sealed(level,o)&&Habitat.sealed(level,o.north(7)),"adjacent seals");
            for(int y=0;y<=1;y++){
                h.assertTrue(level.getBlockState(control.north().above(y)).is(Orbital.block("orb_revestido")),"console wall");
                for(int z=1;z<=5;z++)h.assertTrue(level.isEmptyBlock(o.offset(-1,y,-z)),"obstructed annex");
            }
            int pads=0,terminals=0;
            for(var p:BlockPos.betweenClosed(min,max)){
                var s=level.getBlockState(p);
                if(s.is(Orbital.block("orb_base_rover")))pads++;
                if(s.is(Orbital.block("terminal_lunar")))terminals++;
                h.assertTrue(!s.is(Orbital.block("orb_pasarela_lunar"))&&!s.is(Orbital.block("orb_plataforma_lunar"))
                    &&!s.is(Orbital.block("orb_plataforma_aux"))&&!s.is(Orbital.block("orb_luz_ruta")),"redundant paving");
            }
            h.assertTrue(pads==(vehicle?12:0)&&terminals==1,"pads="+pads+", consoles="+terminals);
            var cars=level.getEntitiesOfClass(Craft.class,zone,e->e.team.equals(team)&&e.type().equals("r01"));
            h.assertTrue(cars.size()==(vehicle?1:0)&&!t.getBoolean("auto"),"vehicle count");
        }finally{
            for(var e:level.getEntitiesOfClass(Craft.class,zone,e->e.team.equals(team)))e.discard();
            for(var p:BlockPos.betweenClosed(min,max))if(!level.isEmptyBlock(p))level.removeBlock(p,false);
        }
    }
}
