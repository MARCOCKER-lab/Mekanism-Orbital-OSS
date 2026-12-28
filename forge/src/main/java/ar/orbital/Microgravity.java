package ar.orbital;

import java.util.Map;
import java.util.WeakHashMap;
import mekanism.common.Mekanism;
import mekanism.common.base.KeySync;
import mekanism.common.item.gear.ItemMekaSuitArmor;
import mekanism.common.item.interfaces.IJetpackItem;
import mekanism.common.item.interfaces.IJetpackItem.JetpackMode;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

/** Movimiento orbital con la física y las colisiones del jugador vanilla. */
final class Microgravity {
    private static final String LEASE="moOrbitMayFly",DRIFT="moOrbitalDrift";
    private static final Map<ServerPlayer,State> sent=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> input=new WeakHashMap<>(),burned=new WeakHashMap<>();
    private static final int FORWARD=1,BACK=2,LEFT=4,RIGHT=8,UP=16,DOWN=32,BRAKE=UP|DOWN,KEYS=63,PUSH_OFF=64,RESYNC=128;
    static final int CABLE_LENGTH=12;
    private static final double MAX=.32,THRUST=.028,BRAKING=.04;
    private enum Drive { NONE,EVA,JETPACK,MEKASUIT }
    private record Keys(int bits){}

    private record State(int player,boolean cabin,boolean held,boolean pulling,boolean crawling,
                         BlockPos cable,Vec3 velocity,Drive drive){
        void write(FriendlyByteBuf b){
            b.writeVarInt(player);
            b.writeByte((cabin?1:0)|(held?2:0)|(pulling?4:0)|(cable!=null?8:0)|
                        (crawling?16:0)|(velocity!=null?32:0)|(drive.ordinal()<<6));
            if(cable!=null)b.writeBlockPos(cable);
            if(velocity!=null)b.writeDouble(velocity.x).writeDouble(velocity.y).writeDouble(velocity.z);
        }
        static State read(FriendlyByteBuf b){
            int id=b.readVarInt(),bits=b.readUnsignedByte();
            return new State(id,(bits&1)!=0,(bits&2)!=0,(bits&4)!=0,(bits&16)!=0,
                (bits&8)!=0?b.readBlockPos():null,
                (bits&32)!=0?new Vec3(b.readDouble(),b.readDouble(),b.readDouble()):null,
                Drive.values()[bits>>>6]);
        }
    }

