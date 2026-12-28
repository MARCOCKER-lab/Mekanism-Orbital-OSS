package ar.orbital;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

// Consumables are already synchronized with the equipment. Send the destination
// only on change, never a stream of player coordinates or other teams' waypoints.
record SuitTelemetry(State state,int dose,boolean moon,Waypoint waypoint,BlockPos starship,boolean cave){
    SuitTelemetry(State state,int dose,boolean moon,Waypoint waypoint,BlockPos starship){
        this(state,dose,moon,waypoint,starship,false);
    }
    enum State { CABIN, AIR, VACUUM, CREATIVE }
    enum Home { ISS, BASE, CAPSULE }
    record Waypoint(Home home,BlockPos pos,boolean airFault){}
    private static final Map<ServerPlayer,SuitTelemetry> sent=new WeakHashMap<>();

    void write(FriendlyByteBuf buf){
        buf.writeEnum(state);buf.writeVarInt(dose);buf.writeBoolean(moon);
        buf.writeBoolean(waypoint!=null);
        if(waypoint!=null){
            buf.writeEnum(waypoint.home);buf.writeBlockPos(waypoint.pos);buf.writeBoolean(waypoint.airFault);
        }
        // La consola de regreso es un destino adicional, independiente del refugio.
        // Sin Starship, la trama conserva el formato de las partidas anteriores.
        if(starship!=null)buf.writeBlockPos(starship);
        if(cave)buf.writeBoolean(true);
    }
    static SuitTelemetry read(FriendlyByteBuf buf){
        var state=buf.readEnum(State.class);
        int dose=buf.readVarInt();
        boolean moon=buf.readBoolean();
        var target=buf.readBoolean()?new Waypoint(buf.readEnum(Home.class),buf.readBlockPos(),buf.readBoolean()):null;
        BlockPos ship=moon&&buf.isReadable(Long.BYTES)?buf.readBlockPos():null;
        boolean cave=moon&&buf.isReadable()&&buf.readBoolean();
        return new SuitTelemetry(state,dose,moon,target,ship,cave);
    }

