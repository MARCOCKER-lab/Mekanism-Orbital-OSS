package ar.orbital;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import mekanism.common.registries.MekanismBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class LunarNightTests {
    private static final int SHORT=40*60*20, LONG=14*24_000;
    private static final BlockPos BASE=new BlockPos(0,70,0);

    @GameTest(template="empty")
    public static void lunarClock(GameTestHelper h){
        for(int night:new int[]{SHORT,LONG}){
            long period=2L*night;
            h.assertTrue(Moon.phase(0,-1,night)==Moon.phase(0,2047,night)
                    &&Moon.phase(Long.MAX_VALUE,2047,night)==Moon.phase(Long.MAX_VALUE%period,-1,night),
                "Dos meridianos equivalentes a ambos lados del origen difieren en un tick");
            // El huso se repite cada 2.048 bloques incluso en partidas antiguas y bases al oeste.
            for(int origin:new int[]{0,-2048,2048*3500}){
                for(long cycle:new long[]{0,period*50_000}){
                    long sunset=cycle+night;
                    h.assertTrue(Moon.phase(sunset,origin,night)==night,"Desfase del ocaso");
                    h.assertTrue(Moon.sun(sunset-1,origin,0,70,night)&&!Moon.sun(sunset,origin,0,70,night),
                        "El ocaso no coincide con el último tick de luz");
                    for(int east:new int[]{0,64,320,896,960,1024}){
                        long sunrise=sunset+(long)night*(1024-east)/1024;
                        int x=origin+east;
                        h.assertTrue(!Moon.sun(sunrise-1,x,0,70,night)&&Moon.sun(sunrise,x,0,70,night),
                            "Amanecer incorrecto en X="+x+" con noche de "+night+" ticks");
                    }
                }
            }
            h.assertTrue(!Moon.sun(0,0,400,63,night)&&Moon.sun(0,0,400,64,night),
                "El fondo en sombra de un cráter polar recibe Sol");
            h.assertTrue(Moon.dawn(night,new BlockPos(0,63,400),night)==-1,
                "Se anunció un amanecer en sombra permanente");
            h.assertTrue(Moon.dayLeft(night-1,BASE,night)==1&&Moon.dayLeft(night,BASE,night)==0
                    &&Moon.dawn(period-1,BASE,night)==1&&Moon.dawn(period,BASE,night)==period/20,
                "El visor redondeó hacia abajo el último segundo de luz o de oscuridad");
        }
        h.succeed();
    }

    private static CompoundTag camp(boolean permanent){
        var t=new CompoundTag();
        t.putLong("site",BASE.asLong());t.putBoolean("camp",true);
        t.putInt("baseO2",12_000);t.putInt("filters",14_400);t.putInt("water",6_000);
        t.putInt("baseFE",permanent?7_200_000:1_200_000);t.putInt("modules",permanent?3:1);
        if(permanent){
            t.putBoolean("permanent",true);t.putInt("banks",1);t.putBoolean("huerta",true);
            t.putInt("trays",8);t.putInt("growth",180);
        }
        return t;
    }

    private static CompoundTag reload(CompoundTag t){
        var book=new Book();
        book.teams.put("base",t);
        return Book.load(book.save(new CompoundTag()).copy()).read("base");
    }

    @GameTest(template="empty")
    public static void firstDawn(GameTestHelper h){
        var t=camp(false);
        var saved=t.copy();
        var shortNight=LunarNight.forecast(t,SHORT,SHORT,List.of());
        h.assertTrue(shortNight.dawn()==2400&&shortNight.draw()==80&&shortNight.energyLeft()==-2_640_000,
            "Balance nocturno de M-01 en una partida anterior");
        var longNight=LunarNight.forecast(t,LONG,LONG,List.of());
        h.assertTrue(longNight.dawn()==16_800&&longNight.crew()==1&&longNight.energyLeft()==-25_680_000,
            "Balance con 14 días de oscuridad");
        h.assertTrue(longNight.first()==1&&longNight.seconds()==750&&longNight.oxygenLeft()==-4800
                &&longNight.filtersLeft()==-2400,"El ensayo no anuncia el primer corte y los consumibles restantes");
        h.assertTrue(saved.equals(t),"Consultar el pronóstico alteró la reserva");
        h.assertTrue(LunarNight.forecast(t,SHORT,SHORT,List.of(BASE.east(320))).gridDawn()==1650
                &&LunarNight.forecast(t,LONG,LONG,List.of(BASE.east(320))).gridDawn()==11_550,
            "Primera luz a 320 bloques en ciclo corto y largo");
        LunarNight.command(t,LONG,"noche_tripula");
        var pair=LunarNight.forecast(t,LONG,LONG,List.of());
        h.assertTrue(pair.oxygenLeft()==-21_600&&pair.filtersLeft()==-19_200
                &&pair.energyLeft()==longNight.energyLeft(),"El consumo por tripulante no se aplicó correctamente");

        var colony=camp(true);
        var east=List.of(BASE.east(896));
        var atRisk=LunarNight.forecast(colony,LONG,LONG,east);
        h.assertTrue(atRisk.gridDawn()==2100&&atRisk.energyLeft()==-1_200_000
                &&atRisk.first()==1&&atRisk.seconds()==1800,"No detectó el déficit de cinco minutos");
        var snapshot=LunarReport.snapshot(colony,atRisk);
        String sent=snapshot.encode();
        h.assertTrue(sent.length()<=512&&snapshot.equals(LunarReport.Snapshot.decode(sent)),
            "El panel lunar perdió información del pronóstico");
        h.assertTrue(LunarReport.Snapshot.decode(sent+"|")==null
                &&LunarReport.Snapshot.decode("x"+sent)==null,"Se aceptó un parte de colonia mal formado");
        var incident=colony.copy();
        incident.putString("gridFault","Sin enlace | otro tramo\n".repeat(60));
        var warning=LunarReport.snapshot(incident,atRisk).encode();
        h.assertTrue(warning.length()<=512&&!warning.contains("\n")&&LunarReport.Snapshot.decode(warning)!=null,
            "El diagnóstico largo desbordó el mensaje de la terminal");
        var extended=LunarNight.forecast(colony,LONG,LONG,List.of(BASE.east(960)));
        h.assertTrue(extended.gridDawn()==1050&&extended.energyLeft()==3_000_000,
            "El tendido extra de 64 bloques no adelantó el suministro");
        // Activar en el día y comprobar que el reloj de la orden coincide con el ocaso.
        int night=BoosterConfig.nightTicks();
        LunarNight.command(colony,night-1200L,"noche_pausa");
        h.assertTrue(colony.getLong("nightPauseStart")==night&&colony.getLong("nightPause")==night+18_000L,
                "Las lámparas se apagaron antes del ocaso");
        LunarNight.command(colony,night-600L,"noche_pausa");
        h.assertFalse(colony.contains("nightPause")||colony.contains("nightPauseStart"),
                "La cancelación conservó la orden anterior");
        colony.putLong("nightPause",LONG+18_000L);
        var paused=LunarNight.forecast(reload(colony),LONG,LONG,east);
        h.assertTrue(paused.pause()==900&&paused.saved()==1_440_000&&paused.energyLeft()==240_000,
            "La pausa de 15 minutos no salvó el déficit tras recargar la colonia");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void nightPriority(GameTestHelper h){
        var colony=camp(true);
        colony.putLong("nightPause",LONG+18_000L);
        // Ejecutar el balance real por segundo hasta la primera luz. No cambiar el reloj del servidor.
        for(int s=0;s<2100;s++){
            if(s==450)colony=reload(colony);
            LunarNight.step(colony,LONG+20L*s,LONG,0,1,true);
            if(s==899)h.assertTrue(!colony.getBoolean("huertaLit")&&colony.getInt("baseFE")==5_040_000,
                "La huerta consumió energía durante la pausa");
            if(s==900)h.assertTrue(colony.getBoolean("huertaLit"),"La huerta no reinició sola");
        }
        h.assertTrue(colony.getInt("baseFE")==240_000,"El balance real no coincide con el pronóstico");
        LunarNight.step(colony,LONG+42_000L,LONG,200,1,true);
        h.assertTrue(colony.getInt("baseFE")==240_000,"Al amanecer del puesto se perdió o duplicó energía");

        for(int mode=1;mode<=3;mode++){
            var low=camp(true);
            int fe=switch(mode){case 1->120_000;case 2->48_000;default->12_000;};
            low.putInt("baseFE",fe);
            LunarNight.step(low,LONG,LONG,0,1,true);
            int draw=switch(mode){case 1->120;case 2->80;default->40;};
            h.assertTrue(low.getInt("nightMode")==mode&&!low.getBoolean("huertaLit")
                    &&low.getInt("baseFE")==fe-20*draw,"Prioridad nocturna incorrecta en etapa "+mode);
        }
        var empty=camp(true);
        empty.putInt("co2",500);
        LunarNight.step(empty,LONG,LONG,0,0,false);
        var after=reload(empty);
        h.assertTrue(after.getInt("nightMode")==4&&after.getInt("baseFE")==7_200_000
                &&after.getInt("co2")==500&&after.getInt("baseO2")==12_000&&!after.getBoolean("huertaLit"),
            "El servidor desatendido modificó las reservas o la producción");
        LunarNight.step(after,LONG+20L,LONG,0,1,true);
        h.assertTrue(after.getInt("nightMode")==0&&after.getBoolean("huertaLit")
                &&after.getInt("baseFE")==7_196_000,"No volvió el suministro tras reconectar al piloto");
        var shelter=camp(false);
        LunarNight.command(shelter,LONG,"noche_refugio");
        var reserve=reload(shelter);
        h.assertTrue(reserve.getInt("baseFE")==960_000&&reserve.getInt("baseO2")==11_700
                &&reserve.getInt("filters")==14_100&&LunarNight.refugeSeconds(reserve,2)==150,
            "El refugio no apartó reservas para dos personas");
        LunarNight.command(reserve,LONG,"noche_refugio");
        h.assertTrue(shelter.equals(reserve),"Se volvió a cobrar el refugio al repetir la orden");
        h.assertTrue(LunarNight.breathe(reserve,LONG),"Falta aire para el primer pasajero");
        reserve=reload(reserve);
        h.assertTrue(LunarNight.breathe(reserve,LONG+1L)&&reserve.getInt("refugeFE")==239_200
                &&reserve.getInt("refugeO2")==298&&reserve.getInt("refugeFilter")==298,
            "Dos ocupantes deben compartir la calefacción y gastar aire por separado");
        h.assertTrue(LunarNight.breathe(reserve,LONG+20L)&&reserve.getInt("refugeFE")==238_400,
            "El refugio omitió el pago del segundo siguiente");
        reserve.putInt("baseFE",0);
        h.assertTrue(LunarNight.habitable(reserve,LONG+21L,true)&&!LunarNight.habitable(reserve,LONG+21L,false),
            "La reserva de emergencia se extendió fuera del núcleo");
        var recovery=camp(true);
        recovery.putInt("baseO2",0);recovery.putInt("co2",1);
        LunarNight.step(recovery,LONG,LONG,0,1,true);
        h.assertTrue(recovery.getBoolean("huertaLit")&&recovery.getInt("baseO2")==1&&recovery.getInt("co2")==0,
            "La huerta apagada en emergencia impidió recuperar el aire");
        recovery.putInt("baseFE",0);
        LunarNight.step(recovery,LONG+20L,LONG,200,1,true);
        h.assertTrue(recovery.getInt("baseFE")==0&&LunarNight.habitable(recovery,LONG+39L,false)
                &&!LunarNight.habitable(recovery,LONG+41L,false),
            "Sin batería, el suministro directo debe sostener la presión solo durante el segundo pagado");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void lunarTransmission(GameTestHelper h){
        var level=h.getLevel().getServer().getLevel(Orbital.MOON);
        var t=camp(true);
        String team="grid-"+UUID.randomUUID();
        var root=new BlockPos(0,236,72);
        var panel=root.east(32);
        var gap=root.below().east(16);
        var shade=panel.east().above();
        var cable=MekanismBlocks.BASIC_UNIVERSAL_CABLE.getBlock().defaultBlockState();
        t.putLong("site",root.south(12).asLong());
        var footprint=new ArrayList<>(List.of(root,panel,shade));
        for(Direction d:Direction.Plane.HORIZONTAL)footprint.add(panel.relative(d));
        for(int x=0;x<=32;x++)footprint.add(root.below().east(x));
        for(var p:footprint){
            level.getChunkAt(p);
            h.assertTrue(level.isEmptyBlock(p),"Zona de prueba ocupada en "+p.toShortString());
        }
        try{
            Habitat.place(level,root,"banco_energia",team);
            Habitat.place(level,panel,"banco_energia",team);
            for(Direction d:Direction.Plane.HORIZONTAL)Habitat.place(level,panel.relative(d),"ala_solar",team);
            for(int x=0;x<=32;x++)level.setBlock(root.below().east(x),cable,3);

            int night=BoosterConfig.nightTicks();
            long light=2L*night-night/32;
            var intake=(Machine)level.getBlockEntity(root);
            intake.store.fe=1250;
            h.assertTrue(LunarGrid.tick(level,t,team,light-20)==0&&t.getInt("gridNext")==1,
                "Pronóstico del captador un segundo antes del amanecer");
            h.assertTrue(intake.store.fe==0&&t.getInt("baseFE")==7_201_250,
                "No ingresó la energía real del banco");
            h.assertTrue(LunarGrid.tick(level,t,team,light)==200&&LunarGrid.online(t).equals(List.of(panel)),
                "El banco oriental no encendió el tendido con la base a oscuras");
            h.assertTrue(t.getInt("baseFE")==7_201_250,"El escaneo duplicó energía antes del balance de colonia");
            var restored=reload(t);
            h.assertTrue(LunarGrid.feed(restored,light)==200,"Se perdió la red tras guardar y cargar la base");
            var healthy=LunarNight.forecast(restored,light,night,LunarGrid.online(restored));
            level.removeBlock(gap,false);
            h.assertTrue(LunarGrid.tick(level,restored,team,light+20)==0&&LunarGrid.online(restored).isEmpty(),
                "Un cable interrumpido siguió transfiriendo energía");
            var cut=LunarNight.forecast(restored,light,night,LunarGrid.online(restored));
            h.assertTrue(cut.energyLeft()<healthy.energyLeft()&&cut.gridDawn()==-1,
                "El pronóstico no cambió al cortar el tendido");
            level.setBlock(gap,cable,3);
            h.assertTrue(LunarGrid.tick(level,restored,team,light+40)==200,"No reanudó el suministro tras reparar el cable");
            level.setBlock(shade,Blocks.STONE.defaultBlockState(),3);
            h.assertTrue(LunarGrid.tick(level,restored,team,light+60)==0,"El captador trabajó bajo un techo opaco");
            level.removeBlock(shade,false);
            var bank=(Machine)level.getBlockEntity(panel);
            SideConfig.configure(bank,"side/3/0/0");
            h.assertTrue(LunarGrid.tick(level,restored,team,light+80)==0,"Siguió alimentando con el puerto cerrado");
            SideConfig.configure(bank,"side/reset");
            bank.team=team+"-otro";
            h.assertTrue(LunarGrid.tick(level,restored,team,light+100)==0,"Se usó el captador de otro equipo");
            bank.team=team;
            h.assertTrue(LunarGrid.tick(level,restored,team,light+120)==200,
                "La red no se restableció o duplicó la energía");
        }finally{
            for(int i=footprint.size()-1;i>=0;i--)level.removeBlock(footprint.get(i),false);
            Book.get(level.getServer()).teams.remove(team);
        }
        h.succeed();
    }
}