    static void init(){
        Wire.CHANNEL.messageBuilder(State.class,3,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(State::write).decoder(State::read)
            .consumerMainThread((msg,ctx)->Controls.receive(msg)).add();
        // El cliente solo envía teclas. Una ráfaga en el mismo tick no puede
        // sumar impulsos ni cobrar varias maniobras.
        Wire.CHANNEL.messageBuilder(Keys.class,4,NetworkDirection.PLAY_TO_SERVER)
            .encoder((msg,b)->b.writeByte(msg.bits)).decoder(b->new Keys(b.readUnsignedByte()))
            .consumerMainThread((msg,ctx)->{
                var p=ctx.get().getSender();
                var state=p==null?null:sent.get(p);
                // Si el cliente perdió la cabina, volver a enviar el estado real
                // al final del tick. No repetir maniobras ni aplicar velocidades.
                if(state!=null&&msg.bits==RESYNC)sent.remove(p);
                else if(state!=null&&state.held&&msg.bits==PUSH_OFF)pushOff(p);
                else if(state!=null&&state.velocity!=null&&state.drive!=Drive.NONE&&(msg.bits&~KEYS)==0)
                    input.put(p,msg.bits);
            }).add();
        MinecraftForge.EVENT_BUS.addListener(Microgravity::dimension);
        MinecraftForge.EVENT_BUS.addListener(Microgravity::logout);
        MinecraftForge.EVENT_BUS.addListener(Microgravity::respawn);
    }

    private static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            sent.remove(p);
            release(p);
            clearDrift(p);
            Breach.clearImpulse(p);
            if(event.getTo()!=Orbital.ORBIT){
                p.getPersistentData().remove("moOutside");
                restore(p);
            }
        }
    }
    private static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            sent.remove(p);
            input.remove(p);burned.remove(p);
            Breach.clearImpulse(p);
            restore(p);
        }
    }
    private static void respawn(PlayerEvent.Clone event){
        if(event.getOriginal() instanceof ServerPlayer old&&event.getEntity() instanceof ServerPlayer p){
            sent.remove(old);
            release(old);release(p);
            clearDrift(old);clearDrift(p);
            if(old.getPersistentData().getBoolean(LEASE)){
                p.getPersistentData().putBoolean(LEASE,true);
                restore(p);
            }
        }
    }

    // El servidor permite flotar solo mientras dura la microgravedad. No se
    // activa el vuelo creativo ni se retiran permisos anteriores de otro mod.
    static void permission(ServerPlayer p){
        if(!p.isAlive()||p.level().dimension()!=Orbital.ORBIT){
            if(p.getPersistentData().contains(DRIFT))clearDrift(p);
        }
        boolean orbital=p.connection!=null&&p.level().dimension()==Orbital.ORBIT&&p.isAlive()&&!p.isPassenger()
            &&!p.isSleeping()&&!p.isSpectator()&&!p.isCreative();
        if(!orbital){restore(p);return;}
        var a=p.getAbilities();
        if(!a.mayfly){
            p.getPersistentData().putBoolean(LEASE,true);
            a.mayfly=true;
            a.flying=false;
            p.onUpdateAbilities();
        }else if(a.flying&&p.getPersistentData().getBoolean(LEASE)){
            a.flying=false;
            p.onUpdateAbilities();
        }
    }

    private static void restore(ServerPlayer p){
        var n=p.getPersistentData();
        if(!n.getBoolean(LEASE))return;
        n.remove(LEASE);
        if(p.isCreative()||p.isSpectator())return;
        var a=p.getAbilities();
        a.mayfly=false;a.flying=false;
        if(p.connection!=null)p.onUpdateAbilities();
    }

    // Consultar solo la geometría. Worlds.air consume las reservas del equipo.
    static boolean cabin(ServerPlayer p){return cabin(p,p.blockPosition());}
    static boolean cabin(ServerPlayer p,BlockPos at){
        if(p.level().dimension()!=Orbital.ORBIT)return false;
        var teams=Book.get(p.server).teams;
        var own=Worlds.team(p);
        if(teams.contains(own)&&cabin(teams.getCompound(own),at))return true;
        // Un visitante también puede recorrer la cabina. Esto no le concede
        // acceso a las máquinas ni a las reservas de la otra tripulación.
        for(String key:teams.getAllKeys()){
            if(key.equals(own))continue;
            var data=teams.getCompound(key);
            if(Math.abs(at.getX()-data.getInt("x"))<=16L*Math.max(1,data.getInt("rooms"))&&cabin(data,at))return true;
        }
        return false;
    }
    private static boolean cabin(CompoundTag data,BlockPos at){
        if(data.getBoolean("travelling")&&Habitat.inside(at,Book.ship(data)))return true;
        if(OrbitalStation.modern(data))return OrbitalStation.roomAt(data,at)>=0;
        int count=data.getInt("rooms");
        if(count<=0)return false;
        var center=Book.iss(data);
        int i=Math.max(0,Math.min(count-1,Math.floorDiv(at.getZ()-center.getZ()+3,6)));
        return Habitat.inside(at,center.south(6*i));
    }

    private static boolean free(Player p){
        return p.level().dimension()==Orbital.ORBIT&&p.isAlive()&&!p.isPassenger()&&!p.isSleeping()
            &&!p.isSpectator()&&!p.getAbilities().flying&&!p.isFallFlying()&&!p.isInWater()&&!p.isInLava();
    }

    static Vec3 drift(ServerPlayer p){
        var t=p.getPersistentData().getCompound(DRIFT);
        return new Vec3(t.getDouble("x"),t.getDouble("y"),t.getDouble("z"));
    }
    private static void remember(ServerPlayer p,Vec3 v){
        var t=new CompoundTag();
        t.putDouble("x",v.x);t.putDouble("y",v.y);t.putDouble("z",v.z);
        p.getPersistentData().put(DRIFT,t);
        p.setDeltaMovement(v);
    }
    static void clearDrift(ServerPlayer p){
        p.getPersistentData().remove(DRIFT);
        input.remove(p);
    }
    static void release(ServerPlayer p){
        var n=p.getPersistentData();
        n.remove("moGrip");n.remove("moAnchor");n.remove(CabinInteraction.WALL_ANCHOR);
    }
    // El pasamanos y el umbral ofrecen un apoyo real para frenar.
    static void stop(ServerPlayer p){
        clearDrift(p);
        Breach.clearImpulse(p);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked=true;p.fallDistance=0;
        sent.remove(p);
    }
    // Impulso único de brazos. La dirección y el alcance los valida el servidor.
    static boolean pushOff(ServerPlayer p){
        var data=p.getPersistentData();
        if(!free(p)||!data.contains("moGrip")||p.isShiftKeyDown())return false;
        var pos=BlockPos.of(data.getLong("moGrip"));
        if(p.distanceToSqr(Vec3.atCenterOf(pos))>16||!CabinInteraction.exteriorRail(p,pos))return false;
        data.remove("moGrip");
        input.remove(p);
        remember(p,p.getLookAngle().scale(.12));
        p.hurtMarked=true;p.fallDistance=0;
        sent.remove(p);
        return true;
    }
    static void eject(ServerPlayer p,Vec3 velocity){
        if(!free(p)||p.getPersistentData().contains("moGrip")||CabinInteraction.wallAnchor(p)!=null
            ||!Double.isFinite(velocity.lengthSqr()))return;
        var v=velocity.lengthSqr()>MAX*MAX?velocity.normalize().scale(MAX):velocity;
        var data=p.getPersistentData();
        if(data.contains("moAnchor"))v=tether(p.position(),v,BlockPos.of(data.getLong("moAnchor")));
        remember(p,v);
        p.hurtMarked=true;p.fallDistance=0;
        sent.remove(p);
        p.displayClientMessage(Component.literal("§eExpulsión al vacío · "+guidance(drive(p))),true);
    }

    // El rozamiento que Minecraft aplica al final del tick no interviene en
    // vacío. Al rozar una pared se pierde únicamente la componente normal.
    static Vec3 coast(Vec3 prior,Vec3 observed,boolean hitX,boolean hitY,boolean hitZ){
        var v=prior==null?observed:prior;
        return hitX||hitY||hitZ?new Vec3(hitX?0:v.x,hitY?0:v.y,hitZ?0:v.z):v;
    }
    // LivingEntity.aiStep descarta cada eje menor que 0,003. Guardamos esa
    // fracción hasta el próximo paso y la soltamos al frenar o chocar.
    static Vec3 accumulate(Vec3 v,Vec3 remainder){
        if(remainder==Vec3.ZERO)return v;
        return new Vec3(v.x==0?0:v.x+remainder.x,v.y==0?0:v.y+remainder.y,v.z==0?0:v.z+remainder.z);
    }
    static Vec3 fraction(Vec3 step){
        double x=Math.abs(step.x)<.003?step.x:0,y=Math.abs(step.y)<.003?step.y:0,z=Math.abs(step.z)<.003?step.z:0;
        return x==0&&y==0&&z==0?Vec3.ZERO:new Vec3(x,y,z);
    }
    private static boolean blocked(Player p,double x,double y,double z){
        return !p.level().noCollision(p,p.getBoundingBox().move(x,y,z));
    }
    private static Vec3 contact(Player p,Vec3 v,boolean horizontal,boolean vertical){
        // Un choque con la pared anterior no debe anular el primer impulso
        // que apunta en sentido contrario, ni frenar el eje tangencial.
        return coast(v,p.getDeltaMovement(),
                horizontal&&v.x!=0&&blocked(p,Math.copySign(.002,v.x),0,0),
                vertical&&v.y!=0&&blocked(p,0,Math.copySign(.002,v.y),0),
                horizontal&&v.z!=0&&blocked(p,0,0,Math.copySign(.002,v.z)));
    }
    private static Vec3 outside(ServerPlayer p,BlockPos cable){
        var n=p.getPersistentData();
        Vec3 old=n.contains(DRIFT)?drift(p):null;
        var v=old==null?p.getDeltaMovement():old;
        if(old==null&&v.lengthSqr()>MAX*MAX)v=v.normalize().scale(MAX);
        if(cable!=null)v=tether(p.position(),v,cable);
        v=contact(p,v,true,true);
        if(!v.equals(old))remember(p,v);
        else p.setDeltaMovement(v);
        return v;
    }

    private static ItemStack activePack(Player p){
        var stack=IJetpackItem.getActiveJetpack(p);
        if(!(stack.getItem() instanceof IJetpackItem pack)||!pack.canUseJetpack(stack)||
           pack.getJetpackMode(stack)==JetpackMode.DISABLED)return ItemStack.EMPTY;
        return stack;
    }
    private static Drive drive(ServerPlayer p){
        var stack=activePack(p);
        if(!stack.isEmpty())return stack.getItem() instanceof ItemMekaSuitArmor?Drive.MEKASUIT:Drive.JETPACK;
        return Gear.thrustReady(p)?Drive.EVA:Drive.NONE;
    }
    private static String guidance(Drive drive){
        return switch(drive){
            case EVA -> "Mochila EVA · Espacio + Mayús para frenar";
            case JETPACK,MEKASUIT -> "Jetpack · Espacio + Mayús para frenar";
            case NONE -> "Sin propulsión · necesitás batería EVA o un jetpack con H₂";
        };
    }
    private static boolean pay(ServerPlayer p){
        var stack=activePack(p);
        if(stack.isEmpty())return Gear.payThrust(p);
        var pack=(IJetpackItem)stack.getItem();
        var main=IJetpackItem.getPrimaryJetpack(p);
        if(!(main.getItem() instanceof IJetpackItem primary))return false;
        // CommonPlayerTickHandler paga el quemado nativo. Solo descontar aquí
        // si la maniobra lateral no había activado el motor de Mekanism.
        var nativeMode=IJetpackItem.getPlayerJetpackMode(p,primary.getJetpackMode(main),
            ()->Mekanism.keyMap.has(p.getUUID(),KeySync.ASCEND));
        if(nativeMode==JetpackMode.DISABLED)pack.useJetpackFuel(stack);
        p.getInventory().setChanged();
        return true;
    }
    static Vec3 accelerate(Vec3 v,double yaw,int keys){
        if((keys&~KEYS)!=0||keys==0)return v;
        if((keys&BRAKE)==BRAKE){
            double speed=v.length();
            return speed<=BRAKING?Vec3.ZERO:v.scale(1-BRAKING/speed);
        }
        int x=((keys&LEFT)!=0?1:0)-((keys&RIGHT)!=0?1:0);
        int z=((keys&FORWARD)!=0?1:0)-((keys&BACK)!=0?1:0);
        int y=((keys&UP)!=0?1:0)-((keys&DOWN)!=0?1:0);
        double a=Math.toRadians(yaw),c=Math.cos(a),s=Math.sin(a);
        var force=new Vec3(x*c-z*s,y,x*s+z*c);
        var result=v.add(force.normalize().scale(THRUST));
        return result.lengthSqr()>MAX*MAX?result.normalize().scale(MAX):result;
    }
    static boolean jet(ServerPlayer p,int keys){
        if(keys==0||(keys&~KEYS)!=0||!free(p)||p.getPersistentData().contains("moGrip")
             ||Breach.pulling(p)||Breach.crawling(p)||cabin(p)||burned.getOrDefault(p,-1)==p.tickCount)return false;
        var v=drift(p);
        var result=accelerate(v,p.getYRot(),keys);
        // La tensión ya se descontó de la deriva en outside(). Comparar
        // el impulso útil antes de cobrar por empujar contra el tope del cable.
        var data=p.getPersistentData();
        if(data.contains("moAnchor"))result=tether(p.position(),result,BlockPos.of(data.getLong("moAnchor")));
        if(result.distanceToSqr(v)<1e-12||!Double.isFinite(result.lengthSqr())||!pay(p))return false;
        burned.put(p,p.tickCount);
        remember(p,result);
        return true;
    }

    static void sync(ServerPlayer p,boolean enabled){
        var wall=CabinInteraction.wallAnchor(p);
        if(!enabled||!free(p)||p.connection==null){sent.remove(p);clearDrift(p);return;}
        var n=p.getPersistentData();
        boolean inside=cabin(p);
        if(inside&&(n.contains("moGrip")||n.contains("moAnchor"))){
            n.remove("moGrip");n.remove("moAnchor");
        }
        boolean held=n.contains("moGrip"),pull=Breach.pulling(p),crawl=Breach.crawling(p);
        var cable=n.contains("moAnchor")?BlockPos.of(n.getLong("moAnchor")):null;
        var keys=input.remove(p);
        Vec3 velocity=null;
        Drive drive=Drive.NONE;
        if(held||inside&&!pull&&!crawl)clearDrift(p);
        else if(!pull&&!crawl){
            velocity=outside(p,cable);
            if(keys!=null&&jet(p,keys))velocity=outside(p,cable);
            drive=drive(p);
        }
        // Dentro, la posición identifica el carrete del módulo sólo para el HUD.
        // El límite radial pertenece exclusivamente al cable exterior.
        BlockPos anchor=inside?wall:cable;
        var state=new State(p.getId(),inside,held,pull,crawl,anchor,velocity,drive);
        var old=sent.put(p,state);
        if(!state.equals(old)){
            Wire.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),state);
            if(held){p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;}
            if(velocity!=null&&old!=null&&(old.cabin||old.drive!=drive))
                p.displayClientMessage(Component.literal("§bÓrbita · "+guidance(drive)),true);
        }
    }

    // El rumbo depende solo del giro horizontal. Mirar una consola no inclina
    // el recorrido. Se limita la diagonal y se amortigua hasta reposo real.
    static Vec3 steer(Vec3 v,double yaw,double side,double forward,double vertical,boolean cabin){
        if(!cabin)return v;
        double length=Math.sqrt(side*side+forward*forward+vertical*vertical);
        Vec3 next;
        if(length<1e-5){
            next=v.scale(.35);
        }else{
            double a=Math.toRadians(yaw),sin=Math.sin(a),cos=Math.cos(a);
            double scale=1/Math.max(1,length),speed=.165*scale;
            var target=new Vec3((side*cos-forward*sin)*speed,vertical*.115*scale,
                                (side*sin+forward*cos)*speed);
            next=v.lerp(target,.52);
        }
        if(next.lengthSqr()<.000016)return Vec3.ZERO;
        return next.lengthSqr()>.24*.24?next.normalize().scale(.24):next;
    }

    // Durante una fuga sólo se puede maniobrar de costado. El freno y las
    // teclas nunca restan fuerza al tiro de aire.
    static Vec3 acrossFlow(Vec3 flow,Vec3 input){
        if(flow.lengthSqr()<1e-8||input.lengthSqr()==0)return flow;
        var axis=flow.normalize();
        var side=input.subtract(axis.scale(input.dot(axis))).scale(.55);
        double spare=Math.max(0,.24*.24-flow.lengthSqr());
        if(side.lengthSqr()>spare)side=side.normalize().scale(Math.sqrt(spare));
        return flow.add(side);
    }

    // El cable limita la componente radial sin cortar el movimiento tangencial.
    static Vec3 tether(Vec3 pos,Vec3 v,BlockPos cable){
        var ray=pos.subtract(Vec3.atCenterOf(cable));
        double distance=ray.length();
        if(distance<CABLE_LENGTH-.5)return v;
        var normal=ray.scale(1/distance);
        double radial=v.dot(normal);
        double tangential2=Math.max(0,v.lengthSqr()-radial*radial);
        // Aun con velocidad tangencial, el extremo del próximo paso debe
        // quedar sobre la esfera del cable, no sobre su plano tangente.
        double reach=Math.sqrt(Math.max(0,CABLE_LENGTH*CABLE_LENGTH-tangential2));
        double excess=radial-Math.max(-.16,reach-distance);
        return excess>0?v.subtract(normal.scale(excess)):v;
    }

    @Mod.EventBusSubscriber(modid=Orbital.MOD,value=Dist.CLIENT)
    public static final class Controls {
        private static State state;
        private static Vec3 requested=Vec3.ZERO;
        private static Vec3 drift;
        private static Vec3 remainder=Vec3.ZERO;
        private static boolean lowered,jumpDown;
        private static int inputTick=-1,consumed,missingTicks;
        private static void receive(State update){state=update;drift=update.velocity;}

        private static boolean active(Player p){
            return free(p);
        }
        private static int keys(net.minecraft.client.player.Input in){
            if(net.minecraft.client.Minecraft.getInstance().screen!=null)return 0;
            return (in.forwardImpulse>0?FORWARD:in.forwardImpulse<0?BACK:0)
                |(in.leftImpulse>0?LEFT:in.leftImpulse<0?RIGHT:0)
                |(in.jumping?UP:0)|(in.shiftKeyDown?DOWN:0);
        }
        private static void crouch(Player p,boolean crawl){
            if(crawl){
                if(p.getForcedPose()==null){
                    p.setForcedPose(Pose.SWIMMING);
                    p.setPose(Pose.SWIMMING);
                    lowered=true;
                }
            }else if(lowered){
                if(p.getForcedPose()==Pose.SWIMMING)p.setForcedPose(null);
                lowered=false;
            }
        }

        @SubscribeEvent
        public static void input(net.minecraftforge.client.event.MovementInputUpdateEvent event){
            var p=event.getEntity();
            if(!active(p)){
                inputTick=-1;state=null;drift=null;remainder=Vec3.ZERO;jumpDown=false;consumed=0;missingTicks=0;crouch(p,false);
                return;
            }
            var in=event.getInput();
            var current=state!=null&&state.player==p.getId()?state:null;
            // El paquete puede llegar mientras el cliente aún está durmiendo
            // o a bordo. Si se descartó, no esperar a que cambie de módulo.
            if(current!=null)missingTicks=0;
            else if(++missingTicks%20==2)Wire.CHANNEL.sendToServer(new Keys(RESYNC));
            crouch(p,current!=null&&current.crawling);
            double up=(in.jumping?1:0)-(in.shiftKeyDown?1:0);
            // Soltar la barra no enciende el propulsor al mantener la misma tecla.
            if(!in.jumping)consumed&=~UP;
            if(!in.shiftKeyDown)consumed&=~DOWN;
            Vec3 v=p.getDeltaMovement();
            if(current!=null&&current.held){
                v=Vec3.ZERO;
                consumed=keys(in)&BRAKE;
                if(!jumpDown&&in.jumping&&!in.shiftKeyDown&&net.minecraft.client.Minecraft.getInstance().screen==null)
                    Wire.CHANNEL.sendToServer(new Keys(PUSH_OFF));
            }else if(current!=null&&current.velocity!=null){
                // La orden autorizada llega del servidor. El rozamiento entre
                // dos ticks no altera el vector, pero un choque sí lo corta.
                v=contact(p,drift,p.horizontalCollision,p.verticalCollision);
                int mask=keys(in);
                if((mask&BRAKE)!=BRAKE)mask&=~consumed;
                if(mask!=0&&current.drive!=Drive.NONE)Wire.CHANNEL.sendToServer(new Keys(mask));
            }else if(current!=null&&current.pulling&&!current.crawling){
                v=acrossFlow(v,steer(Vec3.ZERO,p.getYRot(),in.leftImpulse,in.forwardImpulse,up,true));
            }else if(current!=null&&current.cabin&&!current.crawling){
                v=steer(v,p.getYRot(),in.leftImpulse,in.forwardImpulse,up,true);
            }
            if(current!=null&&!current.cabin&&current.cable!=null&&!current.held)v=tether(p.position(),v,current.cable);
            if(current!=null&&current.velocity!=null){
                drift=v;
                v=accumulate(v,remainder);
                remainder=fraction(v);
                if(remainder!=Vec3.ZERO)v=v.subtract(remainder);
            }else remainder=Vec3.ZERO;
            // El movimiento se integra una sola vez en LivingEntity.travel.
            // Shift sigue disponible para soltar un pasamanos e interactuar.
            in.leftImpulse=0;in.forwardImpulse=0;
            jumpDown=in.jumping;
            if(!p.isCreative())in.jumping=false;
            requested=v;inputTick=p.tickCount;
            p.fallDistance=0;
            p.setDeltaMovement(v);
        }

        @SubscribeEvent
        public static void hud(net.minecraftforge.client.event.RenderGuiEvent.Post event){
            var mc=net.minecraft.client.Minecraft.getInstance();
            if(state==null||mc.player==null||state.player!=mc.player.getId()||
                mc.options.hideGui||mc.options.renderDebug||mc.screen!=null||mc.player.isScoping()||!active(mc.player))return;
            if(state.cabin&&state.cable!=null){
                status(event,mc,"Anclaje mural · Mayús para soltar",false);
                return;
            }
            if(state.held){
                status(event,mc,state.cable==null?"Pasamanos · Sin cable EVA":"Pasamanos · Cable de "+CABLE_LENGTH+" m conectado",state.cable==null);
                return;
            }
            if(state.velocity==null)return;
            int speed=(int)Math.round(drift.length()*200);
            String motor=switch(state.drive){
                case EVA -> "EVA · "+Gear.THRUST_FE+" FE/impulso";
                case JETPACK -> "Jetpack";
                case MEKASUIT -> "MekaSuit";
                case NONE -> "Sin propulsión";
            };
            String motion=speed>0?"Deriva":"Reposo";
            boolean taut=false;
            if(state.cable!=null){
                int dm=(int)Math.round(mc.player.position().distanceTo(Vec3.atCenterOf(state.cable))*10);
                taut=dm>=CABLE_LENGTH*10;
                motion=taut?"Cable tenso · "+CABLE_LENGTH+" m":"Cable "+dm/10+","+(dm%10)+"/"+CABLE_LENGTH+" m";
            }
            String text=motion+" · "+speed/10+","+(speed%10)+" m/s · "+motor;
            status(event,mc,text,taut||state.drive==Drive.NONE);
        }
        private static void status(net.minecraftforge.client.event.RenderGuiEvent.Post event,
                                   net.minecraft.client.Minecraft mc,String text,boolean warning){
            int width=mc.font.width(text),x=(mc.getWindow().getGuiScaledWidth()-width)/2;
            var g=event.getGuiGraphics();
            g.fill(x-5,5,x+width+5,20,0xda101c23);
            g.drawString(mc.font,text,x,8,warning?0xffffc27a:0xff79f3c6,false);
        }

        // El doble toque para volar en creativo se conserva. Un toque sobre el
        // piso no debe sumar el salto terrestre al impulso vertical solicitado.
        @SubscribeEvent
        public static void jump(net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent event){
            if(event.getEntity() instanceof Player p&&p.level().isClientSide&&p.isLocalPlayer()&&
               p.tickCount==inputTick&&active(p))p.setDeltaMovement(requested);
        }
    }
}
