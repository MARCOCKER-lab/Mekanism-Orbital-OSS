package ar.orbital;

import mekanism.api.*;
import mekanism.api.security.*;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.integration.energy.forgeenergy.ForgeStrictEnergyHandler;
import mekanism.common.util.UnitDisplayUtils;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.util.NonNullConsumer;
import net.minecraftforge.fluids.FluidUtil;
import java.util.*;

public final class Machine extends BlockEntity implements MenuProvider,IConfigurable,ISecurityObject,mekanism.common.tile.interfaces.IBoundingBlock {
    public int getCurrentRedstoneLevel(){return signal();}
    public int getRedstoneLevel(){return signal();}
    public boolean supportsUpgrades(){return upgrades.enabled();}
    public mekanism.common.tile.component.TileComponentUpgrade getComponent(){return upgrades.component();}
    public void recalculateUpgrades(Upgrade upgrade){sync();}
    public boolean isOffsetCapabilityDisabled(Capability<?> token,Direction side,Vec3i offset){
        // Los bloques de volumen del reflector no son puertos de energía.
        return kind().equals("parabola")&&(token==ForgeCapabilities.ENERGY||token==Capabilities.STRICT_ENERGY);
    }
    public <T> LazyOptional<T> getOffsetCapabilityIfEnabled(Capability<T> token,Direction side,Vec3i offset){
        return isOffsetCapabilityDisabled(token,side,offset)?LazyOptional.empty():getCapability(token,side);
    }
    final Stores store=new Stores(this);
    final Upgrades upgrades=new Upgrades(this);
    long receivedAt,lastTune=Long.MIN_VALUE,tuneUntil;
    String tuneNote="";
    CompoundTag lastTuning;
    private CompoundTag lastRoutes;
    boolean recoverRadio;
    String recipe="",status="En espera",vehicle="",mission="",team="",ownerName="",info="";
    String[] display=new String[0];
    int progress,heat,countdown,work,flight,service,wear,heavyCycles,lightCycles,dragonCycles;
    boolean loop,paused,live,locked;
    UUID owner,operator;
    CompoundTag state=new CompoundTag();
    private final Map<Capability<?>,LazyOptional<?>> values=new HashMap<>();
    private record Face(Capability<?> token,Direction side){}
    private record Link(LazyOptional<?> source,LazyOptional<?> view){}
    private final Map<Face,Link> links=new HashMap<>();
    public Machine(BlockPos pos,BlockState s){super(Orbital.MACHINE.get(),pos,s);makeCaps();}
    private <T> void expose(Capability<T> token,T value){
        values.put(token,LazyOptional.of(()->value));
    }
    private void makeCaps(){
        // Todos los equipos con panel permiten recargar el traje y reponer filtros.
        if(!kind().startsWith("puerto_")){
            expose(ForgeCapabilities.ENERGY,store.power);
            // El cable escucha esta capacidad directamente y recibe la invalidación de la cara.
            expose(Capabilities.STRICT_ENERGY,new ForgeStrictEnergyHandler(store.power));
        }
        if(!kind().equals("parabola")&&!kind().startsWith("puerto_")){
            expose(ForgeCapabilities.ITEM_HANDLER,store.io);
            if(store.liquids.getTanks()>0)expose(ForgeCapabilities.FLUID_HANDLER,store.liquids);
            expose(Capabilities.GAS_HANDLER,store.gases);
        }
        expose(Capabilities.CONFIGURABLE,this);
        expose(Capabilities.SECURITY_OBJECT,this);
        expose(Capabilities.OWNER_OBJECT,this);
    }
    Machine connected(){
        if(level==null||!kind().startsWith("puerto_"))return null;
        var feed=LunarFeed.path(this);
        if(feed!=null)return feed.core(this);
        for(var slot:Frames.slots(kind())){
            var pos=worldPosition.subtract(slot.relative());
            if(!level.hasChunkAt(pos)||!(level.getBlockEntity(pos) instanceof Machine core)||!core.kind().equals(slot.core()))continue;
            if(!team.isEmpty()&&!core.team.isEmpty()&&!team.equals(core.team))continue;
            if(slot.core().equals("nucleo")&&!Frames.offset(core,"nucleo",slot.local()).equals(slot.relative()))continue;
            return core;
        }
        return null;
    }
    // Una cara se puede aislar sin invalidar el almacén compartido por las otras.
    // Forge no propaga por sí solo la invalidación de un LazyOptional a lazyMap.
    private <T> LazyOptional<T> link(Capability<T> token,Direction side,LazyOptional<T> source){
        return link(token,side,source,null);
    }
    private <T> LazyOptional<T> link(Capability<T> token,Direction side,LazyOptional<T> source,Machine lunar){
        Face face=new Face(token,side);
        Link old=links.get(face);
        if(old!=null&&old.source==source&&old.view.isPresent())return old.view.cast();
        LazyOptional<T> view=source.lazyMap(handler->lunar==null?SideConfig.wrap(this,token,side,handler):
            LunarFeed.bridge(this,lunar,token,side));
        if(view.isPresent()){
            Link current=new Link(source,view);
            links.put(face,current);
            NonNullConsumer<LazyOptional<T>> close=ignored->view.invalidate();
            view.addListener(ignored->{
                links.remove(face,current);
                if(source.isPresent())source.removeListener(close);
            });
            source.addListener(close);
        }
        if(old!=null)old.view.invalidate();
        return view;
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> token,Direction side){
        if(isRemoved()||values.isEmpty())return LazyOptional.empty();
        if(token!=ForgeCapabilities.ENERGY&&token!=Capabilities.STRICT_ENERGY&&token!=ForgeCapabilities.ITEM_HANDLER&&token!=ForgeCapabilities.FLUID_HANDLER&&token!=Capabilities.GAS_HANDLER)
            return values.containsKey(token)?values.get(token).cast():super.getCapability(token,side);
        if(token==Capabilities.STRICT_ENERGY&&!UnitDisplayUtils.EnergyUnit.FORGE_ENERGY.isEnabled())return LazyOptional.empty();
        if(side!=null&&!SideConfig.enabled(this,token,side))return LazyOptional.empty();
        if(kind().startsWith("puerto_")){
            boolean right=switch(kind()){
                case "puerto_fe"->token==ForgeCapabilities.ENERGY||token==Capabilities.STRICT_ENERGY;
                case "puerto_fluido"->token==ForgeCapabilities.FLUID_HANDLER;
                case "puerto_gas"->token==Capabilities.GAS_HANDLER;
                case "puerto_datos"->token==ForgeCapabilities.ITEM_HANDLER;
                default->false;
            };
            if(!right)return LazyOptional.empty();
            var feed=LunarFeed.path(this);
            if(feed!=null){
                Machine desk=feed.face(side)?feed.core(this):null;
                return link(token,side,desk==null?LazyOptional.empty():desk.getCapability(token,feed.rear()),desk);
            }
            Machine core=connected();
            // El reactor comparte el modo de cada cara con sus puertos exteriores.
            // Los puertos antiguos de la plataforma conservan su aislamiento individual.
            return link(token,side,core==null?LazyOptional.empty():core.getCapability(token,core.kind().equals("nucleo")?side:null));
        }
        if(!values.containsKey(token))return LazyOptional.empty();
        LazyOptional<T> source=values.get(token).cast();
        return side==null?source:link(token,side,source);
    }
    public void invalidateCaps(){
        super.invalidateCaps();
        var old=List.copyOf(values.values());
        values.clear();
        old.forEach(LazyOptional::invalidate);
        List.copyOf(links.values()).forEach(link->link.view.invalidate());
    }
    public void reviveCaps(){super.reviveCaps();if(values.isEmpty())makeCaps();}
    public UUID getOwnerUUID(){return owner;}
    public void setOwnerUUID(UUID id){owner=id;setChanged();}
    public String getOwnerName(){return ownerName;}
    public SecurityMode getSecurityMode(){return locked?SecurityMode.PRIVATE:SecurityMode.PUBLIC;}
    public void setSecurityMode(SecurityMode m){locked=m!=SecurityMode.PUBLIC;setChanged();}
    public InteractionResult onRightClick(Player p){
        if(p instanceof ServerPlayer sp){
            Machine core=kind().startsWith("puerto_")?connected():this;
            var feed=LunarFeed.path(this);
            if(feed!=null&&core!=null){
                boolean en=sp.getLanguage().startsWith("en");
                if(!core.allowed(sp))warn(sp,en?"Team access only":"Acceso reservado al equipo");
                else warn(sp,"M-01 · "+feed.t().getInt("baseFE")+" / "+LunarNight.capacity(feed.t())+" FE"+
                    (feed.t().getInt("nightMode")==4?(en?" · Hibernating":" · Hibernación"):""));
                return InteractionResult.SUCCESS;
            }
            warn(sp,core==null?"Puerto sin conectar":"Red · "+core.store.fe+" FE · "+core.status);
        }
        return InteractionResult.SUCCESS;
    }
    boolean toggleSide(Direction side){
        String k="off"+side.ordinal();
        boolean off=!state.getBoolean(k);
        state.putBoolean(k,off);
        invalidateSide(side,-1);
        sync();
        return off;
    }
    void invalidateSide(Direction side,int channel){
        links.entrySet().stream().filter(e->e.getKey().side==side
            &&(channel<0||SideConfig.channel(e.getKey().token)==channel)).map(e->e.getValue().view)
            .toList().forEach(LazyOptional::invalidate);
        if(level!=null){
            level.updateNeighborsAt(worldPosition,getBlockState().getBlock());
            var shape=Volumes.shape(kind());
            if(shape!=null&&!kind().equals("parabola"))
                shape.getPositions(worldPosition,getBlockState()).filter(level::hasChunkAt)
                    .forEach(pos->level.updateNeighborsAt(pos,level.getBlockState(pos).getBlock()));
            SideConfig.notifyPorts(this,side,channel);
            LunarFeed.changed(this,side,channel);
        }
    }
    public InteractionResult onSneakRightClick(Player p){
        if(p instanceof ServerPlayer sp&&allowed(p)&&p.pick(6,0,false) instanceof BlockHitResult hit){
            warn(sp,hit.getDirection()+(toggleSide(hit.getDirection())?" · aislada":" · conectada"));
        }
        return InteractionResult.SUCCESS;
    }
    String kind(){return ((Orbital.Device)getBlockState().getBlock()).type;}
    public AABB getRenderBoundingBox(){
        return switch(kind()){
            case "controlador"->new AABB(Frames.axis(this)).inflate(50,180,50);
            case "terminal_iss","terminal_nave"->new AABB(worldPosition).inflate(35);
            default->new AABB(worldPosition).inflate(6);
        };
    }
    void claim(Player p){
        owner=p.getUUID();ownerName=p.getScoreboardName();team=Worlds.team(p);locked=true;setChanged();
    }
    boolean allowed(Player p){
        return owner==null&&team.isEmpty()||p.getUUID().equals(owner)||team.equals(Worlds.team(p))||p.hasPermissions(2)||!locked;
    }
    void warn(ServerPlayer p,String msg){p.displayClientMessage(Component.literal("§bOrbital §8· §f"+msg),true);}
    public Component getDisplayName(){return getBlockState().getBlock().getName();}
    public AbstractContainerMenu createMenu(int i,Inventory inv,Player p){
        // El aviso general de bloque puede llegar un tick después de abrir el menú.
        if(p instanceof ServerPlayer sp&&sp.connection!=null&&(showsRoutes()||supportsUpgrades()||Frequencies.device(this)))sp.connection.send(getUpdatePacket());
        return new Panel(i,inv,this);
    }
    boolean service(ServerPlayer p,InteractionHand h){
        if(CabinInteraction.refill(p,this,h))return true;
        ItemStack held=p.getItemInHand(h);
        if(held.is(Orbital.item("paxel"))){
            MekCommands.inspect(p,this);return true;
        }
        if(!held.isEmpty()&&FluidUtil.interactWithFluidHandler(p,h,store.liquids))return true;
        return !held.isEmpty()&&Gear.charge(held,this,p);
    }
    void sound(String k,float volume,float pitch){
        if(supportsUpgrades()){
            volume=upgrades.volume(volume);
            if(volume<=0)return;
        }
        var source=kind().equals("controlador")&&state.contains("padAxis")&&Set.of("vent","start","engine","lock","settle","winch","motor","scan").contains(k)
            ?Frames.axis(this).south(7):worldPosition;
        level.playSound(null,source,Orbital.sounds.get(k).get(),SoundSource.BLOCKS,volume,pitch);
    }
    void refresh(ServerPlayer p){
        if(owner==null&&(team.isEmpty()||team.equals(Worlds.team(p))))claim(p);
        Frequencies.opened(this,p);
        display=Worlds.summary(this);
        sync();
    }
    void sync(){
        setChanged();
        if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    boolean former(){return kind().equals("laminador");}
    boolean redstoneControl(){return !Plans.jobs(kind()).isEmpty();}
    boolean blocked(){
        if(store.redstone==0)return false;
        boolean high=store.redstone==1;
        if(!former())return level.hasNeighborSignal(worldPosition)!=high;
        var pos=new BlockPos.MutableBlockPos();
        for(var contact:Volumes.contacts(this)){
            pos.setWithOffset(worldPosition,contact.offset());
            if(level.hasChunkAt(pos)&&level.hasSignal(pos,contact.face()))return !high;
        }
        return high;
    }
    private void form(){
        if(level.getGameTime()%20==0)store.refillLegacy();
        if(work!=0||level.getGameTime()%5!=0)return;
        var next=store.forming();
        if(next==null)return;
        if(blocked()){stop("En espera · redstone");return;}
        if(store.fe<upgrades.cost(next)){stop("Sin energía");return;}
        if(!store.insert(new ItemStack(Orbital.item(next.id()),next.count()),true)){stop("Vaciá la salida");return;}
        if(!store.missing(next.needs()).isEmpty())return;
        String error=begin(next,null);
        if(!error.isEmpty())stop(error);else sync();
    }
    int signal(){return !vehicle.isEmpty()?15:work>0?1+(int)(13L*progress/work):0;}
    void press(ServerPlayer p,String action){
        if(!allowed(p))return;
        // La consulta por radio es privada y no debe volver a sincronizar el bloque con todos los vecinos.
        if(action.startsWith("remote/")){RemotePanel.press(this,p,action);return;}
        try {
            if(action.startsWith("upgrade/")){upgrades.press(p,action);return;}
            if(action.startsWith("side/")){SideConfig.press(this,p,action);return;}
            if(action.startsWith("sync/")||action.startsWith("tune/")){Frequencies.press(this,p,action);return;}
            if(action.equals("lock")&&p.getUUID().equals(owner)){locked=!locked;warn(p,locked?"Solo equipo":"Acceso público");return;}
            if(action.equals("ejectItems")&&store.canEject()){store.eject=!store.eject;return;}
            if(action.equals("rs+")||action.equals("rs-")){
                if(redstoneControl())store.redstone=(store.redstone+(action.equals("rs+")?1:2))%3;
                return;
            }
            if(former()&&(action.equals("loop")||action.equals("pause")||action.startsWith("make/")||action.startsWith("fill/")))return;
            if(action.equals("loop")){loop=!loop;return;}
            if(action.equals("pause")){paused=!paused;return;}
            if(action.startsWith("build/")){
                String group=action.substring(6);
                if(group.equals("torre_mk2")||group.equals("kit_retorno")){
                    String error=BoosterShop.install(this,p,group);
                    status=error.isEmpty()?(group.equals("torre_mk2")?"Torre Mk2 instalada":"Kit de retorno instalado"):error;
                    warn(p,status);return;
                }
                if(!Frames.groups(this).contains(group))return;
                String err=Frames.check(this,group,p);
                if(group.equals("radio")&&err.isEmpty()){
                    err=Frequencies.sync(this,p,Math.max(1,state.getInt("frequency")));
                    if(err.isEmpty()){warn(p,"Red sincronizada · "+state.getInt("frequency"));return;}
                }
                warn(p,err.isEmpty()?group+" completa":err);return;
            }
            if(action.startsWith("fill/")){
                if(work>0||countdown>0||flight>0||service>0||state.getBoolean("away")||!vehicle.isEmpty()){warn(p,"Ocupado · "+status);return;}
                Plans.Job j=BoosterShop.job(this,Plans.get(kind(),action.substring(5)));
                if(j==null||j.needs().isEmpty())return;
                int moved=loadInputs(p,j);
                String missing=store.missing(j.needs());
                status=missing.isEmpty()?"Insumos listos":missing;
                if(moved>0)sound("click",.33f,1);
                if(!missing.isEmpty())warn(p,missing);
                return;
            }
            if(action.startsWith("make/")){
                if(work>0||countdown>0||flight>0||service>0||state.getBoolean("away")||!vehicle.isEmpty()){warn(p,"Ocupado · "+status);return;}
                Plans.Job j=Plans.get(kind(),action.substring(5));
                if(j==null)return;
                String err=begin(j,p);
                if(!err.isEmpty()){status=err;warn(p,err);}
                return;
            }
            if(action.equals("collect")){
                if(!store.collect(p.getInventory()))warn(p,"Inventario lleno · el resto quedó en la salida");
                p.containerMenu.broadcastChanges();
                return;
            }
            if(Worlds.actions(this).contains(action))Worlds.action(this,p,action);
        }finally{refresh(p);}
    }
    // Solo mueve las unidades faltantes. El servidor valida receta, acceso y ventana abierta.
    int loadInputs(ServerPlayer p,Plans.Job job){
        var inv=p.getInventory();
        int moved=transferInputs(job,inv.items,store.inventory);
        if(moved>0){inv.setChanged();p.containerMenu.broadcastChanges();setChanged();}
        return moved;
    }
    static int transferInputs(Plans.Job job,List<ItemStack> source,net.minecraftforge.items.ItemStackHandler dest){
        int moved=0;
        for(var e:job.needs().entrySet()){
            int left=e.getValue();
            var item=Orbital.item(e.getKey());
            for(int i=0;i<27;i++){
                var ready=dest.getStackInSlot(i);
                if(ready.is(item)&&Stores.material(ready))left-=ready.getCount();
            }
            for(var stack:source){
                if(left<=0)break;
                if(!stack.is(item)||!Stores.material(stack))continue;
                int n=Math.min(left,stack.getCount());
                var offer=stack.copyWithCount(n);
                for(int i=0;i<27&&!offer.isEmpty();i++)offer=dest.insertItem(i,offer,false);
                int taken=n-offer.getCount();
                stack.shrink(taken);moved+=taken;left-=taken;
            }
        }
        return moved;
    }
    String begin(Plans.Job j,ServerPlayer p){
        if(work>0||countdown>0||flight>0||service>0||state.getBoolean("away")||!vehicle.isEmpty())return "Plataforma ocupada";
        if(blocked())return "En espera · redstone";
        j=BoosterShop.job(this,j);
        String error=Frames.structure(this,j);
        if(!error.isEmpty())return error;
        if(j.vehicle()){
            error=Frames.clear(this,j.mode().equals("linea"));if(!error.isEmpty())return error;
            error=Launch.prepare(this,j.id());if(!error.isEmpty())return error;
        }
        // Un multiplicador de velocidad extremo puede pedir más FE por tick que todo el depósito.
        if(upgrades.cost(j)>upgrades.capacity())return "Consumo mayor que la capacidad · quitá velocidad o agregá energía";
        if(j.mode().equals("reactor")){
            if(store.gas[1]<2000||store.gas[2]<1000)return "Faltan 2000 H2 y 1000 CO2";
            if(heat>88)return "Enfriando el reactor";
            store.gas[1]-=2000;store.gas[2]-=1000;
        }else{
            String falta=store.missing(j.needs());if(!falta.isEmpty())return falta;
            if(!store.pay(j.needs()))return "Revisá las entradas";
        }
        if(j.vehicle()){
            BoosterShop.reserve(this,j);
            Launch.reserve(this,j.id());
        }
        if(p!=null)operator=p.getUUID();
        // La duración queda fijada al reservar el lote. Los efectos siguen el progreso real.
        recipe=j.id();progress=0;work=upgrades.ticks(j);status="En curso";live=true;
        WorkshopEffects.start(this);setChanged();return "";
    }
    void stop(String why){
        if(live||!status.equals(why)){live=false;status=why;sync();}
    }
    ServerPlayer pilot(){
        return operator==null?null:level.getServer().getPlayerList().getPlayer(operator);
    }
    static void tick(Level l,BlockPos pos,BlockState bs,Machine m){
        long time=l.getGameTime();
        m.upgrades.tick();
        if(m.store.eject&&time%10==0)m.store.ejectOutput();
        if(m.former()){m.store.charge();m.form();}
        else if(l.getGameTime()%20==0&&(m.kind().equals("banco")||m.store.compact()))m.store.refillLegacy();
        if(m.store.dirty&&time%10==0){m.store.dirty=false;m.sync();}
        if(m.heat>0&&time%20==0){m.heat--;m.setChanged();}
        if(m.recoverRadio&&m.kind().equals("controlador")&&!m.team.isEmpty()&&time%20==0){
            if(!Frequencies.device(m)||m.state.contains("frequency"))m.recoverRadio=false;
            else if(Frequencies.sync(m,null,1).isEmpty())m.recoverRadio=false;
        }
        if(time%20==0&&m.showsRoutes()&&!m.team.isEmpty()){
            var view=m.routeSnapshot();
            if(!view.equals(m.lastRoutes)){m.lastRoutes=view;m.sync();}
        }
        if(m.countdown>0||m.flight>0||m.mission.equals("luna")&&m.state.getBoolean("away")){Launch.tick(m);return;}
        if(m.service>0){Launch.maintain(m);return;}
        if(time%20==0){
            Frequencies.tick(m);
            if(m.kind().startsWith("terminal")||m.kind().equals("cultivos")||m.kind().equals("banco_energia")||m.kind().equals("planta_lunar"))
                Worlds.facility(m);
            WorkshopEffects.facility(m,time);
            // Device.getTicker reserva un tick mínimo al plato y excluye los puertos.
            if(!m.team.isEmpty()){
                String[] s=Worlds.summary(m);
                if(!Arrays.equals(s,m.display)){m.display=s;m.sync();}
            }
        }
        var j=BoosterShop.job(m,Plans.current(m.kind(),m.recipe,m.work));
        if(j==null)return;
        if(m.work==0){
            if(!m.former()&&time%20==0&&m.loop&&!m.paused&&!j.vehicle()&&!m.blocked()){
                String reason=m.begin(j,null);
                if(!reason.isEmpty())m.stop(reason);else m.sync();
            }
            return;
        }
        if((m.paused&&!m.former())||m.blocked()){m.stop("Pausa · mando o redstone");return;}
        if(time%10==0||!m.live||m.progress+1==m.work){
            if(!m.live&&time%10!=0)return;
            String err=Frames.structure(m,j);
            if(!err.isEmpty()){m.stop(err);return;}
            if(j.vehicle()&&!l.getEntitiesOfClass(Player.class,new AABB(Frames.axis(m).above()).inflate(4,0,4).expandTowards(0,50,0),p->!p.isSpectator()).isEmpty()){
                m.stop("Despejá el eje A");return;
            }
        }
        if(j.mode().equals("reactor")&&(m.store.fluid[0]>Stores.LIQUID-500||m.store.gas[3]>Stores.GAS-1000||m.heat>88)){m.stop("Salida o calor al límite");return;}
        if(j.mode().equals("fundidor")&&m.store.fluid[0]>Stores.LIQUID-250){m.stop("Salida de agua llena");return;}
        boolean standard=!j.vehicle()&&!Set.of("reactor","fundidor").contains(j.mode());
        if(standard&&m.progress+1==m.work&&!m.store.insert(new ItemStack(Orbital.item(j.id()),j.count()),true)){m.stop("Vaciá la salida");return;}
        int cost=m.upgrades.cost(j);
        if(m.kind().equals("compactador")&&l.dimension()==Orbital.MOON&&m.store.fe<cost&&!m.team.isEmpty()){
            var colony=Book.data(m);
            int amount=cost-m.store.fe;
            if(colony.getBoolean("camp")&&colony.getInt("nightMode")==0&&pos.distSqr(Book.site(colony).north(12))<36&&colony.getInt("baseFE")>=120000+amount){
                Book.inc(colony,"baseFE",-amount);m.store.fe+=amount;
            }
        }
        if(!m.consume(cost)){m.stop("Falta energía · "+cost+" FE/t");return;}
        boolean refresh=!m.live||time%10==0;
        m.live=true;m.progress++;
        m.status=j.vehicle()?Launch.phase(m):"Fabricando · "+m.recipe;
        if(j.mode().equals("portico"))Launch.workshopSound(m);
        else if(j.mode().equals("linea"))RecoveryAudio.falconAssembly(m);
        else if(!j.vehicle())WorkshopEffects.tick(m);
        if(j.mode().equals("portico")&&m.progress==3600)Worlds.award(m.pilot(),"costura");
        if(m.progress>=m.work){
            if(j.vehicle()){
                m.vehicle=j.id();m.loop=false;m.state.putUUID("vehicle",UUID.randomUUID());
                BoosterShop.clear(m);
                if(j.mode().equals("portico"))Worlds.award(m.pilot(),"cohete");
            }else if(j.mode().equals("reactor")){
                m.store.gas[3]+=1000;m.store.fluid[0]+=500;m.heat+=12;
            }else if(j.mode().equals("fundidor"))m.store.fluid[0]+=250;
            else m.store.insert(new ItemStack(Orbital.item(j.id()),j.count()),false);
            m.progress=0;m.work=0;m.live=false;m.status=j.vehicle()?"Lista para carga":"Terminado";
            WorkshopEffects.finish(m);refresh=true;
        }
        if(refresh)m.sync();
    }
    boolean consume(int cost){
        if(store.fe<cost)return false;
        store.fe-=cost;setChanged();return true;
    }
    void drop(){
        DragonAccess.abort(this);
        DragonRecovery.cancelAssembly(this);
        upgrades.drop();
        Containers.dropItemStack(level,worldPosition.getX(),worldPosition.getY(),worldPosition.getZ(),store.battery.getStackInSlot(0));
        for(int i=0;i<36;i++)Containers.dropItemStack(level,worldPosition.getX(),worldPosition.getY(),worldPosition.getZ(),store.inventory.getStackInSlot(i));
        var j=BoosterShop.job(this,Plans.current(kind(),recipe,work));
        if(work>0&&j!=null)j.needs().forEach((k,n)->Containers.dropItemStack(level,worldPosition.getX(),worldPosition.getY(),worldPosition.getZ(),new ItemStack(Orbital.item(k),n)));
    }
    void common(CompoundTag t){
        t.putInt("rsControl",store.redstone);t.putBoolean("ejectItems",store.eject);
        t.putString("recipe",recipe);t.putString("vehicle",vehicle);t.putString("status",status);t.putString("mission",mission);
        t.putString("info",info);t.putString("display",String.join("\n",display));
        t.putInt("progress",progress);t.putInt("work",work);t.putInt("heat",heat);
        t.putInt("countdown",countdown);t.putInt("flight",flight);t.putInt("service",service);
        t.putBoolean("live",live);t.putBoolean("loop",loop);t.putBoolean("pause",paused);t.putBoolean("locked",locked);
        t.putInt("fe",store.fe);t.putIntArray("gas",store.gas.clone());t.putIntArray("fluid",store.fluid.clone());
    }
    private boolean showsRoutes(){
        return switch(kind()){
            case "controlador","terminal_iss","terminal_nave","terminal_lunar","reciclador","esclusa"->true;
            default->false;
        };
    }
    // La misión pertenece al equipo. Sólo se publica lo necesario para el panel y los modelos.
    private CompoundTag routeSnapshot(){
        var view=new CompoundTag();
        if(!(level instanceof ServerLevel sl)||team.isEmpty())return view;
        var data=Book.get(sl.getServer()).teams.getCompound(team);
        if(kind().equals("terminal_lunar")){
            if(sl.dimension()==Orbital.MOON&&data.getBoolean("camp"))view.putInt("baseCapacity",LunarNight.capacity(data));
            return view;
        }
        boolean support=kind().equals("reciclador")||kind().equals("esclusa");
        if((support||kind().equals("terminal_iss"))&&sl.dimension()==Orbital.ORBIT&&data.getBoolean("iss_centro")){
            // La energía actual ya viaja con Worlds.summary. Sólo falta la capacidad de esta red.
            view.putInt("issCapacity",1200000*(1+data.getInt("powerSets")));
        }
        if(support)return view;
        YardVisualSync.add(this,data,view);
        view.putBoolean("camp",data.getBoolean("camp"));
        view.putBoolean("auto",data.getBoolean("auto"));
        if(kind().equals("controlador")){
            view.putBoolean("crewMoon",BoosterRecovery.completed(data));
            for(String key:List.of("sinAuto","signal","returned"))view.putBoolean(key,data.getBoolean(key));
            for(String key:List.of("ch4","repetidor","iss","issFilter"))view.putInt(key,data.getInt(key));
        }else{
            view.putBoolean("directLanded",data.getBoolean("directLanded"));
            if(data.contains("directSite",Tag.TAG_LONG))view.putLong("directSite",data.getLong("directSite"));
            view.putBoolean("dragonDocked",data.getBoolean("dragon")&&!data.hasUUID("flight_dragon_craft"));
            if(kind().equals("terminal_iss")){
                // El progreso de los siete envíos base no cuenta las ampliaciones ni distingue las alas.
                view.putInt("rooms",data.getInt("rooms"));
                view.putBoolean("visit",data.getBoolean("visit"));
                if(data.contains("dragonHatch"))view.putLong("dragonHatch",data.getLong("dragonHatch"));
            }
            view.putBoolean("travelling",data.getBoolean("travelling"));
        }
        return view;
    }
    public CompoundTag getUpdateTag(){
        var t=new CompoundTag();common(t);
        upgrades.syncTag(t);
        store.sides.save(t);
        var stages=new CompoundTag();
        if(state.contains("padAxis"))stages.putLong("padAxis",state.getLong("padAxis"));
        if(kind().equals("terminal_lunar")&&state.contains("dockLift"))stages.putLong("dockLift",state.getLong("dockLift"));
        if(kind().equals("terminal_lunar")&&state.contains("dockOrigin"))stages.putLong("dockOrigin",state.getLong("dockOrigin"));
        if(kind().equals("controlador"))stages.putBoolean("autoFlight",state.contains("remoteDesk"));
        // Forge pide esta etiqueta durante la propia carga del sector.
        // Buscar otra terminal aquí puede bloquear la cola de chunks del servidor.
        if(level instanceof ServerLevel&&Frequencies.device(this)){
            if(lastTuning!=null)stages.merge(lastTuning);
            stages.putInt("frequency",state.getInt("frequency"));
        }
        if(showsRoutes())stages.merge(routeSnapshot());
        if(kind().equals("controlador")){
            BoosterRecovery.snapshot(this,stages);
            stages.putInt("transfer",state.getInt("transfer"));
            for(String key:List.of("first","pair","soloA","soloB","compact","compactFalcon","away"))stages.putBoolean(key,state.getBoolean(key));
        }
        for(Direction face:Direction.values()){
            String key="off"+face.ordinal();
            if(state.getBoolean(key))stages.putBoolean(key,true);
        }
        if(!stages.isEmpty())t.put("state",stages);
        return t;
    }
    public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    protected void saveAdditional(CompoundTag t){
        super.saveAdditional(t);common(t);upgrades.save(t);store.save(t);
        t.put("state",state);t.putString("team",team);t.putString("name",ownerName);
        if(owner!=null)t.putUUID("owner",owner);if(operator!=null)t.putUUID("operator",operator);
    }
    public void load(CompoundTag t){
        // Primero las mejoras. El límite de carga puede superar la capacidad base.
        super.load(t);lastTuning=null;upgrades.load(t);store.load(t);
        if(level!=null&&level.isClientSide)receivedAt=level.getGameTime();
        state=t.getCompound("state");team=t.getString("team");ownerName=t.getString("name");
        owner=t.hasUUID("owner")?t.getUUID("owner"):null;operator=t.hasUUID("operator")?t.getUUID("operator"):null;
        recoverRadio=!state.contains("frequency")&&(!t.getString("vehicle").isEmpty()||t.getInt("work")>0);
        recipe=t.getString("recipe");vehicle=t.getString("vehicle");mission=t.getString("mission");status=t.getString("status");
        info=t.getString("info");display=t.getString("display").split("\n");
        progress=t.getInt("progress");work=t.getInt("work");heat=t.getInt("heat");
        countdown=t.getInt("countdown");flight=t.getInt("flight");service=t.getInt("service");
        live=t.getBoolean("live");loop=t.getBoolean("loop");paused=t.getBoolean("pause");locked=t.getBoolean("locked");
    }
}
