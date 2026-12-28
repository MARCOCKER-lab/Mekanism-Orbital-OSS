package ar.orbital;

import java.util.UUID;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.util.UnitDisplayUtils.EnergyUnit;
import mekanism.generators.common.registries.GeneratorsBlocks;
import mekanism.generators.common.tile.TileEntitySolarGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class LunarPortTests {
    /** El generador básico de Mekanism entrega por la cara inferior. */
    static BlockPos connect(ServerLevel moon,BlockPos port,Direction face){
        wire(moon,port,face);
        var solar=port.relative(face,3).above();
        moon.setBlock(solar,GeneratorsBlocks.SOLAR_GENERATOR.getBlock().defaultBlockState(),3);
        return solar;
    }
    private static void wire(ServerLevel moon,BlockPos port,Direction face){
        var cable=MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState();
        for(int i=1;i<=3;i++)moon.setBlock(port.relative(face,i),cable,3);
    }
    private static final BlockPos CORE=new BlockPos(344,190,-104);
    private static final BlockPos PORT=CORE.north(3).east(2);
    private static final BlockPos PANEL=PORT.east(3).above();
    private static final BlockPos GAP=PORT.east(2);
    private static final int START=600_000,PULSE=8;

    @GameTest(template="empty",timeoutTicks=100)
    public static void lunarPort(GameTestHelper h){
        ServerLevel moon=h.getLevel().getServer().getLevel(Orbital.MOON);
        var team="port-"+UUID.randomUUID();
        var book=Book.get(moon.getServer());
        var t=book.read(team);
        var min=CORE.offset(-3,-1,-10);
        var max=CORE.offset(5,4,7);
        Worlds.track(moon,CORE);
        moon.getChunkAt(min);
        moon.getChunkAt(max);
        for(var p:BlockPos.betweenClosed(min,max))h.assertTrue(moon.isEmptyBlock(p),"Lunar FE test site occupied");
        // Apoyar los dos módulos sin prolongar sus ocho pilotes fuera del área de prueba.
        var feet=new java.util.ArrayList<BlockPos>();
        for(int x:new int[]{-2,2})for(int z:new int[]{-9,-5,-2,2}){
            var p=CORE.offset(x,-2,z);
            if(moon.isEmptyBlock(p))feet.add(p);
        }
        Runnable clean=()->{
            for(var p:BlockPos.betweenClosed(min,max))if(!moon.isEmptyBlock(p))moon.removeBlock(p,false);
            for(var p:feet)moon.removeBlock(p,false);
            moon.getChunkSource().removeRegionTicket(Worlds.RV_TICKET,new ChunkPos(CORE),2,CORE);
            book.teams.remove(team);
        };
        // Los GameTests no tienen tripulación. La colonia vuelve a hibernar cada 20 ticks.
        // Mantener despierta solo la instalación aislada, sin adelantar el reloj de otras pruebas.
        for(int i=6;i<56;i++)h.runAtTickTime(i,()->t.putInt("nightMode",0));
        var test=new Stage(h,t,clean);
        test.at(5,()->{
            t.putLong("site",CORE.south(12).asLong());
            var soil=Orbital.block("lunar_regolith").defaultBlockState();
            for(var p:feet)moon.setBlock(p,soil,2);
            for(var p:BlockPos.betweenClosed(min,max.below(5)))moon.setBlock(p,soil,2);
            h.assertTrue(Habitat.addLunar(moon,t,"m01",team),"M-01 · "+t.getString("obstruction"));
            verifyPort(h,moon,t);
            // Con sombra, un pulso de carga en el generador real mide la transferencia
            // sin depender de la hora, del multiplicador solar ni de la luz de otro test.
            moon.setBlock(PANEL.above(),Blocks.STONE.defaultBlockState(),3);
            // Dejar que el motor de luz procese la cubierta antes de colocar el generador.
        });
        test.at(10,()->moon.setBlock(PANEL,GeneratorsBlocks.SOLAR_GENERATOR.getBlock().defaultBlockState(),3));
        test.at(16,()->{
            var solar=(TileEntitySolarGenerator)moon.getBlockEntity(PANEL);
            h.assertTrue(!solar.canSeeSun()&&t.getInt("baseFE")==START,"Red sin cable o sombra incorrecta");
            // La carga inicial del generador aislado no integra el pulso medido.
            var cell=solar.getEnergyContainer();
            System.out.println("ORBITAL PORT · isolated solar charge (J) "+cell.getEnergy());
            cell.setEnergy(mekanism.api.math.FloatingLong.ZERO);
            wire(moon,PORT,Direction.EAST);
        });
        test.at(22,()->{
            h.assertTrue(t.getInt("baseFE")==START,"Energía no solicitada antes del pulso");
            pulse(h,moon);
        });
        test.at(32,()->{
            h.assertTrue(t.getInt("baseFE")==START+PULSE,"La red solar no entregó el pulso exacto: "+t.getInt("baseFE"));
            moon.removeBlock(GAP,false);
        });
        test.at(36,()->pulse(h,moon));
        test.at(44,()->{
            h.assertTrue(t.getInt("baseFE")==START+PULSE,"Se recibió energía a través de un tendido cortado");
            moon.setBlock(GAP,MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState(),3);
        });
        h.runAtTickTime(56,()->{
            try{
                t.putInt("nightMode",0);
                h.assertTrue(t.getInt("baseFE")==START+2*PULSE,"Reposición del cable o cargo duplicado: "+t.getInt("baseFE"));
                var port=(Machine)moon.getBlockEntity(PORT);
                var control=(Machine)moon.getBlockEntity(Habitat.control(t));
                h.assertTrue(port.store.fe==0&&control.store.fe==0,"Se duplicó el pulso en un almacén local");
                var saved=Book.load(book.save(new CompoundTag()).copy()).read(team);
                h.assertTrue(saved.getInt("baseFE")==START+2*PULSE,"Reserva perdida tras recargar NBT");
                h.assertTrue(Habitat.addLunar(moon,t,"nodo_lunar",team),"La ampliación tapó la salida este");
                h.assertTrue(Habitat.sealed(moon,CORE)&&Habitat.sealed(moon,CORE.north(7)),"La ampliación perdió presión");
                h.assertTrue(moon.getBlockState(GAP).is(MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock())
                        &&feed(port,Direction.EAST,1)==1&&t.getInt("baseFE")==START+2*PULSE+1,
                    "El enlace por el este no sobrevivió a la ampliación");
                verifyOlderCamps(h,moon,t,team);
            }finally{clean.run();}
            h.succeed();
        });
    }

    private record Stage(GameTestHelper h,CompoundTag t,Runnable clean) {
        void at(int tick,Runnable step){
            h.runAtTickTime(tick,()->{
                t.putInt("nightMode",0);
                try{step.run();}catch(RuntimeException|Error failure){clean.run();throw failure;}
            });
        }
    }

    private static void verifyOlderCamps(GameTestHelper h,ServerLevel moon,CompoundTag t,String team){
        // La terminal centrada anterior tenía un montante en lugar de un puerto.
        moon.removeBlock(PORT.east(),false);
        Habitat.place(moon,PORT,"orb_montante",team);
        Habitat.place(moon,PORT.east(),"puerto_fe",team);
        var side=(Machine)moon.getBlockEntity(PORT.east());
        h.assertTrue(feed(side,Direction.EAST,4)==4&&Habitat.sealed(moon,CORE),"Adaptador exterior este");
        // En el primer modelo de M-01 el teclado estaba junto a la pared del oeste.
        t.remove("frontControl");
        var old=Habitat.control(t);
        Habitat.place(moon,old,"terminal_lunar",team);
        Habitat.place(moon,old.west(2),"puerto_fe",team);
        var west=(Machine)moon.getBlockEntity(old.west(2));
        h.assertTrue(feed(west,Direction.WEST,5)==5&&feed(west,Direction.EAST,5)==0
                &&feed(side,Direction.EAST,4)==0&&t.getInt("baseFE")==START+2*PULSE+10&&Habitat.sealed(moon,CORE),
            "Puerto oeste · partida con terminal antigua");
    }

    private static void pulse(GameTestHelper h,ServerLevel moon){
        var solar=(TileEntitySolarGenerator)moon.getBlockEntity(PANEL);
        var energy=solar.getEnergyContainer();
        h.assertTrue(!solar.canSeeSun()&&energy.getEnergy().isZero(),"Pulso contaminado por luz o carga previa");
        energy.setEnergy(EnergyUnit.FORGE_ENERGY.convertFrom(PULSE));
    }
    private static int feed(Machine port,Direction dir,int amount){
        return port.getCapability(ForgeCapabilities.ENERGY,dir).resolve().map(fe->fe.receiveEnergy(amount,false)).orElse(0);
    }
    private static void verifyPort(GameTestHelper h,ServerLevel moon,CompoundTag t){
        h.assertTrue(Habitat.sealed(moon,CORE)&&Airlock.sealed(moon,CORE),"El puerto dejó un agujero en la pared");
        h.assertTrue(moon.getBlockState(PORT).is(Orbital.block("puerto_fe")),"Falta el puerto trasero FE");
        var port=(Machine)moon.getBlockEntity(PORT);
        var control=(Machine)moon.getBlockEntity(Habitat.control(t));
        int max=LunarNight.capacity(t);
        var face=Direction.NORTH;
        var fe=port.getCapability(ForgeCapabilities.ENERGY,face).orElseThrow(IllegalStateException::new);
        h.assertTrue(fe.canReceive()&&!fe.canExtract()&&fe.extractEnergy(20,false)==0&&fe.getMaxEnergyStored()==max,
            "El puerto debe aceptar FE sin permitir sacar energía de la colonia");
        h.assertTrue(t.getInt("baseFE")==max&&fe.receiveEnergy(20,false)==0,"M-01 aceptó FE por encima de su capacidad");
        t.putInt("baseFE",max-17);
        h.assertTrue(fe.receiveEnergy(800,true)==17&&t.getInt("baseFE")==max-17,"La simulación alteró la reserva");
        h.assertTrue(fe.receiveEnergy(Integer.MAX_VALUE,false)==17&&t.getInt("baseFE")==max,"Se sobrecargó la batería");
        t.putInt("baseFE",START);
        h.assertTrue(port.getCapability(Capabilities.STRICT_ENERGY,Direction.EAST).isPresent(),"Sin capacidad de cable universal");
        for(var side:Direction.values())if(side!=face&&side!=Direction.EAST)
            h.assertTrue(feed(port,side,1)==0,"FE por lado interior "+side);
        port.toggleSide(face);
        h.assertTrue(feed(port,face,10)==0,"Cara aislada");
        port.toggleSide(face);
        control.toggleSide(face);
        h.assertTrue(feed(port,Direction.EAST,10)==0,"Aislamiento desde control de colonia");
        control.toggleSide(face);
        t.putInt("nightMode",4);
        h.assertTrue(feed(port,face,10)==0&&t.getInt("baseFE")==START,"Se cargó una colonia hibernando");
        t.putInt("nightMode",0);
        var line=PORT.north();
        moon.setBlock(line,MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState(),3);
        h.assertTrue(!Habitat.addLunar(moon,t,"nodo_lunar",control.team)
                &&moon.getBlockState(line).is(MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock()),"El nodo borró un tendido del jugador");
        moon.removeBlock(line,false);
    }
}
