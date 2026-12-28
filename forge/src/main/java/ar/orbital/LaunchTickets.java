package ar.orbital;

import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;

/** Solo vuelos automáticos autorizados y el retorno de Super Heavy mantienen sectores activos.
 * Las entradas caducan también al faltar el controlador o cambiar su UUID. */
final class LaunchTickets {
    static final TicketType<BlockPos> TICKET=TicketType.create("mekorbital_launch",Comparator.comparingLong(BlockPos::asLong),80);
    private LaunchTickets(){}
    static void open(Machine m,Machine desk){
        m.state.putLong("remoteDesk",desk.getBlockPos().asLong());
        register(m,desk,false);
    }
    static void capture(Machine m){
        var desk=Frequencies.peer(m,1);
        if(desk!=null)register(m,desk,true);
    }
    private static void register(Machine m,Machine desk,boolean booster){
        CompoundTag n=new CompoundTag();
        if(booster){
            n.putBoolean("capture",true);
            if(m.mission.equals("luna")&&!m.state.contains("remoteDesk"))n.putBoolean("attached",true);
        }
        n.putLong("pad",m.getBlockPos().asLong());n.putLong("axis",Frames.axis(m).asLong());
        n.putLong("desk",desk.getBlockPos().asLong());
        var dish=Frequencies.peer(m,2);if(dish!=null)n.putLong("dish",dish.getBlockPos().asLong());
        n.putUUID("launch",m.state.getUUID("launch"));n.putBoolean("light",Launch.light(m.vehicle));
        var data=Book.data(m);
        var remotes=data.getCompound("remoteFlights");remotes.put(key(m),n);data.put("remoteFlights",remotes);
        renew((ServerLevel)m.getLevel(),n,true);
    }
    private static String key(Machine m){return m.state.getUUID("launch").toString();}
    static void separated(Machine m){
        if(m.state.hasUUID("launch"))Book.data(m).getCompound("remoteFlights").getCompound(key(m)).remove("attached");
    }
    static void parked(Machine m){
        if(!m.state.hasUUID("launch"))return;
        if(m.state.contains("remoteDesk")||!m.mission.equals("luna"))
            Book.data(m).getCompound("remoteFlights").getCompound(key(m)).remove("capture");
        else close(m);
    }
    static void close(Machine m){
        if(!m.state.contains("remoteDesk")&&!m.state.hasUUID("launch"))return;
        m.state.remove("remoteDesk");
        var t=Book.data(m);
        if(m.state.hasUUID("launch"))t.getCompound("remoteFlights").remove(key(m));
        if(t.getCompound("remoteFlights").isEmpty())t.remove("remoteFlights");
    }
    static void tick(ServerLevel earth,CompoundTag t,String team){
        if(!t.contains("remoteFlights"))return;
        var flights=t.getCompound("remoteFlights");
        for(String id:java.util.List.copyOf(flights.getAllKeys())){
            var n=flights.getCompound(id);var pad=BlockPos.of(n.getLong("pad"));
            if(!earth.getWorldBorder().isWithinBounds(pad)||!n.hasUUID("launch")
                ||pad.distSqr(BlockPos.of(n.getLong("axis")))>40*40||pad.distSqr(BlockPos.of(n.getLong("desk")))>160*160
                ||n.contains("dish")&&pad.distSqr(BlockPos.of(n.getLong("dish")))>160*160){flights.remove(id);continue;}
            // Antes de la separación la etapa sólo avanza junto a la cabina.
            // Una tripulación desconectada no mantiene la base cargada indefinidamente.
            if(n.getBoolean("attached")){
                if(!t.hasUUID("directLaunch")||!n.getUUID("launch").equals(t.getUUID("directLaunch"))){
                    flights.remove(id);continue;
                }
                var craft=DirectFlight.outbound(earth,t,team);
                if(craft==null||!craft.isVehicle())continue;
            }
            if(!earth.hasChunkAt(pad)){
                if(n.getInt("tries")>=15){flights.remove(id);continue;}
                n.putInt("tries",n.getInt("tries")+1);renew(earth,n,true);continue;
            }
            n.remove("tries");
            if(!(earth.getBlockEntity(pad) instanceof Machine m)||!m.team.equals(team)
                ||m.flight==0&&m.countdown==0||!m.state.hasUUID("launch")
                ||!n.getUUID("launch").equals(m.state.getUUID("launch"))){flights.remove(id);continue;}
            renew(earth,n,m.countdown>0||n.getBoolean("capture"));
        }
        if(flights.isEmpty())t.remove("remoteFlights");
    }
    // El primer tick tras un reinicio puede preceder a la renovación periódica.
    // En ese caso restauramos sólo las posiciones ya validadas al despegar.
    static void restoreCapture(Machine m){
        if(!m.state.hasUUID("launch"))return;
        var earth=(ServerLevel)m.getLevel();
        var n=Book.data(m).getCompound("remoteFlights").getCompound(key(m));
        var origin=m.getBlockPos();var axis=Frames.axis(m);
        if(!n.getBoolean("capture")||!n.hasUUID("launch")||!n.getUUID("launch").equals(m.state.getUUID("launch"))
            ||n.getLong("pad")!=origin.asLong()||n.getLong("axis")!=axis.asLong()||origin.distSqr(axis)>40*40)return;
        restore(earth,axis,-13,24,-9,8);
        for(String k:java.util.List.of("desk","dish")){
            if(!n.contains(k,Tag.TAG_LONG))continue;
            var p=BlockPos.of(n.getLong(k));
            if(origin.distSqr(p)<=160*160&&earth.getWorldBorder().isWithinBounds(p))
                restore(earth,p,-1,1,-1,1);
        }
    }
    private static void restore(ServerLevel earth,BlockPos p,int x0,int x1,int z0,int z1){
        var source=earth.getChunkSource();
        for(int x=(p.getX()+x0)>>4;x<=(p.getX()+x1)>>4;x++)
            for(int z=(p.getZ()+z0)>>4;z<=(p.getZ()+z1)>>4;z++)
                if(source.getChunkNow(x,z)==null)earth.getChunk(x,z);
    }
    private static void ticket(ServerLevel l,BlockPos owner,BlockPos pos){
        l.getChunkSource().addRegionTicket(TICKET,new ChunkPos(pos),2,owner);
    }
    private static void renew(ServerLevel earth,CompoundTag n,boolean preflight){
        var pad=BlockPos.of(n.getLong("pad"));var axis=BlockPos.of(n.getLong("axis"));
        ticket(earth,pad,pad);ticket(earth,pad,axis);
        if(!preflight)return;
        ticket(earth,pad,BlockPos.of(n.getLong("desk")));
        if(n.contains("dish"))ticket(earth,pad,BlockPos.of(n.getLong("dish")));
        boolean falcon=n.getBoolean("light");
        for(int x=(axis.getX()-(falcon?7:13))>>4;x<=(axis.getX()+(falcon?7:24))>>4;x++)
            for(int z=(axis.getZ()-9)>>4;z<=(axis.getZ()+(falcon?44:8))>>4;z++)
                earth.getChunkSource().addRegionTicket(TICKET,new ChunkPos(x,z),2,pad);
    }
}
