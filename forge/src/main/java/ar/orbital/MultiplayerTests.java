package ar.orbital;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class MultiplayerTests {
    private static ServerPlayer player(ServerLevel world, BlockPos pos, String name) {
        var p = new FakePlayer(world, new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isCreative() { return true; }
        };
        p.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, 0);
        world.addNewPlayer(p);
        return p;
    }

    private static Craft checkCrew(GameTestHelper h, ServerLevel level, int tick, int nav,
                                   List<ServerPlayer> crew, CompoundTag team, UUID flight) {
        String where = level.dimension().location() + " T+" + tick + " · ";
        h.assertTrue(crew.get(0).getVehicle() instanceof Craft, where + "piloto sin nave");
        var c = (Craft) crew.get(0).getVehicle();
        h.assertTrue(c.level() == level && c.isAddedToWorld() && !c.isRemoved(), where + "nave fuera de la dimensión");
        h.assertTrue(c.age == tick && c.getEntityData().get(Craft.TIME) == tick
            && c.getEntityData().get(Craft.NAV) == nav, where + "fase o reloj incorrectos");
        h.assertTrue(c.getPassengers().equals(crew), where + "plazas tras la transferencia "
            + c.getPassengers().stream().map(Entity::getScoreboardName).toList());
        h.assertTrue(c.type().equals("luna_down") && flight.equals(c.extra.getUUID("flight"))
            && flight.equals(team.getUUID("flight_luna")) && c.getUUID().equals(team.getUUID("flight_luna_craft")),
            where + "el registro no sigue a la nave activa");
        for (var p : crew) {
            var data = p.getPersistentData();
            h.assertTrue(p.level() == level && level.getEntity(p.getUUID()) == p && p.getVehicle() == c,
                where + "tripulante sin transferir");
            h.assertTrue(p.getUUID().equals(data.getUUID("moRider")) && c.team.equals(Worlds.team(p)) && c.team.equals(data.getString("moTeam"))
                && c.type().equals(data.getString("moRoute")) && flight.equals(data.getUUID("moFlight"))
                && c.getUUID().equals(data.getUUID("moRide")), where + "referencia de reconexión obsoleta");
            c.positionRider(p);
        }
        h.assertTrue(crew.get(0).distanceToSqr(crew.get(1)) > .36, where + "asientos superpuestos");
        return c;
    }

    @GameTest(template="empty", timeoutTicks=240)
    public static void starshipCrew(GameTestHelper h) {
        var earth = h.getLevel();
        var orbit = earth.getServer().getLevel(Orbital.ORBIT);
        var moon = earth.getServer().getLevel(Orbital.MOON);
        h.assertTrue(orbit != null && moon != null, "Faltan las dimensiones de órbita o Luna");
        // Las 1.800 actualizaciones se ejecutan sin ticks de mundo intermedios.
        // Cargar la trayectoria completa: sin ticks de mundo los tickets de los
        // jugadores no siguen a la nave y Forge deja de indexarla al salir del sector.
        var t = new CompoundTag();
        t.putInt("x", -2048);
        t.putUUID("id", UUID.randomUUID());
        var start = Vec3.atBottomCenterOf(StarshipFlight.insertion(orbit, t));
        var sectors = new java.util.LinkedHashSet<ChunkPos>();
        for (int tick = StarshipFlight.EARTH_END; tick <= StarshipFlight.END; tick++)
            sectors.add(new ChunkPos(BlockPos.containing(StarshipFlight.orbitPosition(start, tick))));
        int ticket = t.getUUID("id").hashCode();
        h.startSequence().thenWaitUntil(() -> {
            for (var sector : sectors)
                orbit.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT, sector, 2, ticket);
            for (var sector : sectors)
                h.assertTrue(orbit.isPositionEntityTicking(sector.getMiddleBlockPosition(128)),
                    "Esperando entidades del corredor orbital " + sector);
        }).thenExecute(() -> {
            try {
                runCrew(h, orbit, moon, t);
            } finally {
                for (var sector : sectors)
                    orbit.getChunkSource().removeRegionTicket(TicketType.POST_TELEPORT, sector, 2, ticket);
            }
        }).thenSucceed();
    }

    private static void runCrew(GameTestHelper h, ServerLevel orbit, ServerLevel moon, CompoundTag t) {
        var earth = h.getLevel();
        var origin = new BlockPos(3, 2, 3);
        h.setBlock(origin, Orbital.block("controlador"));
        var pad = (Machine) h.getBlockEntity(origin);
        var pos = pad.getBlockPos().above();
        var suffix = UUID.randomUUID().toString().substring(0, 8);
        var score = earth.getScoreboard();
        var group = score.addPlayerTeam("mp" + suffix);
        var book = Book.get(earth.getServer());
        var key = "g_" + group.getName();
        var actors = new java.util.ArrayList<ServerPlayer>();
        int oldIndex = book.next;
        try {
            var pilot = player(earth, pos, "Pil" + suffix);
            actors.add(pilot);
            var mate = player(earth, pos.east(), "Cop" + suffix);
            actors.add(mate);
            var other = player(earth, pos.west(), "Ext" + suffix);
            actors.add(other);
            var crew = List.of(pilot, mate);
            for (var p : crew) score.addPlayerToTeam(p.getScoreboardName(), group);
            book.teams.put(key, t);
            var stranger = book.read(Worlds.team(other));
            h.assertTrue(!Book.iss(t).equals(Book.iss(stranger)), "Los equipos comparten el mismo muelle");
            other.setShiftKeyDown(true);
            h.assertTrue(Craft.passengers(pilot, key, "luna_down", t).equals(List.of(pilot)), "Embarcó otro equipo");
            mate.setShiftKeyDown(true);
            h.assertTrue(Craft.passengers(pilot, key, "luna_down", t).equals(crew), "No detectó al copiloto");

            // La conexión simulada no forma parte de PlayerList. Inicializar el registro
            // de la plataforma como al encendido y dejar a Craft transferir a los dos.
            pad.team = key;
            pad.owner = pilot.getUUID();
            pad.mission = "luna";
            h.assertTrue(DirectFlight.check(pad, pilot).isEmpty() && !DirectFlight.check(pad, other).isEmpty(),
                "La plataforma no distingue al piloto de un jugador de otro equipo");
            pad.flight = 1;
            pad.state.putUUID("launch", UUID.randomUUID());
            t.putLong("directHome", pad.getBlockPos().asLong());
            t.putLong("directAxis", Frames.axis(pad).asLong());
            t.putUUID("directLaunch", pad.state.getUUID("launch"));
            Craft.depart(pilot, key, "luna_down", Frames.axis(pad).above(45), t);
            mate.setShiftKeyDown(false);
            other.setShiftKeyDown(false);
            var id = t.getUUID("flight_luna");
            var ship = checkCrew(h, earth, 0, Craft.DEPARTURE, crew, t, id);
            for (int i = 1; i < 840; i++) ship.advance();
            checkCrew(h, earth, 839, Craft.DEPARTURE, crew, t, id);
            h.assertTrue(ship.getY() - ship.from.y > 1000 && !pad.state.getBoolean("away"), "Ascenso cortado en Tierra");
            ship.advance();
            var orbital = checkCrew(h, orbit, 840, Craft.DEPARTURE, crew, t, id);
            h.assertTrue(ship.isRemoved() && pad.state.getBoolean("away") && DirectFlight.pad(earth, t, key) == pad,
                "Quedó una nave duplicada o se perdió el controlador terrestre");

            var port = Book.iss(t).north(4);
            other.teleportTo(orbit, port.getX() + .5, port.getY(), port.getZ() + 2.5, 0, 0);
            h.assertTrue("Puerto de otro equipo".equals(DragonBoarding.board(other, port))
                && !other.isPassenger() && !stranger.hasUUID("flight_luna") && !t.hasUUID("flight_dragon_craft"),
                "Se mezclaron el muelle de la ISS o los registros de misión");

            // El último guardado del copiloto todavía puede apuntar a la nave terrestre.
            CrewReconnect.logout(new PlayerEvent.PlayerLoggedOutEvent(mate));
            h.assertTrue(!mate.isPassenger() && pilot.getVehicle() == orbital && !orbital.isRemoved(),
                "La desconexión del copiloto dejó la nave sin piloto");
            mate.getPersistentData().putUUID("moRide", ship.getUUID());
            other.getPersistentData().merge(mate.getPersistentData().copy());
            Craft.recover(other);
            h.assertTrue(!other.isPassenger() && !other.getPersistentData().hasUUID("moRide"),
                "Un tercero tomó la plaza del copiloto con una reserva ajena");
            score.addPlayerToTeam(other.getScoreboardName(), group);
            for (boolean withId : new boolean[]{false, true}) {
                var n = other.getPersistentData();
                n.merge(mate.getPersistentData().copy());
                if (withId) n.putUUID("moRider", other.getUUID());
                else n.remove("moRider");
                Craft.recover(other);
                h.assertTrue(!other.isPassenger() && !n.hasUUID("moRide"),
                    "Un miembro nuevo del equipo usurpó una plaza sin estar en la lista de vuelo");
            }
            h.assertTrue(orbit.getEntity(orbital.getUUID()) == orbital,
                "La nave orbital no figura en el índice de entidades durante la reconexión");
            Craft.recover(mate);
            h.assertTrue(mate.getVehicle() == orbital, "El copiloto no recuperó su asiento en órbita");
            checkCrew(h, orbit, 840, Craft.DEPARTURE, crew, t, id);

            for (int i = 841; i < 1800; i++) orbital.advance();
            checkCrew(h, orbit, 1799, Craft.DEPARTURE, crew, t, id);
            orbital.advance();
            var lander = checkCrew(h, moon, 0, Craft.DESCENT, crew, t, id);
            h.assertTrue(orbital.isRemoved() && lander.extra.getBoolean("arrival")
                && lander.to.equals(Vec3.atBottomCenterOf(BlockPos.of(t.getLong("directSite")))),
                "La transferencia no inició el descenso hacia el sitio del equipo");
        } finally {
            for (var p : actors) {
                if (p.getVehicle() instanceof Craft c) c.discard();
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
                book.teams.remove("p_" + p.getUUID());
            }
            score.removePlayerTeam(group);
            book.teams.remove(key);
            book.next = oldIndex;
            book.setDirty();
        }
    }
}
