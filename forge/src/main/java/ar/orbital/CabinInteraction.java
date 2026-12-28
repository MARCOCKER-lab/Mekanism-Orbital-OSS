package ar.orbital;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Interacciones de cabina. La red y las reservas pertenecen al equipo del módulo. */
final class CabinInteraction {
    private CabinInteraction(){}
    static final String WALL_ANCHOR="moWallAnchor";
    private static final int RESERVE_AIR=60,RESERVE_FE=1200;
    private static final Set<String> DEVICES=Set.of("terminal_iss","terminal_lunar","terminal_nave","puesto_radio",
        "cultivos","garaje_lunar","reciclador","esclusa","planta_lunar","banco","banco_energia");
    private static final Set<String> PANELS=Set.of("orb_ranura","orb_marca_iss","orb_marca_m01","cultivo","revision",
        "orb_toma_rover","orb_baliza_lunar","orb_ventana_lunar","orb_cupula_lunar","orb_botonera","orb_valvula");

    private record Room(CompoundTag data,BlockPos center,int index,boolean moon,boolean ship){
        String oxygen(){return moon?"baseO2":"issO2";}
        String power(){return moon?"baseFE":"issFE";}
        String filter(){return moon?"filters":"issFilter";}
        boolean sealed(ServerLevel level){
            return !moon&&!ship&&OrbitalStation.modern(data)?Breach.pressurized(data,index)&&OrbitalStation.sealed(level,data,index):
                Habitat.sealed(level,center);
        }
        String pressure(ServerLevel level){
            if(!moon&&!ship&&OrbitalStation.modern(data)){
                if(!OrbitalStation.loaded(level,data,index))return "Sector sin lectura";
                var leak=OrbitalStation.breach(level,data,index);
                if(leak!=null)return "Fuga en "+leak.toShortString();
                if(!Breach.pressurized(data,index))return "Sin presión";
            }
            return sealed(level)?"Estanco":"Revisá los mamparos";
        }
        BlockPos station(){
            if(moon&&index==0)return Habitat.control(data);
            return !moon&&!ship&&OrbitalStation.modern(data)?OrbitalStation.station(data,index):center.offset(-1,0,-1);
        }
        String id(){return (moon?"lunar_":ship?"ship_":"iss_")+index;}
    }

    // Buscar solo en la red del tripulante. Nunca crear una estación al pulsar un bloque.
    private static Room locate(ServerPlayer p,BlockPos pos){
        var teams=Book.get(p.server).teams;
        String team=Worlds.team(p);
        if(!teams.contains(team))return null;
        var t=teams.getCompound(team);
        boolean moon=p.level().dimension()==Orbital.MOON;
        if(!moon&&t.getBoolean("travelling")&&near(Book.ship(t),pos))
            return new Room(t,Book.ship(t),0,false,true);
        if(!moon&&OrbitalStation.modern(t)){
            int i=OrbitalStation.roomAt(t,pos);
            return i<0?null:new Room(t,OrbitalStation.center(t,i),i,false,false);
        }
        int count=t.getInt(moon?"modules":"rooms");
        if(count<=0)return null;
        var origin=moon?Book.site(t).north(12):Book.iss(t);
        int n=moon?7:6;
        int offset=moon?origin.getZ()-pos.getZ():pos.getZ()-origin.getZ();
        int i=Math.max(0,Math.min(count-1,Math.floorDiv(offset+3,n)));
        var center=origin.south((moon?-n:n)*i);
        if(!near(center,pos)&&!(moon&&i==0&&pos.getY()>=center.getY()&&pos.getY()<=center.getY()+4
            &&pos.getZ()==center.getZ()&&(pos.getX()==center.getX()+7||pos.getX()==center.getX()+4)))return null;
        return new Room(t,center,i,moon,false);
    }
    private static boolean near(BlockPos o,BlockPos pos){
        return Math.abs(o.getX()-pos.getX())<=2&&Math.abs(o.getZ()-pos.getZ())<=3
            &&pos.getY()>=o.getY()&&pos.getY()<=o.getY()+4;
    }