    private static boolean loaded(ServerLevel level,BlockPos room,int south){
        var chunks=level.getChunkSource();
        for(int x=(room.getX()-2)>>4;x<=((room.getX()+2)>>4);x++){
            for(int z=(room.getZ()-3)>>4;z<=((room.getZ()+south)>>4);z++){
                if(chunks.getChunkNow(x,z)==null)return false;
            }
        }
        return true;
    }
    // En caso de avería se conserva una referencia en rojo. Es preferible un
    // paso transitable a una puerta rota, aunque sea necesario seguir con traje.
    private enum Access { READY, NO_TERMINAL, NO_AIR, UNKNOWN, BLOCKED }
    private record Door(int room,BlockPos pos){
        private boolean clear(ServerLevel level,BlockPos feet){
            return level.getBlockState(feet).isAir()&&level.getBlockState(feet.above()).isAir();
        }
        Access check(ServerLevel level,CompoundTag data,String team,boolean supplies){
            if(!OrbitalStation.loaded(level,data,room))return Access.UNKNOWN;
            var hatch=Orbital.block("puerta_estanca");
            if(!level.getBlockState(pos).is(hatch)||!level.getBlockState(pos.above()).is(hatch)
                    ||!clear(level,pos.west())||!clear(level,pos.east()))return Access.BLOCKED;
            if(!supplies||!Breach.pressurized(data,room)||!OrbitalStation.sealed(level,data,room))return Access.NO_AIR;
            if(!(level.getBlockEntity(OrbitalStation.station(data,room)) instanceof Machine m)
                    ||!m.team.equals(team)||!m.kind().equals(room==0?"terminal_iss":"esclusa"))return Access.NO_TERMINAL;
            return Access.READY;
        }
        double distanceSquared(Vec3 player){return player.distanceToSqr(Vec3.atBottomCenterOf(pos.east()));}
        Waypoint waypoint(Access status){return new Waypoint(Home.ISS,pos.east(),status!=Access.READY);}
    }
    private static Waypoint orbitalHome(CompoundTag data,Vec3 player,Function<Door,Access> check){
        Door first=new Door(0,OrbitalStation.eva(data)),second=null;
        if(data.getInt("rooms")>5&&OrbitalStation.type(data,5).equals("iss_esclusa")&&data.contains("issPos5")){
            second=new Door(5,OrbitalStation.center(data,5).east(5));
            if(second.distanceSquared(player)<first.distanceSquared(player)){
                Door swap=first;first=second;second=swap;
            }
        }
        // Comprobar el casco lejano sólo cuando falla el acceso más cercano.
        Access status=check.apply(first);
        if(second!=null&&status!=Access.READY){
            Access other=check.apply(second);
            if(other.compareTo(status)<0)return second.waypoint(other);
        }
        return first.waypoint(status);
    }
    static BlockPos returnConsole(CompoundTag data){
        return data.getBoolean("directLanded")&&data.contains("directSite",Tag.TAG_LONG)
            ?BlockPos.of(data.getLong("directSite")).south(7):null;
    }
    private static Waypoint home(ServerPlayer p,boolean moon,String team,CompoundTag data){
        if(moon&&!data.contains("site"))return null;
        boolean station=moon?data.getBoolean("camp"):data.getBoolean("iss_centro");
        boolean landed=moon&&!data.getBoolean("directLanded")&&data.getBoolean("landed")&&data.getInt("ascent")>=12;
        if(!station&&!landed)return null;
        boolean supplies=moon?LunarNight.habitable(data,p.level().getGameTime(),true):
            data.getInt("issFE")>0&&data.getInt("issO2")>0&&data.getInt("issFilter")>0;
        var level=p.serverLevel();
        if(!moon&&OrbitalStation.modern(data)){
            return orbitalHome(data,p.position(),door->door.check(level,data,team,supplies));
        }
        // Las primeras estaciones y los alunizajes antiguos conservan su puerta lateral.
        BlockPos site=moon?Book.site(data):Book.iss(data);
        BlockPos room=moon?site.north(12):site;
        boolean airlock=moon&&data.getBoolean("airlock");
        BlockPos door=airlock?room.south(Airlock.OUTER):room.offset(2,0,1);
        boolean problem=!supplies;
        // Never load a remote chunk for the compass. Check the physical seal on approach.
        if(station&&!problem&&loaded(level,room,airlock?Airlock.OUTER:3)){
            boolean access=airlock?Airlock.sealed(level,room):
                level.getBlockState(door).is(Orbital.block("puerta_estanca"))&&
                level.getBlockState(door.above()).is(Orbital.block("puerta_estanca"));
            problem=!access||!Habitat.sealed(level,room);
        }
        if(landed&&(!station||problem))return new Waypoint(Home.CAPSULE,site,false);
        return new Waypoint(moon?Home.BASE:Home.ISS,airlock?door.south():door.east(),problem);
    }

    static void clear(ServerPlayer p){if(!sent.isEmpty())sent.remove(p);}
    static void update(ServerPlayer p,State state){
        boolean moon=p.level().dimension()==Orbital.MOON;
        Waypoint waypoint=null;
        BlockPos ship=null;
        boolean outside=state==State.VACUUM||state==State.CREATIVE;
        if(outside||moon&&state==State.AIR){
            String team=Worlds.team(p);
            var data=Book.get(p.server).teams.getCompound(team);
            if(outside)waypoint=home(p,moon,team,data);
            if(moon)ship=returnConsole(data);
        }
        boolean cave=moon&&outside&&Gear.drain(p)==24;
        var reading=new SuitTelemetry(state,(int)p.getPersistentData().getDouble("moDose"),moon,waypoint,ship,cave);
        if(!reading.equals(sent.put(p,reading))){
            Wire.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),reading);
        }
    }
}
