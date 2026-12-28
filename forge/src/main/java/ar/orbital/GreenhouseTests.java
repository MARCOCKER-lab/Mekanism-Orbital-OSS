package ar.orbital;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class GreenhouseTests {
    @GameTest(template="empty")
    public static void growthLamps(GameTestHelper h){
        var level=h.getLevel().getServer().getLevel(Orbital.MOON);
        var book=Book.get(level.getServer());
        for(boolean lateral:new boolean[]{false,true}){
            var team="growth-"+UUID.randomUUID();
            var base=new BlockPos(0,228,lateral?164:184);
            var farm=base.north(lateral?7:14);
            var controller=farm.offset(-1,0,-1);
            var trays=new ArrayList<BlockPos>();
            for(int x:new int[]{-1,1})for(int z:new int[]{-2,0,1,2})
                trays.add(lateral&&x==-1&&z==2?farm.offset(1,0,-1):farm.offset(x,0,z));
            var footprint=new ArrayList<>(trays);
            footprint.add(controller);
            for(var p:footprint){
                level.getChunkAt(p);
                h.assertTrue(level.isEmptyBlock(p),"Volumen de prueba ocupado en "+p);
            }
            try{
                var t=new CompoundTag();
                t.putLong("site",base.south(12).asLong());
                t.putBoolean("frontControl",lateral);
                t.putBoolean("permanent",true);t.putBoolean("camp",true);t.putInt("modules",lateral?2:3);
                t.putBoolean("huerta",true);t.putInt("trays",8);t.putInt("water",6000);t.putInt("growth",180);
                t.putInt("baseO2",12000);t.putInt("filters",14400);t.putInt("baseFE",304000);
                book.teams.put(team,t);
                Habitat.place(level,controller,"cultivos",team);
                var m=(Machine)level.getBlockEntity(controller);
                for(var tray:trays)Habitat.place(level,tray,"cultivo",team);
                int night=lateral?336000:48000;
                long start=2L*night-2400;
                for(int second=0;second<=126;second++){
                    int supply=second<55?0:200;
                    long now=start+20L*second;
                    LunarNight.step(t,now,night,supply,1,true);
                    if(second==0){
                        var f=LunarNight.forecast(t,now,night,List.of());
                        h.assertTrue(f.seconds()==75&&f.dawn()==120&&f.energyLeft()==-180000,
                            "El pronóstico del primer amanecer cambió");
                    }else if(second==45){
                        h.assertTrue(t.getInt("nightMode")==1,"No entró en ahorro");
                        t=Book.load(book.save(new CompoundTag()).copy()).read(team);
                        book.teams.put(team,t);
                    }else if(second==55){
                        var f=LunarNight.forecast(t,now,night,List.of(base.east(64)));
                        h.assertTrue(f.first()==0&&f.energyLeft()>0,"El puesto al este no evitó el corte");
                    }else if(second!=126)continue;
                    int stock=t.getInt("baseFE");
                    WorkshopEffects.facility(m,now);
                    for(var p:trays){
                        var before=level.getBlockState(p);
                        // Sin tickets ni jugadores en esta dimensión, ejecutar la misma
                        // devolución de llamada que dispara la animación en el servidor.
                        before.getBlock().tick(before,level,p,level.random);
                        var after=level.getBlockState(p);
                        boolean expected=second!=45;
                        h.assertTrue(after.getValue(BlockStateProperties.LIT)==expected&&
                            after.getLightEmission(level,p)==(expected?15:0),"Iluminación incorrecta en "+p);
                        h.assertTrue(after.getValue(Orient.FACE)==before.getValue(Orient.FACE),"La bandeja giró");
                    }
                    h.assertTrue(t.getInt("baseFE")==stock,"Cobro doble de energía");
                }
                level.removeBlock(controller,false);
                for(var tray:trays)
                    h.assertTrue(!level.getBlockState(tray).getValue(BlockStateProperties.LIT),"La lámpara quedó sin control");
            }finally{
                for(var p:footprint)level.removeBlock(p,false);
                book.teams.remove(team);
            }
        }
        h.succeed();
    }
}
