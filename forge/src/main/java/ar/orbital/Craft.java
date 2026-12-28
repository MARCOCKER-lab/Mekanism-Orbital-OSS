package ar.orbital;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraftforge.network.NetworkHooks;
import java.util.*;

public final class Craft extends Entity {
    static final EntityDataAccessor<String> TYPE=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.STRING);
    static final EntityDataAccessor<Integer> BATTERY=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> TIME=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> NAV=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Float> RANGE=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> LATERAL=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> RATE=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Boolean> WATER=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DRAGON_LEFT=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.OPTIONAL_UUID);
    static final EntityDataAccessor<Optional<BlockPos>> DRAGON_DOCK=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.OPTIONAL_BLOCK_POS);
    static final EntityDataAccessor<Integer> DRAGON_TRIM=SynchedEntityData.defineId(Craft.class,EntityDataSerializers.INT);
    static final double SEAT_X=.38, CABIN_FLOOR=.20;
    static final int DEPARTURE=0, APPROACH=1, DESCENT=2, BLOCKED=3, LANDED=4;
    private static final EntityDimensions DRAGON_HULL=EntityDimensions.fixed(2.58f,1.94f);
    private static final Set<String> ROUTES=Set.of("luna_down","luna_up","dragon_up","dragon_down","ship_out","ship_back","lander_down","lander_up");
    String team="";
    int age;
    Vec3 from=Vec3.ZERO,to=Vec3.ZERO;
    CompoundTag extra=new CompoundTag();
    Craft(EntityType<? extends Craft> type,Level l){super(type,l);setMaxUpStep(1.15f);}
    protected void defineSynchedData(){
        entityData.define(TYPE,"r01");entityData.define(BATTERY,100000);entityData.define(TIME,0);
        entityData.define(NAV,DEPARTURE);entityData.define(RANGE,-1f);entityData.define(LATERAL,-1f);entityData.define(RATE,0f);
        entityData.define(WATER,false);
        entityData.define(DRAGON_LEFT,Optional.empty());
        entityData.define(DRAGON_DOCK,Optional.empty());
        entityData.define(DRAGON_TRIM,0);
    }
    String type(){return entityData.get(TYPE);}
    int battery(){return entityData.get(BATTERY);}
    void energy(int n){entityData.set(BATTERY,Math.max(0,Math.min(100000,n)));}
    boolean payload(){return type().startsWith("orb_");}
    boolean sealed(){return type().contains("_up")||type().contains("_down")||type().startsWith("ship_");}
    public boolean isPickable(){return true;}
    boolean parked(){return entityData.get(NAV)==LANDED;}
    protected boolean canAddPassenger(Entity p){return !parked()&&!extra.hasUUID("convoy")&&getPassengers().size()<2;}
    @Override public boolean shouldBeSaved(){return !extra.hasUUID("convoy")&&super.shouldBeSaved();}
    @Override public boolean canBeCollidedWith(){return parked()&&isAlive();}
    @Override public boolean isPushedByFluid(){return !parked()&&super.isPushedByFluid();}
    @Override public EntityDimensions getDimensions(Pose pose){
        return parked()?DRAGON_HULL:super.getDimensions(pose);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(NAV.equals(key)&&parked()){
            blocksBuilding=true;
            refreshDimensions();
        }
    }
    // El orden de los pasajeros puede variar al reconectar o cambiar de dimensión.
    // Conservar la plaza izquierda durante todo el vuelo, incluso si queda vacía.
    @Override protected void addPassenger(Entity rider){
        super.addPassenger(rider);
        if(level().isClientSide||!type().startsWith("dragon_"))return;
        // Al cruzar el adaptador la entidad sigue al pasajero, el acople queda fijo.
        if(type().equals("dragon_down")&&age<0)entityData.set(DRAGON_DOCK,Optional.of(BlockPos.containing(from)));
        if(!extra.hasUUID("dragonLeft"))extra.putUUID("dragonLeft",rider.getUUID());
        UUID left=extra.getUUID("dragonLeft");
        if(getPassengers().size()==2&&!hasPassenger(e->left.equals(e.getUUID())))
            extra.putUUID("dragonLeft",rider.getUUID());
        entityData.set(DRAGON_LEFT,Optional.of(extra.getUUID("dragonLeft")));
    }
    double seatX(Entity rider){
        var left=entityData.get(DRAGON_LEFT);
        boolean first=left.isPresent()?left.get().equals(rider.getUUID()):getFirstPassenger()==rider;
        return first?-SEAT_X:SEAT_X;
    }
    public double getPassengersRidingOffset(){
        // El origen pasa del adaptador al escudo al entrar en la atmósfera.
        if(type().equals("dragon_down")&&level().dimension()==Level.OVERWORLD)return .02;
        return sealed()?CABIN_FLOOR:.82;
    }
    protected void positionRider(Entity p,Entity.MoveFunction move){
        if(!hasPassenger(p))return;
        double dx=seatX(p);
        int clock=entityData.get(TIME);
        if(LunarAscent.active(this)){
            var feet=LunarAscent.feet(clock,dx);
            move.accept(p,getX()+feet.x,getY()+feet.y,getZ()+feet.z);
            return;
        }
        if(clock<0) {
            int gate=type().equals("dragon_up")?-305:type().equals("luna_down")?-360:
                type().equals("dragon_down")?-DragonBoarding.COUNTDOWN:-55;
            double factor=Math.max(0,Math.min(1,(clock-gate+18)/18d));
            dx*=factor;
        }
        double a=Math.toRadians(getYRot());
        move.accept(p,getX()+dx*Math.cos(a),getY()+getPassengersRidingOffset(),getZ()+dx*Math.sin(a));
    }
    public InteractionResult interact(Player p,InteractionHand h){
        if(parked()){
            if(!level().isClientSide&&Worlds.team(p).equals(team))
                p.displayClientMessage(Component.literal("§bDragon recuperada §8· §fElegí «Revuelo de Dragon» en el controlador"),true);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(payload()){
            if(!level().isClientSide&&Worlds.team(p).equals(team))p.displayClientMessage(Component.translatable("item.mekorbital."+type().substring(4)).append(Component.literal(age<160?" · Desplegando paneles":" · En órbita")),true);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(!level().isClientSide&&p instanceof ServerPlayer sp&&Worlds.team(p).equals(team)){
            if(extra.hasUUID("convoy")){
                if(p.isShiftKeyDown()&&p.getItemInHand(h).isEmpty()&&LunarConvoy.reclaim(this,sp))return InteractionResult.SUCCESS;
                LunarConvoy.say(sp,"Ruta automática · controlá el viaje desde el garaje");
                return InteractionResult.SUCCESS;
            }
            if(type().equals("rv01")||p.isShiftKeyDown()){
                if(p.getItemInHand(h).is(Orbital.item("bateria"))&&battery()<100000){
                    p.getItemInHand(h).shrink(1);energy(100000);
                }
                sp.displayClientMessage(Component.literal("§b"+type()+" · "+battery()+" FE"),true);
            }else if(!sealed())p.startRiding(this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    static Craft spawn(ServerLevel l,String team,String type,BlockPos pos){
        Craft c=new Craft(Orbital.CRAFT.get(),l);c.team=team;c.entityData.set(TYPE,type);
        c.from=Vec3.atBottomCenterOf(pos);c.setPos(c.from);l.addFreshEntity(c);return c;
    }
    // Un registro por vehículo orbital. Las cargas repetidas de un mismo servicio
    // comparten representación para no dejar entidades ilimitadas en la estación.
    static boolean deploy(ServerLevel level,CompoundTag t,String team,String key){
        String id="probe_"+key;
        if(t.hasUUID(id))return true;
        var origin=key.equals("l01")?Habitat.landingSite(level,t.getInt("x")).above(84):Book.iss(t);
        BlockPos at=switch(key){
            case "repetidor"->origin.offset(-30,24,-22);
            case "telescopio"->origin.offset(-14,32,28);
            case "espia"->origin.offset(33,28,-27);
            case "l01"->origin.offset(22,0,28);
            default->origin.offset(22,23,28);
        };
        if(!level.getWorldBorder().isWithinBounds(at))return false;
        level.getChunkAt(at);
        var c=spawn(level,team,"orb_"+key,at);
        if(!c.isAddedToWorld())return false;
        c.noPhysics=true;c.setNoGravity(true);t.putUUID(id,c.getUUID());
        return true;
    }
    static BlockPos target(CompoundTag t,String route){
        return switch(route){
            case "luna_down"->BlockPos.of(t.getLong("directSite"));
            case "luna_up"->BlockPos.of(t.getLong("directAxis")).above(19);
            case "lander_down"->Book.site(t);
            case "dragon_down"->BlockPos.of(t.getLong(t.contains("dragonHome")?"dragonHome":"home")).south(2).above();
            case "ship_out","lander_up"->Book.ship(t);
            default->Book.iss(t);
        };
    }
    private static ServerLevel destination(MinecraftServer server,String route){
        return switch(route){
            case "dragon_down","luna_up"->server.overworld();
            case "lander_down","luna_down"->server.getLevel(Orbital.MOON);
            default->server.getLevel(Orbital.ORBIT);
        };
    }
    // El UUID del viaje sobrevive al cambio de entidad en la frontera dimensional.
    // Hay un registro por vehículo, incluso cuando Dragon y la nave vuelan a la vez.
    private static String flightKey(String route){return "flight_"+route.substring(0,route.indexOf('_'));}
    static void remember(ServerPlayer p,Craft c){
        var data=p.getPersistentData();
        data.remove("moAnchor");data.remove("moGrip");data.remove("moWallAnchor");
        data.putUUID("moRide",c.getUUID());data.putString("moRoute",c.type());data.putString("moTeam",c.team);
        if(c.extra.hasUUID("flight")){
            CrewReconnect.track(p,c,flightKey(c.type()));
            data.putUUID("moFlight",c.extra.getUUID("flight"));
        }else data.remove("moFlight");
        data.putUUID("moRider",p.getUUID());
        p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
    }
    static void board(ServerPlayer p,Craft c){
        p.closeContainer();p.stopRiding();remember(p,c);
        if(LunarAscent.active(c)){
            var seat=c.position().add(LunarAscent.feet(c.age,c.isVehicle()?SEAT_X:-SEAT_X));
            p.teleportTo((ServerLevel)c.level(),seat.x,seat.y,seat.z,180,0);
        }else if(c.age>=0||p.level()!=c.level())p.teleportTo((ServerLevel)c.level(),c.getX(),c.getY(),c.getZ(),0,0);
        if(p.level()==c.level())p.startRiding(c,true);
    }
    static List<ServerPlayer> passengers(ServerPlayer p,String team,String route,CompoundTag t){
        var l=p.serverLevel();
        var group=new ArrayList<ServerPlayer>();group.add(p);
        boolean eva=route.startsWith("luna_")||route.equals("ship_out")||route.equals("lander_down")
            ||(route.equals("dragon_up")&&!t.getBoolean("seal"));
        for(var q:l.getEntitiesOfClass(ServerPlayer.class,new AABB(p.blockPosition()).inflate(4)))
            if(q!=p&&q.isShiftKeyDown()&&Worlds.team(q).equals(team)&&!q.isPassenger()&&!q.isSpectator()){
                if(q.isCreative()||(eva?Airlock.ready(q):Gear.suit(q))){group.add(q);break;}
                q.displayClientMessage(net.minecraft.network.chat.Component.literal(eva?"§eEmbarque · revisá traje EVA, O₂, filtro y FE":"§eEmbarque · equipá el traje completo"),true);
            }
        return group;
    }
    static void depart(ServerPlayer p,String team,String route,BlockPos pos,CompoundTag t){
        var l=p.serverLevel();var group=route.equals("dragon_down")?List.of(p):passengers(p,team,route,t);
        if(route.equals("dragon_up")&&t.contains("home"))t.putLong("dragonHome",t.getLong("home"));
        var start=switch(route){
            case "ship_out","dragon_down"->Book.iss(t).north(clearance(route,true));
            case "ship_back","lander_down"->Book.ship(t).north(clearance(route,false));
            default->pos;
        };
        var c=spawn(l,team,route,start);c.to=Vec3.atBottomCenterOf(target(t,route));c.noPhysics=true;
        if(route.equals("dragon_down"))DragonAccess.returnGate(c,p);
        c.extra.putUUID("flight",c.getUUID());
        String key=flightKey(route);
        t.putUUID(key,c.getUUID());t.putUUID(key+"_craft",c.getUUID());Book.get(l.getServer()).setDirty();
        for(var q:group)board(q,c);
        c.extra.putInt("passengers",group.size());
        if(!route.equals("dragon_down")&&!route.equals("luna_up"))l.playSound(null,pos,Orbital.sounds.get("motor").get(),SoundSource.PLAYERS,.9f,1);
    }
    // La cara norte de la ISS llega a 4,5 m del centro y la de la nave a 3,5 m.
    // Reservar de cada lado el radio del casco, tanto al entrar como al partir.
    private static int clearance(String route,boolean iss){
        return (iss?4:3)+(route.startsWith("ship_")?6:3);
    }
    static int port(String route){return clearance(route,route.equals("dragon_up")||route.equals("ship_back"));}
    private static final int[] DOCK_TICK={0,300,400,900,1000,1350,1450,1640,1730,1800};
    private static final int[] DOCK_METRES={220,200,200,30,30,5,5,0,0,0};
    static int duration(String route,boolean arrival){
        if(route.startsWith("luna_"))return arrival?1200:StarshipFlight.END;
        if(arrival)return route.endsWith("_down")?1200:DOCK_TICK[DOCK_TICK.length-1];
        return route.equals("dragon_up")?3000:route.startsWith("ship")?3600:1400;
    }
    static int dockLeg(int tick){
        int leg=0;
        while(leg<DOCK_TICK.length-2&&tick>=DOCK_TICK[leg+1])leg++;
        return leg;
    }
    static int nextTick(int leg){return DOCK_TICK[leg+1];}
    static int nextRange(int leg){return DOCK_METRES[leg+1];}
    private static double remaining(int age){
        int i=dockLeg(age),start=DOCK_TICK[i],distance=DOCK_METRES[i];
        return distance-(distance-nextRange(i))*(age-start)/(double)(nextTick(i)-start);
    }
    // Las posiciones medidas son las efectivas después del límite del mundo.
    // Medir en el servidor evita interpretar como velocidad el salto entre dimensiones.
    private void instruments(boolean down,Vec3 previous){
        double range,rate;
        if(down){
            // Al sobrevolar una ladera la cota de referencia sigue siendo la del punto de recuperación.
            int floor=(int)Math.floor(to.y);
            entityData.set(LATERAL,(float)Math.hypot(to.x-getX(),to.z-getZ()));
            range=floor<=level().getMinBuildHeight()?-1:Math.max(0,getY()-floor);
            rate=(type().equals("dragon_down")&&age>=DragonReturn.TOUCH||lunarDescent()&&age>=LunarDescent.TOUCH)?0:Math.max(0,previous.y-getY())*20;
        }else{
            range=Math.max(0,to.z-getZ()-port(type()));
            int i=dockLeg(age);
            rate=DOCK_METRES[i]==nextRange(i)?0:Math.max(0,getZ()-previous.z)*20;
        }
        entityData.set(NAV,down?DESCENT:APPROACH);
        entityData.set(RANGE,(float)range);entityData.set(RATE,(float)rate);
    }
    private static BlockPos exit(ServerLevel l,String route,BlockPos center,BlockPos occupied){
        boolean earth=route.equals("dragon_down"),moon=route.equals("lander_down");
        // Dragon busca suelo real incluso si el nivel del terreno cambió durante el vuelo.
        for(int r=0;r<=(earth?8:2);r++)for(int z=-r;z<=r;z++)for(int x=-r;x<=r;x++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            if(moon?x*x+z*z>=8:!earth&&Math.abs(x)>1)continue;
            var p=center.offset(x,0,z);
            if(!l.getWorldBorder().isWithinBounds(p))continue;
            if(earth)p=Habitat.surface(l,p.getX(),p.getZ());
            if(p.equals(occupied)||l.isOutsideBuildHeight(p.below())||l.isOutsideBuildHeight(p.above()))continue;
            var floor=l.getBlockState(p.below());
            if(!floor.isFaceSturdy(l,p.below(),Direction.UP)||!floor.getFluidState().isEmpty()
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE))continue;
            if((l.isEmptyBlock(p)||l.getBlockState(p).is(Orbital.block("huella")))&&l.isEmptyBlock(p.above()))return p;
        }
        return null;
    }
    private static BlockPos surfaceExit(ServerLevel l,CompoundTag t,String route){
        var center=target(t,route);
        // Otro operador puede estar lanzando carga desde la misma plataforma.
        if(route.equals("dragon_down")&&l.getBlockEntity(center.north(2).below()) instanceof Machine pad
            &&(pad.countdown>0||pad.flight>0&&pad.flight<260))center=center.south(20);
        return exit(l,route,center,null);
    }
    private static boolean solidShore(ServerLevel l,BlockPos feet){
        var below=feet.below();
        var b=l.getBlockState(below);
        return (b.is(BlockTags.DIRT)||b.is(BlockTags.SAND)||b.is(BlockTags.BASE_STONE_OVERWORLD)
            ||b.is(BlockTags.TERRACOTTA)||b.is(Blocks.GRAVEL)||b.is(Blocks.CLAY)||b.is(Blocks.SNOW_BLOCK))
            &&b.getFluidState().isEmpty()&&b.isFaceSturdy(l,below,Direction.UP)
            &&l.isEmptyBlock(feet)&&l.isEmptyBlock(feet.above());
    }
    // La escotilla abre hacia +X. Ordenar una vez por cercanía al pie de
    // la salida, sin poner al astronauta dentro del escudo ni de la hoja abierta.
    private static final BlockPos HATCH_EXIT=new BlockPos(3,0,0);
    private static final List<BlockPos> SHORE_OFFSETS=BlockPos.betweenClosedStream(-5,0,-5,5,0,5)
        .filter(p->Math.max(Math.abs(p.getX()),Math.abs(p.getZ()))>=2&&p.distSqr(BlockPos.ZERO)<=30
            &&(p.getX()!=2||Math.abs(p.getZ())>1))
        .map(BlockPos::immutable).sorted(Comparator.comparingDouble(HATCH_EXIT::distSqr)).toList();

    // Las dos plazas desembarcan fuera del escudo, sin buscar otra vez la plataforma.
    static BlockPos shore(ServerLevel l,BlockPos site,BlockPos occupied){
        for(var offset:SHORE_OFFSETS){
            var p=site.offset(offset);
            if(!l.getWorldBorder().isWithinBounds(p)||l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)==null)continue;
            int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING,p.getX(),p.getZ());
            if(Math.abs(y-site.getY())>1)continue;
            var q=p.atY(y);
            if(!q.equals(occupied)&&solidShore(l,q))return q;
        }
        return null;
    }
    private static boolean clearSite(ServerLevel l,BlockPos site,boolean sea){
        // Una lámina decorativa de agua no sirve para amortiguar la caída.
        // Reservar el volumen del casco y la vertical de los cuatro paracaídas.
        for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++){
            int radius=Math.max(Math.abs(x),Math.abs(z));
            var q=site.offset(x,0,z);
            int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING,q.getX(),q.getZ());
            if(y>site.getY()+4)return false;
            if(sea&&radius<=3){
                if(y!=site.getY())return false;
                for(int depth=1;depth<=2;depth++){
                    var b=l.getBlockState(q.below(depth));
                    if(!b.is(Blocks.WATER)||!b.getFluidState().isSource())return false;
                }
            }else if(!sea&&radius<=2){
                if(y!=site.getY()||!solidShore(l,q))return false;
            }
        }
        return true;
    }
    static BlockPos returnSite(ServerLevel l,CompoundTag t){
        var home=BlockPos.of(t.getLong(t.contains("dragonHome")?"dragonHome":"home"));
        if(!l.getWorldBorder().isWithinBounds(home))return null;
        l.getChunkAt(home);
        var axis=l.getBlockEntity(home) instanceof Machine m&&m.kind().equals("controlador")?Frames.axis(m):home.north(7);
        // Si la Tierra quedó descargada, abrir a lo sumo cuatro sectores próximos.
        // Dentro de cada uno cabe una zona de recuperación de 15 × 15.
        var chunks=l.getChunkSource();
        for(var side:Direction.Plane.HORIZONTAL){
            var q=axis.relative(side,24);
            if(l.getWorldBorder().isWithinBounds(q)&&chunks.getChunkNow(q.getX()>>4,q.getZ()>>4)==null)l.getChunkAt(q);
        }
        BlockPos land=null;
        for(var p:BlockPos.spiralAround(axis,48,Direction.NORTH,Direction.EAST)){
            int x=p.getX()-axis.getX(),z=p.getZ()-axis.getZ(),d=x*x+z*z;
            if(d<18*18||d>48*48)continue;
            if(z>0&&Math.abs(x)<10)continue; // vía de transporte horizontal del Falcon
            if(chunks.getChunkNow(p.getX()>>4,p.getZ()>>4)==null)continue;
            int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING,p.getX(),p.getZ());
            if(y<=l.getMinBuildHeight()+1||y>l.getMaxBuildHeight()-32)continue;
            var site=p.atY(y).immutable();
            boolean wet=l.getBlockState(site.below()).is(Blocks.WATER);
            if(!wet&&(land!=null||!solidShore(l,site)))continue;
            var min=site.offset(-7,0,-7);var max=site.offset(7,0,7);
            if(!l.getWorldBorder().isWithinBounds(min)||!l.getWorldBorder().isWithinBounds(max))continue;
            int a=min.getX()>>4,b=min.getZ()>>4,c=max.getX()>>4,e=max.getZ()>>4;
            if(chunks.getChunkNow(a,b)==null||chunks.getChunkNow(c,e)==null
                ||chunks.getChunkNow(a,e)==null||chunks.getChunkNow(c,b)==null)continue;
            var first=shore(l,site,null);
            if(first==null||shore(l,site,first)==null||!clearSite(l,site,wet))continue;
            if(wet)return site;
            land=site;
        }
        return land;
    }
    private static List<BlockPos> terminals(BlockPos site){
        return List.of(site.west(2),site.east(2),site.south(2),site.north(2));
    }
    private static boolean terminal(ServerLevel l,BlockPos site,String team,BlockPos first,BlockPos second){
        // Un reintento no debe reemplazar la consola anterior ni el bloque de otro jugador.
        var choices=terminals(site);
        for(var q:choices)if(l.getBlockEntity(q) instanceof Machine m&&m.kind().equals("terminal_nave")&&m.team.equals(team))return true;
        for(var q:choices)if(!q.equals(first)&&!q.equals(second)&&l.getWorldBorder().isWithinBounds(q)&&Habitat.natural(l,q)){
            Habitat.place(l,q,"terminal_nave",team);
            return l.getBlockEntity(q) instanceof Machine;
        }
        return false;
    }
    private static boolean pending(CompoundTag t,String route,CompoundTag player){
        var key=flightKey(route);
        if(!t.hasUUID(key))return true; // Partidas sin identificador persistente de viaje.
        return player.hasUUID("moFlight")&&t.getUUID(key).equals(player.getUUID("moFlight"))&&t.hasUUID(key+"_craft");
    }
    static void clearRide(CompoundTag n){
        n.remove("moRide");n.remove("moRoute");n.remove("moTeam");n.remove("moFlight");
        n.remove("moRider");n.remove("moReturn");n.remove("moShore");
    }
    private static BlockPos console(ServerLevel l,CompoundTag t,String route,String team){
        if(route.equals("dragon_down"))return null;
        if(route.equals("luna_down"))return target(t,route).south(7);
        if(route.equals("luna_up"))return BlockPos.of(t.getLong("directHome"));
        var center=target(t,route);
        var choices=route.equals("lander_down")?terminals(center):List.of(center.equals(Book.iss(t))?OrbitalStation.station(t,0):center.offset(-1,0,-1));
        for(var q:choices)if(l.getBlockEntity(q) instanceof Machine m&&m.team.equals(team)
            &&(m.kind().equals("terminal_iss")||m.kind().equals("terminal_nave")))return q;
        return null;
    }
    // Se usa tanto en el atraque normal como al restaurar un pasajero huérfano.
    // El segundo tripulante que vuelve tarde no repite los efectos del aterrizaje.
    private static boolean finish(ServerLevel l,CompoundTag t,String team,String route,BlockPos center,List<ServerPlayer> crew){
        if(crew.isEmpty())return true;
        boolean down=route.endsWith("_down");
        boolean dragon=route.equals("dragon_down");
        // También un pasajero que reconecta más tarde sale por la orilla de su vuelo.
        boolean returning=dragon&&t.contains("dragonRecovery")&&t.hasUUID("dragonRecoveryFlight")
            &&t.hasUUID("flight_dragon")&&t.getUUID("dragonRecoveryFlight").equals(t.getUUID("flight_dragon"));
        if(returning){
            center=BlockPos.of(t.getLong("dragonRecovery"));
            if(!l.getWorldBorder().isWithinBounds(center))return false;
            // El tripulante que retorna tarde puede tener la orilla en el chunk contiguo.
            for(int x=(center.getX()-5)>>4;x<=((center.getX()+5)>>4);x++)
                for(int z=(center.getZ()-5)>>4;z<=((center.getZ()+5)>>4);z++)
                    if(l.getChunkSource().getChunkNow(x,z)==null)l.getChunk(x,z);
        }
        boolean lunar=route.equals("luna_down"),home=route.equals("luna_up");
        var ramp=lunar?center.south(8):BlockPos.of(t.getLong("directHome")).south(2).above();
        var first=lunar?ramp:home?exit(l,"dragon_down",ramp,null):returning?shore(l,center,null):down?surfaceExit(l,t,route):exit(l,route,center,null);
        if(first==null)return false;
        if(dragon&&!returning)center=first;
        var second=crew.size()==1?null:lunar?ramp.east():home?exit(l,"dragon_down",ramp,first):returning?shore(l,center,first):exit(l,route,center,first);
        if(crew.size()>1&&second==null)return false;
        var data=crew.get(0).getPersistentData();
        if(route.equals(data.getString("moRoute"))&&pending(t,route,data)){
            switch(route){
                case "luna_down"->{if(!DirectFlight.landed(l,t,team,center))return false;}
                case "luna_up"->{if(!DirectFlight.returning(l,t,team,1200))return false;}
                case "lander_down"->{
                    if(!terminal(l,Book.site(t),team,first,second))return false;
                    t.putBoolean("landed",true);
                }
                case "lander_up"->t.putBoolean("landed",false);
                case "dragon_down"->{
                    if(returning&&!DragonRecovery.park(l,t,team,center,crew.get(0).getVehicle()))return false;
                    t.putBoolean("dragon",false);t.putBoolean("returned",true);
                }
            }
            String key=flightKey(route);
            if(!t.hasUUID(key)&&data.hasUUID("moRide"))t.putUUID(key,data.getUUID("moRide"));
            t.remove(key+"_craft");Book.get(l.getServer()).setDirty();
        }
        var panel=console(l,t,route,team);
        for(int i=0;i<crew.size();i++){
            var sp=crew.get(i);var pos=i==0?first:second;
            var vehicle=sp.getVehicle();
            sp.stopRiding();
            // En el mismo mundo la posición puede llegar antes de que el cliente
            // sepa que dejó el asiento. Desvincularlo primero evita que el último
            // tick de la cabina lo arrastre de vuelta desde la rampa.
            if(vehicle instanceof Craft ship&&sp.level()==l&&!ship.hasPassenger(sp))
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetPassengersPacket(ship));
            sp.fallDistance=0;sp.setDeltaMovement(Vec3.ZERO);
            // Apuntar al teclado de la terminal, no a las placas decorativas del pasillo.
            float yaw=0,pitch=0;
            if(returning){
                yaw=(float)Math.toDegrees(Math.atan2(pos.getX()-center.getX(),center.getZ()-pos.getZ()));
                pitch=9;
            }else if(panel!=null){
                double x=panel.getX()-pos.getX(),z=panel.getZ()-pos.getZ();
                yaw=(float)Math.toDegrees(Math.atan2(-x,z));
                pitch=(float)Math.toDegrees(Math.atan2(pos.getY()+.05+sp.getEyeHeight()-panel.getY()-.78,Math.hypot(x,z)));
            }
            sp.teleportTo(l,pos.getX()+.5,pos.getY()+.05,pos.getZ()+.5,yaw,pitch);
            if(sp.level()!=l)continue;
            clearRide(sp.getPersistentData());
            if(home)sp.getPersistentData().remove("moLunarDemo");
            if(panel!=null)sp.displayClientMessage(Component.literal("§bTerminal de vuelo §8· §f").append(Component.keybind("key.use")),true);
            switch(route){
                case "dragon_up"->Worlds.award(sp,"acople");
                case "ship_out"->Worlds.award(sp,"orbita_lunar");
                case "lander_down","luna_down"->Worlds.award(sp,"alunizaje");
            }
        }
        return true;
    }
    static void recover(ServerPlayer p){
        if(p.isPassenger()||!p.isAlive()||p.isRemoved())return;
        var n=p.getPersistentData();var route=n.getString("moRoute");var team=n.getString("moTeam");
        var teams=Book.get(p.server).teams;
        if(!n.hasUUID("moRide")||!ROUTES.contains(route)||team.isEmpty()||!teams.contains(team,Tag.TAG_COMPOUND)){
            clearRide(n);return;
        }
        var t=teams.getCompound(team);var key=flightKey(route);
        if(!CrewReconnect.authorized(p,t,key)){clearRide(n);return;}
        boolean legacy=!n.hasUUID("moFlight")&&!t.hasUUID(key);
        p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
        if(legacy||t.hasUUID(key)&&pending(t,route,n)){
            UUID id=legacy?n.getUUID("moRide"):t.getUUID(key+"_craft");
            for(var l:p.server.getAllLevels())if(l.getEntity(id) instanceof Craft c&&CrewReconnect.matches(n,c)){
                if(DragonBoarding.pending(c)){
                    if(l==p.level()&&id.equals(n.getUUID("moRide")))DragonBoarding.cancel(p,c);
                    return;
                }
                if(!c.canAddPassenger(p))return;
                if(l==p.level()&&id.equals(n.getUUID("moRide"))&&p.distanceToSqr(c)<4){
                    if(p.startRiding(c,true))remember(p,c);
                }
                else board(p,c);
                return;
            }
            // Un cambio de dimensión o un sector descargado no finalizan un vuelo activo.
            if(!legacy){CrewReconnect.await(p,t,key);return;}
        }else{
            if(p.tickCount%20!=0)return;
            // La tripulación pudo regresar o comenzar otra misión durante la desconexión.
            // Sólo elegimos un desembarco. Nunca modificamos el registro del vuelo actual.
            if(!t.hasUUID(key)||!n.hasUUID("moFlight")||!t.getUUID(key).equals(n.getUUID("moFlight"))){
                t=CrewReconnect.previous(t,n,key);
                if(route.equals("luna_down"))route="luna_up";
                if(route.equals("dragon_up"))route="dragon_down";
            }
            if(route.equals("luna_down")&&!t.getBoolean("directLanded")&&!t.hasUUID("directLaunch"))route="luna_up";
            if(route.equals("lander_down")&&!t.getBoolean("landed"))route="lander_up";
            if((route.equals("lander_up")||route.equals("ship_out"))&&!t.getBoolean("travelling"))route="ship_back";
            if((route.equals("ship_back")||route.equals("dragon_up"))&&t.getBoolean("returned"))route="dragon_down";
        }
        if(legacy&&p.tickCount%40!=0)return; // Partidas anteriores a los UUID de viaje.
        var l=destination(p.server,route);
        if(l==null||!finish(l,t,team,route,target(t,route),List.of(p)))
            p.displayClientMessage(Component.literal("§eEsperando un punto seguro de desembarco"),true);
    }
    private void hold(int end,String reason){
        age=end-20;entityData.set(NAV,BLOCKED);
        for(var rider:getPassengers())if(rider instanceof ServerPlayer p)
            p.displayClientMessage(Component.literal("§eEn espera · "+reason),true);
    }
    private boolean lunarDescent(){return type().equals("lander_down")||type().equals("luna_down");}
    private void pauseLeg(String reason){
        age--;
        long now=level().getGameTime();
        if(!extra.contains("stalledAt")||now-extra.getLong("stalledAt")>=60){
            extra.putLong("stalledAt",now);
            for(var e:getPassengers())if(e instanceof ServerPlayer p)p.displayClientMessage(Component.literal("§eEn espera · "+reason),true);
        }
        entityData.set(NAV,BLOCKED);extra.putBoolean("retryLeg",true);
    }
    void advance(){
        ServerLevel l=(ServerLevel)level();
        if(DragonBoarding.pending(this)){
            for(var rider:getPassengers())if(rider instanceof ServerPlayer sp&&sp.isShiftKeyDown()){
                DragonBoarding.cancel(sp,this);return;
            }
            if(getPassengers().size()<extra.getInt("passengers")){
                for(var sp:l.players()){
                    var data=sp.getPersistentData();
                    if(!hasPassenger(sp)&&data.hasUUID("moRide")&&data.getUUID("moRide").equals(getUUID())){
                        DragonBoarding.cancel(sp,this);return;
                    }
                }
                // Congelar la salida si alguien perdió conexión durante la cuenta.
                return;
            }
        }
        if(!isVehicle())return;
        if(age<0){if(type().equals("dragon_down"))DragonAccess.departure(this);return;}
        String k=type();boolean arrival=extra.getBoolean("arrival");
        age++;
        boolean home=k.equals("luna_up"),moon=k.equals("luna_down");
        boolean down=k.endsWith("_down")||home,dragon=k.equals("dragon_down");
        boolean toOrbit=moon&&!arrival&&l.dimension()==Level.OVERWORLD;
        int end=toOrbit?StarshipFlight.EARTH_END:duration(k,arrival);
        if(extra.getBoolean("retryLeg")){extra.remove("retryLeg");entityData.set(NAV,DESCENT);}
        if(entityData.get(NAV)==BLOCKED&&age<end)return;
        Vec3 point;
        if(arrival&&moon&&age>=LunarDescent.VERTICAL&&age<=LunarDescent.TOUCH&&age%20==0&&!LunarSite.clear(l,BlockPos.containing(to))){
            pauseLeg("despejá el sitio de alunizaje");return;
        }
        if(dragon){
            point=DragonReturn.position(this,arrival);
        }else if(moon&&!arrival){
            // La altura de construcción limita los bloques, no el vuelo.
            // El reloj de la nave permanece sincronizado al cruzar a órbita.
            point=toOrbit?from.add(0,StarshipFlight.rise(age),0):StarshipFlight.orbitPosition(from,age);
        }else if(home&&!arrival){
            point=LunarAscent.point(from,age);
            LunarAscent.effects(this,l);
        }else if(!arrival){
            double u=Math.max(0,(age-60.0)/(end-60));
            double rise=k.equals("dragon_up")?Math.min(184,Launch.rise(age)):140*u*u;
            // En la Luna despegar en vertical antes de sobrevolar la base M-01.
            double drift=k.equals("dragon_up")?0:k.equals("lander_up")||home?Math.max(0,(u-.4)/.6):u;
            point=from.add(0,Math.min(rise,Math.max(0,l.getMaxBuildHeight()-4-from.y)),-150*drift);
        } else if(home){
            if(age<end&&!DirectFlight.returning(l,Book.get(l.getServer()).read(team),team,age)){pauseLeg("recuperando plataforma");return;}
            point=to.add(0,CatchProfile.height(1800+age)*(from.y-to.y)/180,0);
        } else if(lunarDescent()){
            point=LunarDescent.position(this);
        } else{
            point=to.add(0,0,-Math.min(to.z-from.z,port(k)+remaining(age)));
            if(k.equals("dragon_up"))point=DragonAssist.adjust(this,point);
            if(age==1640||age==1730)l.playSound(null,blockPosition(),Orbital.sounds.get("lock").get(),SoundSource.PLAYERS,1,1);
        }
        var border=l.getWorldBorder();var previous=position();
        setPos(point.x,point.y,Math.max(border.getMinZ()+1,Math.min(point.z,border.getMaxZ()-1)));
        if(dragon)DragonReturn.effects(this,arrival);
        if(arrival&&lunarDescent())LunarDescent.effects(this);
        if(age%5==0||age==1||(moon||home)&&!arrival){
            entityData.set(TIME,age);
            if(arrival)instruments(down,previous);
        }
        if(age<end)return;
        var book=Book.get(l.getServer());var t=book.read(team);book.setDirty();
        List<ServerPlayer> passengers=getPassengers().stream().filter(e->e instanceof ServerPlayer).map(e->(ServerPlayer)e).toList();
        if(!arrival){
            ServerLevel dst=toOrbit?l.getServer().getLevel(Orbital.ORBIT):destination(l.getServer(),k);
            if(dst==null){hold(end,"dimensión no disponible");return;}
            if(toOrbit){
                var platform=DirectFlight.pad(l,t,team);
                if(platform==null){hold(end,"plataforma desconectada");return;}
                BlockPos entry=StarshipFlight.insertion(dst,t);
                if(!dst.getWorldBorder().isWithinBounds(entry)||
                    !dst.getWorldBorder().isWithinBounds(BlockPos.containing(StarshipFlight.orbitPosition(Vec3.atBottomCenterOf(entry),StarshipFlight.END)))){
                    hold(end,"corredor orbital fuera del límite");return;
                }
                if(!extra.hasUUID("flight")||!t.hasUUID("flight_luna")||!extra.getUUID("flight").equals(t.getUUID("flight_luna"))
                    ||!t.hasUUID("flight_luna_craft")||!getUUID().equals(t.getUUID("flight_luna_craft"))){
                    hold(end,"revisá el identificador de vuelo");return;
                }
                dst.getChunkAt(entry);
                Craft orbital=spawn(dst,team,k,entry);
                if(!orbital.isAddedToWorld()){hold(end,"órbita no disponible");return;}
                orbital.noPhysics=true;
                orbital.extra.putUUID("flight",extra.getUUID("flight"));
                orbital.extra.putInt("passengers",passengers.size());
                orbital.age=StarshipFlight.EARTH_END;
                orbital.entityData.set(TIME,orbital.age);
                orbital.entityData.set(NAV,DEPARTURE);
                t.putUUID("flight_luna_craft",orbital.getUUID());
                DirectFlight.hold(platform);
                for(var sp:passengers)board(sp,orbital);
                discard();return;
            }
            BlockPos last=moon?LunarSite.choose(dst,t):home?target(t,k):dragon?returnSite(dst,t):down?surfaceExit(dst,t,k):target(t,k);
            if(last==null||!dst.getWorldBorder().isWithinBounds(last)){hold(end,"destino sin acceso");return;}
            int lift=Math.max(0,Math.min(home?180:125,dst.getMaxBuildHeight()-4-last.getY()));
            BlockPos start=down?last.above(lift).south(home?0:dragon?5:55):last.north(220+port(k));
            if(!dst.getWorldBorder().isWithinBounds(start))start=down?last.above(lift):new BlockPos(last.getX(),last.getY(),(int)Math.ceil(dst.getWorldBorder().getMinZ())+1);
            if(!down&&start.getZ()>last.getZ()-port(k)){hold(end,"muelle fuera del límite");return;}
            dst.getChunkAt(start);
            Craft next=spawn(dst,team,k,start);next.to=Vec3.atBottomCenterOf(last);next.extra.putBoolean("arrival",true);next.noPhysics=true;
            if(!next.isAddedToWorld()){hold(end,"cabina no disponible");return;}
            if(dragon){
                next.entityData.set(WATER,dst.getBlockState(last.below()).is(Blocks.WATER));
                if(t.hasUUID("flight_dragon")){
                    t.putLong("dragonRecovery",last.asLong());
                    t.putUUID("dragonRecoveryFlight",t.getUUID("flight_dragon"));
                }
            }
            if(extra.hasUUID("dragonLeft"))next.extra.putUUID("dragonLeft",extra.getUUID("dragonLeft"));
            next.instruments(down,next.from);
            if(extra.hasUUID("flight")){
                next.extra.putUUID("flight",extra.getUUID("flight"));
                String key=flightKey(k);
                if(t.hasUUID(key)&&t.getUUID(key).equals(extra.getUUID("flight")))t.putUUID(key+"_craft",next.getUUID());
            }
            for(var sp:passengers)board(sp,next);
            discard();return;
        }
        if(!finish(l,t,team,k,target(t,k),passengers)){hold(end,"desembarco obstruido");return;}
        if(parked())return;
        if(!dragon&&!lunarDescent()&&!home)l.playSound(null,blockPosition(),Orbital.sounds.get("settle").get(),SoundSource.PLAYERS,1,1);
        discard();
    }
    public void tick(){
        super.tick();
        if(level().isClientSide)return;
        if(parked()||!isVehicle()&&type().equals("dragon_down")&&extra.getBoolean("arrival")&&extra.hasUUID("flight")){
            DragonRecovery.validate(this);
            return;
        }
        if(payload()){
            noPhysics=true;
            if(age<160)entityData.set(TIME,++age);
            return;
        }
        if(sealed()){
            noPhysics=true;
            if(age<0&&(type().equals("dragon_up")||type().equals("luna_down"))&&level() instanceof ServerLevel l){
                BlockPos control=BlockPos.of(extra.getLong("access"));
                if(l.hasChunkAt(control)&&(!(l.getBlockEntity(control) instanceof Machine m)||m.countdown<=0
                    ||!m.state.hasUUID("boarding")||!m.state.getUUID("boarding").equals(getUUID()))){
                    ejectPassengers();discard();
                }
                return;
            }
            advance();return;
        }
        if(extra.hasUUID("convoy")){LunarConvoy.move(this);return;}
        boolean sun=Moon.sun(level().getGameTime(),getBlockX(),getBlockZ(),getBlockY());
        if(type().equals("rv01")&&sun&&level().canSeeSky(blockPosition()))energy(battery()+15);
        if(getFirstPassenger() instanceof ServerPlayer p&&battery()>0){
            double factor=(type().equals("r01")?.35:.195)*p.zza;
            double angle=Math.toRadians(p.getYRot());
            setYRot(p.getYRot());Vec3 v=new Vec3(-Math.sin(angle)*factor,onGround()?-.05:Math.max(-.8,getDeltaMovement().y-.0132),Math.cos(angle)*factor);
            if(Math.abs(factor)>.01){
                energy(battery()-(sun?5:9));
                if(tickCount%40==0)Worlds.award(p,"auto");
            }
            setDeltaMovement(v);move(MoverType.SELF,v);
            if(type().equals("camion"))LunarConvoyRoad.record(this,p);
        }else if(!onGround()){setDeltaMovement(0,Math.max(-.7,getDeltaMovement().y-.0132),0);move(MoverType.SELF,getDeltaMovement());}
    }
    public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    protected void addAdditionalSaveData(CompoundTag t){
        if(parked())t.putBoolean("parkedDragon",true);
        if(entityData.get(WATER))t.putBoolean("water",true);
        t.putString("team",team);t.putString("type",type());t.putInt("age",age);t.putInt("battery",battery());t.put("extra",extra);
        t.putLong("from",BlockPos.containing(from).asLong());t.putLong("to",BlockPos.containing(to).asLong());
    }
    protected void readAdditionalSaveData(CompoundTag t){
        entityData.set(WATER,t.getBoolean("water"));
        team=t.getString("team");age=t.getInt("age");entityData.set(TYPE,t.getString("type"));energy(t.getInt("battery"));extra=t.getCompound("extra");
        entityData.set(TIME,age);noPhysics=sealed();
        if(extra.getBoolean("arrival"))entityData.set(NAV,type().endsWith("_down")||type().equals("luna_up")?DESCENT:APPROACH);
        from=Vec3.atBottomCenterOf(BlockPos.of(t.getLong("from")));to=Vec3.atBottomCenterOf(BlockPos.of(t.getLong("to")));
        if(t.getBoolean("parkedDragon")&&type().equals("dragon_down"))DragonRecovery.rest(this);
    }
}