    static InteractionResult use(String key,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||level.dimension()!=Orbital.ORBIT&&level.dimension()!=Orbital.MOON)
            return InteractionResult.PASS;
        boolean grip=key.equals("pasamanos")||key.equals("anclaje_mural");
        if(!grip&&!Bunk.part(key)&&!key.startsWith("orb_rack_")&&!key.startsWith("orb_modulo")&&!PANELS.contains(key))return InteractionResult.PASS;
        if(player.isSpectator()||player.isPassenger()||player.isSleeping()||!player.isAlive()||player.level()!=level
            ||!pos.equals(hit.getBlockPos())||!level.getBlockState(pos).is(Orbital.block(key)))return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||!p.canReach(pos,0)||!level.mayInteract(p,pos)
            ||!level.getWorldBorder().isWithinBounds(pos))return InteractionResult.FAIL;
        if(Bunk.part(key)){
            var head=Bunk.head(level.getBlockState(pos),pos);
            if(!head.equals(pos)&&level.hasChunkAt(head)){
                var pillow=level.getBlockState(head);
                if(pillow.is(Orbital.block("litera"))&&!Bunk.other(pillow,head).equals(pos)){
                    tell(p,"Litera desalineada · revisá las dos mitades.");
                    return InteractionResult.CONSUME;
                }
            }
            var problem=Bunk.rest(p,head);
            if(problem!=null)tell(p,problem);
            else{
                String result=refill(p,locate(p,head));
                tell(p,p.isSleeping()?"Descanso · 5 s · "+result:result);
            }
            return InteractionResult.CONSUME;
        }
        if(grip){
            if(key.equals("anclaje_mural"))wall(p,pos);
            else grip(p,pos);
            return InteractionResult.CONSUME;
        }
        var room=locate(p,pos);
        if(room==null){
            if(key.equals("orb_rack_aire")&&OrbitalAnnex.panel(p,pos))return InteractionResult.CONSUME;
            tell(p,"El panel no pertenece a la red de tu equipo.");
        }else{
            operate(p,pos,key,room);
        }
        return InteractionResult.CONSUME;
    }

    private static void tell(ServerPlayer p,String text){
        p.displayClientMessage(Component.literal("§bOrbital §8· §f"+text),true);
    }
    // Validar el soporte real también al recuperar la partida, sin cargar chunks.
    private static boolean supported(ServerPlayer p,BlockPos pos,String key){
        var level=p.serverLevel();
        if(level.dimension()!=Orbital.ORBIT||!level.hasChunkAt(pos))return false;
        var state=level.getBlockState(pos);
        if(!state.is(Orbital.block(key)))return false;
        var facing=state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.NORTH);
        var support=pos.relative(facing.getOpposite());
        return level.hasChunkAt(support)&&level.getBlockState(support).isFaceSturdy(level,support,facing);
    }
    static boolean exteriorRail(ServerPlayer p,BlockPos pos){
        return supported(p,pos,"pasamanos")&&!Microgravity.cabin(p)&&!Microgravity.cabin(p,pos);
    }
    private static boolean sameModule(ServerPlayer p,BlockPos pos){
        if(!supported(p,pos,"anclaje_mural"))return false;
        var room=locate(p,pos);
        if(room==null||room.ship||room.moon)return false;
        return OrbitalStation.modern(room.data)?OrbitalStation.roomAt(room.data,p.blockPosition())==room.index:
            Habitat.inside(p.blockPosition(),room.center);
    }
    // El carrete se extiende por todo el módulo. No aplica la esfera de 12 m de EVA.
    static BlockPos wallAnchor(ServerPlayer p){
        var n=p.getPersistentData();
        if(!n.contains(WALL_ANCHOR))return null;
        var pos=BlockPos.of(n.getLong(WALL_ANCHOR));
        if(!p.isShiftKeyDown()&&sameModule(p,pos))return pos;
        n.remove(WALL_ANCHOR);
        tell(p,"Anclaje mural liberado.");
        return null;
    }
    private static void wall(ServerPlayer p,BlockPos pos){
        var n=p.getPersistentData();
        if(n.contains(WALL_ANCHOR)&&n.getLong(WALL_ANCHOR)==pos.asLong()){
            n.remove(WALL_ANCHOR);
            tell(p,"Anclaje mural liberado.");
            return;
        }
        if(p.isShiftKeyDown()){tell(p,"Soltá Mayús para conectar el cable.");return;}
        if(p.getAbilities().flying){tell(p,"Desactivá el vuelo para sujetarte.");return;}
        if(!sameModule(p,pos)){tell(p,"Usá el anclaje de pared de tu módulo de la ISS.");return;}
        if(Breach.pulling(p))Microgravity.stop(p);
        Microgravity.release(p);
        n.putLong(WALL_ANCHOR,pos.asLong());
        tell(p,"Cable conectado · protección contra fugas · Mayús para soltar.");
    }
    private static void grip(ServerPlayer p,BlockPos pos){
        if(p.level().dimension()!=Orbital.ORBIT){
            tell(p,"Gravedad lunar · la sujeción se usa en órbita.");
            return;
        }
        var n=p.getPersistentData();
        long target=pos.asLong();
        boolean same=n.contains("moGrip")&&n.getLong("moGrip")==target;
        boolean tether=n.contains("moAnchor")&&n.getLong("moAnchor")==target;
        if(same||tether&&!n.contains("moGrip")){
            if(same)n.remove("moGrip");
            if(tether)n.remove("moAnchor");
            tell(p,tether?"Sujeción y cable liberados.":"Sujeción liberada.");
            return;
        }
        if(p.distanceToSqr(Vec3.atCenterOf(pos))>16){tell(p,"Acercate a menos de cuatro bloques para sujetarte.");return;}
        if(p.isShiftKeyDown()){tell(p,"Soltá Mayús para sujetarte.");return;}
        if(p.getAbilities().flying){tell(p,"Desactivá el vuelo para sujetarte.");return;}
        if(!Worlds.grip(p,pos)){tell(p,"Usá un pasamanos con soporte en el exterior de la ISS.");return;}
        tell(p,"Sujeto · Espacio para impulsarte · Mayús para soltarte"+(n.contains("moAnchor")?" · clic para quitar el cable":""));
    }
    // Worlds.air descuenta consumibles. Para vigilar el sueño basta leer la red.
    static boolean breathable(ServerPlayer p,BlockPos head,BlockPos foot,boolean checkHull){
        var r=locate(p,head);
        if(r==null||r.ship)return false;
        // Un mamparo puede separar zonas con distinta presión. La cama
        // completa y el tripulante tienen que estar en el mismo módulo.
        var bottom=locate(p,foot);
        if(bottom==null||bottom.ship||bottom.index!=r.index)return false;
        var inside=locate(p,p.blockPosition());
        if(inside==null||inside.ship||inside.index!=r.index)return false;
        var t=r.data;
        if(r.moon?!LunarNight.habitable(t,p.level().getGameTime(),r.index==0):
                t.getInt(r.filter())<=0||t.getInt(r.oxygen())<=0||t.getInt(r.power())<=0)return false;
        if(!r.moon&&OrbitalStation.modern(t)&&!Breach.pressurized(t,r.index))return false;
        if(!checkHull)return true;
        return r.sealed(p.serverLevel())&&(!r.moon||r.index!=0||!t.getBoolean("airlock")||Airlock.sealed(p.serverLevel(),r.center));
    }
    private static String refill(ServerPlayer p,Room room){
        if(room==null||room.ship)return "Litera sin red de aire";
        var t=room.data;
        if(!room.sealed(p.serverLevel())||t.getInt(room.filter())<=0)return "Litera · revisá sellado y filtros";
        ItemStack chest=p.getItemBySlot(EquipmentSlot.CHEST);
        if(chest.getCount()!=1||!(chest.getItem() instanceof Gear gear)||gear.getEquipmentSlot()!=EquipmentSlot.CHEST)
            return p.isSleeping()?"Se conserva tu punto de reaparición":"Litera · equipá la pechera para cargar O₂";
        var suit=chest.getOrCreateTag();
        int stored=suit.getInt("o2");
        if(stored>=gear.o2Capacity())return "Litera · O₂ completo";
        if(stored<0)return "Revisá la pechera";
        int air=t.getInt(room.oxygen()),fe=t.getInt(room.power());
        if(air<=RESERVE_AIR||fe<RESERVE_FE+20)return "Litera · reserva de emergencia";
        int amount=Math.min(gear.o2Capacity()-stored,Math.min(air-RESERVE_AIR,(fe-RESERVE_FE)/20));
        Book.inc(t,room.oxygen(),-amount);Book.inc(t,room.power(),-20*amount);
        suit.putInt("o2",stored+amount);
        Book.get(p.server).setDirty();p.getInventory().setChanged();
        return "Litera · +"+amount+" O₂ · −"+(amount*20)+" FE";
    }

    /** El clic normal con la mano vacía sigue abriendo el menú de misión. */
    static boolean refill(ServerPlayer p,Machine m,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||!m.kind().equals("terminal_iss")&&!m.kind().equals("terminal_lunar"))return false;
        ItemStack stack=p.getItemInHand(hand);
        if(stack.isEmpty()&&p.isShiftKeyDown())stack=p.getItemBySlot(EquipmentSlot.CHEST);
        if(!(stack.getItem() instanceof Gear gear)||!gear.eva||gear.getEquipmentSlot()!=EquipmentSlot.CHEST)return false;
        var level=p.serverLevel();
        var pos=m.getBlockPos();
        if(!p.isAlive()||p.isSpectator()||p.isPassenger()||p.level()!=m.getLevel()||m.isRemoved()||
            !p.canReach(pos,0)||level.getBlockEntity(pos)!=m||!level.mayInteract(p,pos)||stack.getCount()!=1||
            !m.allowed(p)||!m.team.equals(Worlds.team(p))){
            tell(p,"Recarga reservada a la tripulación del módulo.");return true;
        }
        boolean moon=m.kind().equals("terminal_lunar");
        if(level.dimension()!=(moon?Orbital.MOON:Orbital.ORBIT)){tell(p,"Terminal fuera de su hábitat.");return true;}
        var r=locate(p,pos);var aboard=locate(p,p.blockPosition());
        if(r==null||r.ship||!pos.equals(r.station())||aboard==null||aboard.ship||r.index!=aboard.index){
            tell(p,"Entrá en el módulo de la terminal para cargar el traje.");return true;
        }
        if(!r.sealed(level)){tell(p,"Recarga detenida · sellá y presurizá el módulo.");return true;}
        var t=r.data;
        if(t.getInt(r.filter())<=0){tell(p,"Instalá un filtro en el rack de aire del módulo.");return true;}
        var suit=stack.getOrCreateTag();
        int stored=suit.getInt("o2"),battery=suit.getInt("fe");
        if(stored<0||battery<0||stored>gear.o2Capacity()||battery>gear.energyCapacity()){
            tell(p,"Revisá las reservas de la pechera EVA.");return true;
        }
        // Transferencia directa. No se toca la energía de la máquina ni el gas de sus conexiones.
        int air=Math.min(gear.o2Capacity()-stored,Math.max(RESERVE_AIR,t.getInt(r.oxygen()))-RESERVE_AIR);
        int fe=Math.min(gear.energyCapacity()-battery,Math.max(RESERVE_FE,t.getInt(r.power()))-RESERVE_FE);
        int filter=Gear.remainingFilter(suit);
        boolean replace=filter==0||p.isShiftKeyDown()&&filter<Gear.FILTER_SECONDS;
        if(replace){
            for(var item:p.getInventory().items){
                if(item.isEmpty()||!item.is(Orbital.item("filtro")))continue;
                item.shrink(1);filter=Gear.FILTER_SECONDS;break;
            }
        }
        Book.inc(t,r.oxygen(),-air);Book.inc(t,r.power(),-fe);
        suit.putInt("o2",stored+air);suit.putInt("fe",battery+fe);
        suit.putInt("filter",filter);suit.putBoolean("used",true);
        Book.get(p.server).setDirty();p.getInventory().setChanged();p.containerMenu.broadcastChanges();
        m.display=Worlds.summary(m);m.sync();
        boolean low=stored+air<gear.o2Capacity()||battery+fe<gear.energyCapacity();
        String extra=replace&&filter<Gear.FILTER_SECONDS?" · Falta repuesto":low?" · Reserva del módulo":"";
        tell(p,"EVA · O₂ "+(stored+air)+" · "+(battery+fe)+" FE · filtro "+filter+" s"+extra);
        return true;
    }

    // En cada extremo del paso el rótulo nombra la sala del otro lado.
    // Dos dormitorios pueden compartir pictograma sin compartir presión.
    static int signTarget(CompoundTag t,int room,BlockPos pos,String key){
        if(!key.startsWith("orb_modulo"))return room;
        var delta=pos.subtract(OrbitalStation.center(t,room));
        if(delta.getY()!=3||(delta.getX()==0)==(delta.getZ()==0))return room;
        var toward=Direction.getNearest(delta.getX(),0,delta.getZ());
        for(int child=1;child<t.getInt("rooms");child++){
            int parent=OrbitalStation.parent(t,child);
            if(room!=parent&&room!=child)continue;
            var axis=OrbitalStation.direction(t,child);
            if(toward!=(room==parent?axis:axis.getOpposite()))continue;
            int other=room==parent?child:parent;
            if(Habitat.plate(OrbitalStation.type(t,other)).equals(key))return other;
        }
        return room;
    }

    private static void sign(ServerPlayer p,BlockPos pos,String key,Room r){
        var t=r.data;
        int target=signTarget(t,r.index,pos,key);
        var room=new Room(t,OrbitalStation.center(t,target),target,false,false);
        var type=OrbitalStation.type(t,target);
        var label=type.equals(OrbitalAnnex.TYPE)?Component.literal(OrbitalAnnex.name(t,target,p.getLanguage().startsWith("en"))):
                Orbital.item(type).getDescription();
        p.displayClientMessage(Component.literal("§b"+(target+1)+" · §f").append(label)
            .append(" · "+room.pressure(p.serverLevel())),true);
    }

    private static void operate(ServerPlayer p,BlockPos pos,String key,Room r){
        var t=r.data;
        if(key.equals("orb_rack_aire")||key.equals("orb_valvula")){
            if(r.ship){tell(p,"Cápsula · revisá el O₂ de la pechera antes del descenso.");return;}
            var hand=p.getMainHandItem();
            if(hand.is(Orbital.item("filtro"))&&!hand.isEmpty()&&t.getInt(r.filter())<=Integer.MAX_VALUE-Gear.FILTER_SECONDS){
                hand.shrink(1);
                Book.inc(t,r.filter(),Gear.FILTER_SECONDS);
                Book.get(p.server).setDirty();p.getInventory().setChanged();
                tell(p,"Filtro instalado · "+t.getInt(r.filter())+" s de filtración.");
            }else{
                tell(p,r.pressure(p.serverLevel())+" · O₂ "+t.getInt(r.oxygen())+
                    " · filtro "+t.getInt(r.filter())+" s · clic con repuesto");
            }
            return;
        }
        if(key.equals("orb_rack_viveres")){
            locker(p,pos,r,"Víveres del módulo");return;
        }
        // Las bahías guardan carga incluso si hay una máquina en la sala.
        // En la esclusa, antes abrían el diagnóstico EVA en lugar del armario.
        boolean iss=!r.moon&&!r.ship;
        if(iss&&OrbitalStation.modern(t)&&(key.startsWith("orb_modulo")||key.equals("orb_marca_iss"))){
            sign(p,pos,key,r);return;
        }
        if(iss&&key.equals("orb_ranura")){
            locker(p,pos,r,"Carga del módulo");return;
        }
        // El panel de datos sigue dando acceso a la carga si se sustituye el mueble.
        if(key.equals("orb_rack_datos")&&p.isShiftKeyDown()&&t.contains("locker_"+r.id())){
            locker(p,pos,r,"Carga del módulo");return;
        }
        if(key.equals("orb_baliza_lunar")||key.equals("orb_toma_rover")||key.equals("orb_cupula_lunar")||key.equals("orb_ventana_lunar")){
            var site=Book.site(t);boolean sun=Moon.sun(p.level().getGameTime(),site.getX(),site.getZ(),site.getY());
            tell(p,(sun?"Día lunar":"Noche lunar")+" · Cápsula "+site.toShortString()+" · "+t.getInt("baseFE")+" FE");return;
        }
        var level=p.serverLevel();
        // El análisis de muestras y el enlace de radio tienen su propia lectura.
        // El monitor de datos sigue dando acceso al banco o la consola de la sala.
        var type=OrbitalStation.type(t,r.index);
        if(iss&&(key.equals("orb_rack_circuito")||key.equals("orb_rack_ciencias")&&type.equals("iss_reciclaje"))){
            tell(p,r.pressure(level)+" · O₂ "+t.getInt("issO2")+" · CO₂ "+t.getInt("co2ISS")+
                " · filtro "+t.getInt("issFilter")+" s");return;
        }
        boolean science=key.equals("orb_rack_ciencias")||key.equals("orb_rack_muestras");
        boolean radio=key.equals("orb_rack_enlace");
        boolean chart=key.equals("orb_rack_orbita");
        // Sólo la carta del núcleo controla la misión y sólo la sala de radio
        // controla su antena. Desde los demás módulos se consulta telemetría.
        boolean readOnly=iss&&(science||radio&&!type.equals("iss_radio")||chart&&r.index!=0);
        var local=r.station();
        // El teclado es el único punto de mando de la colonia. Los rótulos y
        // paneles secundarios (también los de partidas antiguas) sólo informan.
        if(!readOnly&&local!=null&&level.hasChunkAt(local)&&level.getBlockEntity(local) instanceof Machine m
            &&!m.kind().equals("terminal_lunar")
            &&DEVICES.contains(m.kind())&&m.team.equals(Worlds.team(p))&&m.allowed(p)&&level.mayInteract(p,local)){
            if(p.distanceToSqr(Vec3.atCenterOf(local))<=64){
                m.refresh(p);
                NetworkHooks.openScreen(p,m,local);
                return;
            }
            if(!radio&&!chart){tell(p,"Acercate a la consola · "+local.toShortString());return;}
        }
        if(key.equals("orb_ranura")||key.equals("revision")){
            locker(p,pos,r,"Carga del módulo");return;
        }
        if(chart){
            tell(p,(Worlds.sun(p.level().getGameTime())?"Sol":"Eclipse")+" · ISS "+t.getInt("issFE")+
                " FE · Dragon "+(t.getBoolean("dragon")?"acoplada":"sin acoplar"));return;
        }
        if(science){
            tell(p,"RV-01 · "+t.getInt("samples")+"/3 muestras · "+(t.getBoolean("informe")?"Informe validado":"Informe pendiente"));return;
        }
        if(radio){
            tell(p,(t.getBoolean("signal")?"Enlace activo":"Sin enlace")+" · Repetidores "+t.getInt("repetidor")+" · "+t.getInt("satFE")+" FE");return;
        }
        int count=t.getInt(r.moon?"modules":"rooms");
        tell(p,"Módulo "+(r.index+1)+"/"+count+" · "+r.pressure(level)+
            " · "+t.getInt(r.power())+" FE · O₂ "+t.getInt(r.oxygen())+
            (key.equals("orb_rack_datos")&&t.contains("locker_"+r.id())?" · Mayús + clic para ver la carga":""));
    }

    // Un armario por módulo en el mismo dato persistente del equipo. Un solo menú
    // abierto por armario evita que dos copias de inventario sobrescriban cambios.
    private static void locker(ServerPlayer p,BlockPos pos,Room r,String title){
        String id="locker_"+r.id();
        for(var viewer:p.server.getPlayerList().getPlayers()){
            if(viewer.containerMenu instanceof ChestMenu menu&&menu.getContainer() instanceof Locker open
                &&open.data==r.data&&open.id.equals(id)){
                tell(p,"Armario en uso · "+viewer.getScoreboardName());return;
            }
        }
        var container=new Locker(p,pos,r.data,id);
        p.openMenu(new SimpleMenuProvider((window,inventory,user)->
            new ChestMenu(MenuType.GENERIC_9x1,window,inventory,container,1),Component.literal(title+" "+(r.index+1))));
    }
    private static final class Locker extends SimpleContainer {
        final String id;
        final CompoundTag data;
        final ServerLevel level;
        final String team;
        final BlockPos pos;
        final net.minecraft.world.level.block.Block block;
        Locker(ServerPlayer p,BlockPos pos,CompoundTag data,String id){
            super(9);
            this.data=data;this.id=id;this.pos=pos.immutable();team=Worlds.team(p);level=p.serverLevel();
            block=level.getBlockState(pos).getBlock();
            var items=NonNullList.withSize(9,ItemStack.EMPTY);
            ContainerHelper.loadAllItems(data.getCompound(id),items);
            for(int i=0;i<9;i++)setItem(i,items.get(i));
            addListener(c->{
                for(int i=0;i<9;i++)items.set(i,c.getItem(i));
                if(c.isEmpty())data.remove(id);
                else data.put(id,ContainerHelper.saveAllItems(new CompoundTag(),items));
                Book.get(level.getServer()).setDirty();
            });
        }
        @Override public boolean stillValid(Player player){
            return player.level()==level&&player.isAlive()&&!player.isSpectator()&&team.equals(Worlds.team(player))
                &&player.distanceToSqr(Vec3.atCenterOf(pos))<=64&&level.getBlockState(pos).is(block)
                &&level.mayInteract(player,pos);
        }
    }
}
