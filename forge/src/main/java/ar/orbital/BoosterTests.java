package ar.orbital;

import com.mojang.authlib.GameProfile;
import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class BoosterTests {
    @GameTest(template="empty")
    public static void boosterRecovery(GameTestHelper h) {
        // El reloj del mundo no se mueve durante los ticks acelerados del taller.
        // No multiplicar por miles el escaneo periódico de la torre.
        h.runAfterDelay(h.getLevel().getGameTime()%10==9 ? 2 : 1, () -> exercise(h));
    }

    private static void exercise(GameTestHelper h) {
        var world=h.getLevel();
        // La torre se arma en altura. El actor del ensayo de despeje queda en el
        // sector activo de la plantilla, a medio bloque del límite configurado.
        var axis=h.absolutePos(new BlockPos(2,0,2)).atY(210).west(BoosterConfig.clearance());
        var placed=new ArrayList<BlockPos>();
        var team="booster-"+UUID.randomUUID();
        var book=Book.get(world.getServer());
        int cursor=book.next;
        try {
            for (var group : List.of("base","radio","portico","torre")) {
                Frames.shapes.get(group).forEach((offset,id) -> {
                    var at=axis.offset(offset);
                    world.getChunkAt(at);
                    h.assertTrue(world.isEmptyBlock(at),"Obra de prueba ocupada en "+at);
                    if (!id.equals("aire")) {
                        Frames.place(world,at,group,offset,id,team);
                        placed.add(at);
                    }
                });
            }
            var m=(Machine)world.getBlockEntity(axis.south(7));
            m.store.fe=Stores.ENERGY;
            ((Machine)world.getBlockEntity(axis.south(6).above())).store.fe=1_000_000;
            ((Machine)world.getBlockEntity(axis.offset(9,1,6))).store.fe=1_000_000;
            ok(h,Frequencies.sync(m,null,47));
            Launch.reserve(m,"pesada");
            m.recipe=m.vehicle="pesada";
            m.state.putUUID("vehicle",UUID.randomUUID());
            reload(m);
            h.assertTrue(!BoosterRecovery.mk2(m)&&!BoosterRecovery.kit(m)&&!BoosterRecovery.unlocked(m),
                "Una partida anterior recibió mejoras gratuitas");
            var legacy=m.saveWithoutMetadata().copy();
            ignite(h,m,96_000);
            discarded(h,m);
            h.assertFalse(BoosterRecovery.unlocked(m),"Una misión sin tripulación desbloqueó la recuperación");
            m.load(legacy);

            String tower="torre_mk2",kit="kit_retorno";
            var cost=BoosterShop.installCost(tower);
            feed(h,m,cost);
            h.assertTrue(!BoosterShop.install(m,null,tower).isEmpty()&&m.store.missing(cost).isEmpty(),
                "La torre cobró materiales antes del primer alunizaje");
            touchdown(h,m);
            h.assertFalse(BoosterShop.installCheck(m,kit).isEmpty(),"El kit no exige la Torre Mk2");
            ok(h,BoosterShop.install(m,null,tower));
            h.assertTrue(BoosterRecovery.mk2(m)&&cost.keySet().stream().allMatch(k->m.store.count(k)==0),
                "Costo incorrecto al mejorar la torre");
            var towerOnly=m.saveWithoutMetadata().copy();
            ignite(h,m,96_000);
            discarded(h,m);
            m.load(towerOnly);

            h.assertFalse(BoosterShop.install(m,null,kit).isEmpty(),"Kit instalado sin fabricarlo");
            var stack=makeKit(h);
            h.assertTrue(m.store.io.insertItem(0,stack,false).isEmpty(),"No se pudo cargar el kit");
            ok(h,BoosterShop.install(m,null,kit));
            reload(m);
            h.assertTrue(BoosterRecovery.mk2(m)&&BoosterRecovery.kit(m)&&m.store.count(kit)==0
                &&!BoosterShop.installCheck(m,kit).isEmpty(),"Instalación o persistencia del kit");

            int fuel=96_000+960*BoosterConfig.fuelPercent();
            var ready=m.saveWithoutMetadata().copy();
            ignite(h,m,fuel);
            crewClock(h,m);
            advance(h,m,1139,BoosterRecovery.Phase.ASCENT);
            advance(h,m,1140,BoosterRecovery.Phase.BOOSTBACK);
            advance(h,m,1319,BoosterRecovery.Phase.BOOSTBACK);
            advance(h,m,1320,BoosterRecovery.Phase.LANDING);
            var approach=m.saveWithoutMetadata().copy();
            var flightData=Book.data(m).copy();
            for (Failure fault : Failure.values()) {
                m.load(approach.copy());
                book.teams.put(team,flightData.copy());
                miss(h,m,fault);
            }
            m.load(approach);
            book.teams.put(team,flightData);
            // En la ruta tripulada la plataforma espera a la Starship, pero
            // Super Heavy debe completar su propio descenso y liberar la torre.
            m.state.remove("remoteDesk");
            flightData.putLong("directHome",m.getBlockPos().asLong());
            flightData.putUUID("directLaunch",m.state.getUUID("launch"));
            DirectFlight.hold(m);
            reuse(h,m,1,true);
            // Cambiar únicamente los contadores previos. Cada umbral se cruza en una captura real.
            for (int flight : List.of(BoosterConfig.sparesEvery(),BoosterConfig.life())) {
                m.load(ready.copy());
                m.state.putInt("a",flight-1);
                m.state.putInt("boosterWear",(flight-1)%BoosterConfig.life());
                ignite(h,m,fuel);
                reuse(h,m,flight,false);
            }
        } finally {
            for (int i=placed.size()-1;i>=0;i--) world.removeBlock(placed.get(i),false);
            book.teams.remove(team);
            book.next=cursor;
            book.setDirty();
        }
        h.succeed();
    }

    private static void ok(GameTestHelper h,String error) {
        h.assertTrue(error.isEmpty(),error);
    }

    private static void feed(GameTestHelper h,Machine m,Map<String,Integer> parts) {
        parts.forEach((id,n) -> {
            var stack=new ItemStack(Orbital.item(id),n);
            for (int i=0;i<27&&!stack.isEmpty();i++) stack=m.store.io.insertItem(i,stack,false);
            h.assertTrue(stack.isEmpty(),"No entra "+id);
        });
    }

    // Ejercitar el formato persistente real, incluida la copia de los inventarios.
    private static void reload(Machine m) {
        try {
            var bytes=new ByteArrayOutputStream();
            NbtIo.write(m.saveWithoutMetadata(),new DataOutputStream(bytes));
            var restored=new Machine(m.getBlockPos(),m.getBlockState());
            restored.load(NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))));
            m.load(restored.saveWithoutMetadata().copy());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ItemStack makeKit(GameTestHelper h) {
        var job=Plans.get("banco","kit_retorno");
        h.assertTrue(job!=null&&job.frame()&&job.needs().containsKey("motor")&&job.needs().containsKey("superficie"),
            "El kit requiere banco con bastidor, motores y superficies");
        var pos=new BlockPos(3,2,3);
        h.setBlock(pos,Orbital.block("banco"));
        var m=(Machine)h.getBlockEntity(pos);
        m.store.fe=job.cost()*job.ticks();
        feed(h,m,job.needs());
        h.assertFalse(m.begin(job,null).isEmpty(),"Se fabricó el kit sin bastidor");
        Frames.shapes.get("banco").forEach((offset,id) ->
            h.setBlock(pos.offset(Frames.offset(m,"banco",offset)),Orbital.block(id)));
        ok(h,m.begin(job,null));
        for (int i=0;i<job.ticks();i++) Machine.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
        var stack=m.store.io.extractItem(27,64,false);
        h.assertTrue(stack.is(Orbital.item(job.id()))&&stack.getCount()==1&&m.store.fe==0,"Fabricación incompleta del kit");
        return stack;
    }

    private static void touchdown(GameTestHelper h,Machine m) {
        var moon=h.getLevel().getServer().getLevel(Orbital.MOON);
        var data=Book.data(m);
        var site=LunarSite.choose(moon,data);
        h.assertTrue(site!=null,"Sin lugar para ensayar el primer alunizaje");
        try {
            h.assertTrue(DirectFlight.landed(moon,data,m.team,site)&&data.getBoolean("crewMoon")&&BoosterRecovery.unlocked(m),
                "El alunizaje tripulado no habilitó la Torre Mk2");
        } finally {
            var console=site.south(7);
            if (moon.getBlockEntity(console) instanceof Machine terminal&&m.team.equals(terminal.team))
                moon.removeBlock(console,false);
            data.remove("directLanded");
            data.remove("landed");
        }
    }

    private static void ignite(GameTestHelper h,Machine m,int fuel) {
        var data=Book.data(m);
        feed(h,m,Launch.manifest("luna",data));
        m.store.gas[0]=6000;
        m.store.fluid[0]=4000;
        m.store.fluid[1]=m.store.fluid[2]=fuel;
        h.assertTrue(Launch.fuelMB(m,"luna")==fuel,"Reserva de retorno incorrecta");
        ok(h,Launch.check(m,null,"luna"));
        for (int i : new int[]{1,2}) {
            m.store.fluid[i]--;
            h.assertFalse(Launch.check(m,null,"luna").isEmpty(),"Despegue con reserva insuficiente en tanque "+i);
            m.store.fluid[i]++;
        }
        m.mission="luna";
        m.countdown=1;
        m.state.putUUID("launch",UUID.randomUUID());
        LaunchTickets.open(m,Frequencies.peer(m,1));
        Launch.tick(m);
        h.assertTrue(m.flight==1&&m.store.fluid[1]==0&&m.store.fluid[2]==0&&m.store.gas[0]==0,
            "Descuento de combustible al encender · "+m.status);
        // El ensayo no genera una base lunar distinta para cada variante de la captura.
        m.state.putBoolean("delivered",true);
        m.store.fe=Stores.ENERGY;
    }

    private static void advance(GameTestHelper h,Machine m,int tick,BoosterRecovery.Phase expected) {
        int remaining=tick-BoosterRecovery.ticks(m);
        for (int i=0;i<remaining;i++) Launch.tick(m);
        reload(m);
        h.assertTrue(BoosterRecovery.phase(m)==expected&&BoosterRecovery.ticks(m)==tick,
            "Tras cargar en T+"+tick+" se esperaba "+expected+" y se obtuvo "+BoosterRecovery.phase(m));
    }

    private static void crewClock(GameTestHelper h,Machine m) {
        var world=h.getLevel();
        var pad=m.saveWithoutMetadata().copy();
        var team=Book.data(m);
        var saved=team.copy();
        // Los jugadores simulados no figuran en PlayerList. Preparar los mismos
        // identificadores que DirectFlight.ignite y utilizar el embarque de Craft.
        var pos=h.absolutePos(new BlockPos(2,4,2));
        var pilot=new FakePlayer(world,new GameProfile(UUID.randomUUID(),"BoosterPilot"));
        pilot.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        world.addNewPlayer(pilot);
        Craft ship=null;
        try {
            m.state.remove("remoteDesk");
            team.putUUID("directLaunch",m.state.getUUID("launch"));
            team.putLong("directHome",m.getBlockPos().asLong());
            team.putLong("directAxis",Frames.axis(m).asLong());
            Craft.depart(pilot,m.team,"luna_down",pos,team);
            ship=(Craft)pilot.getVehicle();
            h.assertTrue(ship!=null&&DirectFlight.outbound(world,team,m.team)==ship,"La torre no reconoce la cabina");
            ship.advance();
            Launch.tick(m);
            Launch.tick(m);
            h.assertTrue(BoosterRecovery.ticks(m)==1,"La torre se adelantó al piloto");
            for (int clock : new int[]{1,StarshipFlight.SPLIT-1}) {
                if (clock>1) {
                    // El viaje entre dimensiones lo comprueba MultiplayerTests.
                    // Adelantar sólo el reloj de la cabina hasta el último tick acoplado.
                    ship.age=clock;
                    DirectFlight.hold(m);
                    advance(h,m,clock,BoosterRecovery.Phase.ASCENT);
                }
                CrewReconnect.logout(new PlayerEvent.PlayerLoggedOutEvent(pilot));
                int flight=m.flight;
                for (int i=0;i<20;i++) { ship.advance(); Launch.tick(m); }
                h.assertTrue(!ship.isVehicle()&&m.flight==flight&&ship.age==clock&&BoosterRecovery.ticks(m)==clock,
                    "La desconexión del último pasajero no detuvo ambas etapas en T+"+clock);
                Craft.recover(pilot);
                h.assertTrue(pilot.getVehicle()==ship,"No se recuperó la cabina del piloto");
            }
            ship.age=StarshipFlight.SPLIT;
            Launch.tick(m);
            CrewReconnect.logout(new PlayerEvent.PlayerLoggedOutEvent(pilot));
            Launch.tick(m);
            h.assertTrue(BoosterRecovery.phase(m)==BoosterRecovery.Phase.BOOSTBACK
                &&BoosterRecovery.ticks(m)==StarshipFlight.SPLIT+1,"Se congeló el retorno de la etapa ya separada");
        } finally {
            if (ship!=null) ship.discard();
            world.removePlayerImmediately(pilot,Entity.RemovalReason.DISCARDED);
            m.load(pad);
            Book.get(world.getServer()).teams.put(m.team,saved);
        }
    }

    private enum Failure { SIGNAL, POWER, OBSTRUCTION, PLAYER }

    private static void miss(GameTestHelper h,Machine m,Failure fault) {
        var world=h.getLevel();
        var axis=Frames.axis(m);
        var dish=Frequencies.peer(m,2);
        int channel=dish.state.getInt("frequency");
        FakePlayer player=null;
        h.assertTrue(world.isEmptyBlock(axis.above(10)),"Obstrucción previa a la prueba");
        try {
            switch (fault) {
                case SIGNAL -> dish.state.putInt("frequency",channel+1);
                case POWER -> m.store.fe=BoosterConfig.captureFE()-1;
                case OBSTRUCTION -> world.setBlockAndUpdate(axis.above(10),Blocks.STONE.defaultBlockState());
                case PLAYER -> {
                    player=new FakePlayer(world,new GameProfile(UUID.randomUUID(),"BoosterCrew"));
                    player.moveTo(axis.getX()+BoosterConfig.clearance(),axis.getY()+1,axis.getZ()+.5,0,0);
                    world.getChunkAt(player.blockPosition());
                    world.addNewPlayer(player);
                }
            }
            int fe=m.store.fe;
            advance(h,m,1720,BoosterRecovery.Phase.LOST);
            h.assertTrue(!BoosterRecovery.failure(m).isBlank()&&m.store.fe==fe
                &&!BoosterRecovery.kit(m)&&BoosterRecovery.mk2(m),"Pérdida sin diagnóstico o cobro indebido · "+fault);
        } finally {
            dish.state.putInt("frequency",channel);
            if (fault==Failure.OBSTRUCTION) world.removeBlock(axis.above(10),false);
            if (player!=null) world.removePlayerImmediately(player,Entity.RemovalReason.DISCARDED);
        }
        discarded(h,m);
    }

    private static void discarded(GameTestHelper h,Machine m) {
        var upper=m.state.getUUID("bID");
        m.flight=3000;
        Launch.tick(m);
        var fresh=Plans.get("controlador","reposicion_a");
        h.assertTrue(m.state.getBoolean("soloB")&&!m.state.getBoolean("pair")&&!m.state.hasUUID("aID")
            &&upper.equals(m.state.getUUID("bID"))&&fresh.needs().values().stream().mapToInt(i->i).sum()==140
            &&fresh.needs().get("motor")==33,
            "Descartar Super Heavy debe conservar la nave superior y exigir 140 piezas, incluidos 33 motores");
        m.store.fe=Stores.ENERGY;
        for (int i=m.service;i>0;i--) Launch.maintain(m);
        h.assertFalse(Launch.prepare(m,"reapilar").isEmpty(),"Se permitió reapilar una etapa perdida");
        h.assertFalse(m.begin(fresh,null).isEmpty(),"Reposición gratuita de una etapa perdida");
        var incomplete=new LinkedHashMap<>(fresh.needs());
        incomplete.put("motor",32);
        feed(h,m,incomplete);
        h.assertTrue(!m.begin(fresh,null).isEmpty()&&m.work==0&&!m.state.hasUUID("aID")
            &&m.store.missing(incomplete).isEmpty(),"32 motores no alcanzan y no deben consumirse");
        feed(h,m,Map.of("motor",1));
        ok(h,m.begin(fresh,null));
        reload(m);
        h.assertTrue(m.work==20_400&&m.state.hasUUID("aID")&&upper.equals(m.state.getUUID("bID"))
            &&m.store.count("motor")==0&&BoosterShop.job(m,fresh).needs().get("motor")==33,
            "Reposición normal alterada");
        // Una reserva sin recibo viene del modelo previo. Desarmarla no debe crear 27 motores.
        var previous=m.saveWithoutMetadata().copy();
        previous.getCompound("state").remove("boosterJobParts");
        var legacy=new Machine(m.getBlockPos(),m.getBlockState());
        legacy.load(previous);
        h.assertTrue(BoosterShop.job(legacy,fresh).needs().get("motor")==6
            &&fresh.needs().get("motor")==33,"La migración de un montaje alteró el catálogo");
    }

    private static void reuse(GameTestHelper h,Machine m,int flight,boolean crew) {
        var booster=m.state.getUUID("aID");
        var upper=m.state.getUUID("bID");
        advance(h,m,1719,BoosterRecovery.Phase.LANDING);
        int fe=m.store.fe;
        advance(h,m,1720,BoosterRecovery.Phase.CAUGHT);
        advance(h,m,2000,BoosterRecovery.Phase.CAUGHT);
        h.assertTrue(m.store.fe==fe-BoosterConfig.captureFE()&&BoosterRecovery.flights(m)==flight,
            "Cobro o contador duplicado al cargar la captura");
        var view=m.getUpdateTag().getCompound("state");
        h.assertTrue(view.getInt("a")==flight&&view.getString("boosterSerial").equals(BoosterRecovery.serial(m))
            &&!view.hasUUID("aID"),"Falta la matrícula abreviada o se publicó el UUID");
        if (crew) {
            var team=Book.data(m);
            h.assertTrue(m.flight==1799&&m.state.getBoolean("away")&&!team.contains("remoteFlights"),
                "El propulsor adelantó el reloj de la nave o dejó sectores activos");
            h.assertTrue(DirectFlight.returning(h.getLevel(),team,m.team,0),"No se encontró la torre al volver");
            reload(m);
            h.assertTrue(DirectFlight.returning(h.getLevel(),team,m.team,1200),"La torre no recuperó la Starship");
        } else {
            for (int i=m.flight;i<=3000;i++) Launch.tick(m);
        }
        reload(m);
        h.assertTrue(m.flight==0&&m.state.getBoolean("pair")&&!m.state.getBoolean("soloB")
            &&BoosterRecovery.kit(m)&&BoosterRecovery.flights(m)==flight,"No se conservaron ambas etapas");

        int review=BoosterConfig.reviewTicks();
        h.assertTrue(m.service==review+1200,"Tiempo de revisión de ambas etapas");
        m.store.fe=BoosterConfig.reviewFE()-1;
        Launch.maintain(m);
        h.assertTrue(m.service==review+1200,"Se revisó Super Heavy sin alimentación");
        for (int i=0;i<review+1200;i++) {
            if (i==review/2) reload(m);
            m.store.fe=i<review?BoosterConfig.reviewFE():100;
            Launch.maintain(m);
            h.assertTrue(m.store.fe==0,"Costo de revisión tras cargar la partida");
        }
        h.assertTrue(m.service==0,"Revisión bloqueada");

        boolean major=flight%BoosterConfig.life()==0;
        boolean spares=flight%BoosterConfig.sparesEvery()==0;
        var parts=new HashMap<>(major?BoosterConfig.overhaulParts():BoosterConfig.repairParts());
        if (spares) {
            parts.put("motor",BoosterConfig.sparesMotors());
            parts.put("superficie",BoosterConfig.sparesFins());
        }
        int ticks=major?BoosterConfig.overhaulTicks():BoosterConfig.repairTicks();
        var base=Plans.get("controlador","reapilar");
        var quote=BoosterShop.job(m,base);
        h.assertTrue(quote.needs().equals(parts)&&quote.ticks()==ticks&&quote.cost()==BoosterConfig.repairFE(),
            "Presupuesto de reacondicionamiento o repuestos en vuelo "+flight+" · "+quote);
        h.assertFalse(m.begin(base,null).isEmpty(),"Reutilización sin pagar materiales");
        feed(h,m,parts);
        ok(h,m.begin(base,null));
        reload(m);
        h.assertTrue(m.work==ticks&&BoosterShop.job(m,base).equals(quote)
            &&parts.keySet().stream().allMatch(id->m.store.count(id)==0),"Reserva perdida al recargar");
        for (int i=0;i<ticks;i++) {
            if (i==ticks/2) reload(m);
            m.store.fe=quote.cost();
            Machine.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
            h.assertTrue(m.store.fe==0,"Consumo incorrecto en el pórtico · "+m.status);
        }
        h.assertTrue(m.work==0&&m.vehicle.equals("reapilar")&&booster.equals(m.state.getUUID("aID"))
            &&upper.equals(m.state.getUUID("bID"))&&BoosterRecovery.flights(m)==flight
            &&m.state.getInt("boosterWear")==flight%BoosterConfig.life()
            &&BoosterRecovery.kit(m)&&BoosterRecovery.phase(m)==BoosterRecovery.Phase.IDLE,
            "El reapilado perdió una etapa o alteró el historial");
    }
}
