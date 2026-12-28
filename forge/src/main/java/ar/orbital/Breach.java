package ar.orbital;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

/** Presión local de los módulos de la ISS, guardada con los datos del equipo. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class Breach {
    private Breach(){}
    private static final int CAPACITY=400, VENT_TICKS=80, FILL_TICKS=60, PUMP_FE=10;
    private static final String LEAKS="issLeaks", CHECKS="issChecks";
    private static final double SPEED=.24;
    private static final class Pull {
        final BlockPos hole;
        int tick;
        Pose previous;
        Vec3 velocity=Vec3.ZERO;
        Pull(BlockPos pos){hole=pos.immutable();}
    }
    private static final Map<ServerPlayer,Pull> impulses=new WeakHashMap<>();

    static boolean pulling(ServerPlayer p){
        var pull=impulses.get(p);
        return pull!=null&&p.tickCount-pull.tick<=2&&!held(p);
    }
    static boolean crawling(ServerPlayer p){
        var pull=impulses.get(p);
        return pull!=null&&pull.previous!=null&&pulling(p);
    }
    private static boolean held(ServerPlayer p){
        return !p.isAlive()||p.isPassenger()||p.isSleeping()||p.isSpectator()||p.getAbilities().flying
            ||p.getPersistentData().contains("moGrip")||CabinInteraction.wallAnchor(p)!=null;
    }
    @SubscribeEvent
    public static void release(TickEvent.PlayerTickEvent e){
        if(e.phase==TickEvent.Phase.START&&e.player instanceof ServerPlayer p&&impulses.containsKey(p)
            &&(p.level().dimension()!=Orbital.ORBIT||!pulling(p)))clearImpulse(p);
    }
    static boolean pressurized(CompoundTag t,int i){
        return !t.contains(LEAKS)||!t.getCompound(LEAKS).contains(Integer.toString(i));
    }
    static boolean isolated(CompoundTag t,int i){
        return !pressurized(t,i)&&t.getCompound(LEAKS).getCompound(Integer.toString(i)).getBoolean("isolated");
    }
    static void inspect(CompoundTag t,int i){
        if(i<0||i>=t.getInt("rooms"))return;
        if(!t.contains(CHECKS))t.put(CHECKS,new CompoundTag());
        t.getCompound(CHECKS).putBoolean(Integer.toString(i),true);
    }
    // Una extensión nueva comparte la bomba de los demás módulos, pero parte
    // del vacío. No simular una descompresión ni descontar otra vez el aire.
    static void commission(CompoundTag t,int room,BlockPos valve){
        if(!t.contains(LEAKS))t.put(LEAKS,new CompoundTag());
        var empty=new CompoundTag();
        empty.putLong("at",valve.asLong());
        empty.putBoolean("isolated",true);
        t.getCompound(LEAKS).put(Integer.toString(room),empty);
        inspect(t,room);
    }
    // Se confirma el cambio al final del tick. Una rotura cancelada no abre una fuga.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void broken(BlockEvent.BreakEvent event){changed(event.getLevel(),event.getPos());}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent event){changed(event.getLevel(),event.getPos());}
    private static void changed(LevelAccessor level,BlockPos pos){
        if(!(level instanceof ServerLevel l)||l.dimension()!=Orbital.ORBIT)return;
        var teams=Book.get(l.getServer()).teams;
        for(String key:teams.getAllKeys()){
            var t=teams.getCompound(key);
            if(!OrbitalStation.modern(t))continue;
            inspect(t,OrbitalStation.roomAt(t,pos));
            for(Direction side:Direction.values())inspect(t,OrbitalStation.roomAt(t,pos.relative(side)));
        }
    }

    // Si falta una hoja, el siguiente mamparo operativo delimita la zona de
    // emergencia. No atravesar sectores descargados ni confundirlos con daños.
    private static Set<Integer> zone(ServerLevel l,CompoundTag t,int start){
        var rooms=new LinkedHashSet<Integer>();
        var pending=new ArrayDeque<Integer>();
        rooms.add(start);pending.add(start);
        while(!pending.isEmpty()){
            int room=pending.remove();
            for(int child=1;child<t.getInt("rooms");child++){
                int parent=OrbitalStation.parent(t,child);
                if(parent!=room&&child!=room)continue;
                int other=parent==room?child:parent;
                if(rooms.contains(other))continue;
                var gate=OrbitalStation.gate(t,child);
                var facing=OrbitalStation.direction(t,child);
                var across=facing.getClockWise();
                if(!l.hasChunkAt(gate.relative(across,-2))||!l.hasChunkAt(gate.relative(across,2))
                    ||Bulkhead.present(l,gate,facing))continue;
                rooms.add(other);pending.add(other);
            }
        }
        return rooms;
    }

    /** La tripulación equipada puede acceder a un módulo evacuado para repararlo. */
    static boolean canOpen(ServerLevel l,BlockPos gate,Player p){
        if(l.dimension()!=Orbital.ORBIT)return true;
        var teams=Book.get(l.getServer()).teams;
        for(String key:teams.getAllKeys()){
            var t=teams.getCompound(key);
            if(!t.contains(LEAKS)||!OrbitalStation.modern(t))continue;
            for(int i=1;i<t.getInt("rooms");i++){
                if(!gate.equals(OrbitalStation.gate(t,i)))continue;
                var affected=new ArrayList<CompoundTag>();
                boolean leaving=false;
                for(int side:new int[]{i,OrbitalStation.parent(t,i)}){
                    var rooms=zone(l,t,side);
                    boolean vacuum=false;
                    for(int room:rooms){
                        if(pressurized(t,room))continue;
                        var damage=t.getCompound(LEAKS).getCompound(Integer.toString(room));
                        boolean running=damage.getBoolean("open")?damage.getInt("air")>0:
                            damage.getBoolean("isolated")&&t.getInt("issO2")>=CAPACITY&&t.getInt("issFE")>=PUMP_FE;
                        if(running){
                            p.displayClientMessage(Component.literal(damage.getBoolean("open")
                                ?"§cFuga en curso · esperá el aislamiento":"§ePresurizando · revisá O₂ y energía"),true);
                            return false;
                        }
                        vacuum=true;
                        affected.add(damage);
                    }
                    if(!vacuum)continue;
                    leaving|=rooms.contains(OrbitalStation.roomAt(t,p.blockPosition()));
                    if(!perimeterClosed(l,t,rooms,false)){
                        p.displayClientMessage(Component.literal("§eCerrá el otro paso de emergencia antes de abrir"),true);
                        return false;
                    }
                }
                if(affected.isEmpty())return true;
                // Una mochila agotada no autoriza entrar al vacío, pero tampoco
                // debe dejar encerrado al operario que vuelve de una reparación.
                if(p.isCreative()||Gear.eva(p)&&(leaving||p instanceof ServerPlayer crew&&Airlock.ready(crew))){
                    // El acceso de reparación vuelve a cerrar el mamparo al terminar
                    // el paso. También permite salir si la bomba se quedó sin energía.
                    for(var damage:affected){
                        damage.putInt("pass",80);
                        damage.remove("isolated");
                    }
                    Book.get(l.getServer()).setDirty();
                    p.displayClientMessage(Component.literal("§eISS · Paso de emergencia sin presión · cierre en 4 s"),false);
                    return true;
                }
                p.displayClientMessage(Component.literal("§cSector sin presión · equipá un EVA con O₂, batería y filtro"),true);
                return false;
            }
        }
        return true;
    }
    private static boolean perimeterClosed(ServerLevel l,CompoundTag t,Set<Integer> rooms,boolean close){
        boolean closed=true;
        for(int child=1;child<t.getInt("rooms");child++){
            if(rooms.contains(child)==rooms.contains(OrbitalStation.parent(t,child)))continue;
            var gate=OrbitalStation.gate(t,child);
            var facing=OrbitalStation.direction(t,child);
            if(!Bulkhead.closed(l,gate,facing)){
                if(close)Bulkhead.close(l,gate,facing);
                closed=false;
            }
        }
        return closed;
    }

    static void clearImpulse(ServerPlayer p){
        var pull=impulses.remove(p);
        if(pull==null||pull.previous==null||p.getForcedPose()!=Pose.SWIMMING)return;
        p.setForcedPose(null);
        // Dentro de una abertura todavía puede faltar altura. Minecraft recupera
        // la postura normal en el primer tick libre, sin desplazar al jugador.
        if(p.isAlive()&&p.getPose()==Pose.SWIMMING
            &&p.level().noCollision(p,p.getDimensions(pull.previous).makeBoundingBox(p.position())))
            p.setPose(pull.previous);
    }
    private static void releaseAt(ServerLevel l,BlockPos hole){
        if(impulses.isEmpty())return;
        for(var p:l.players()){
            var pull=impulses.get(p);
            if(pull!=null&&pull.hole.equals(hole))clearImpulse(p);
        }
    }

    static void tick(ServerLevel l,String team,CompoundTag t,long time){
        if(l==null||!OrbitalStation.modern(t))return;
        CompoundTag leaks=t.contains(LEAKS)?t.getCompound(LEAKS):null;
        CompoundTag checks=t.contains(CHECKS)?t.getCompound(CHECKS):null;
        boolean dirty=false;
        for(int room=0;room<t.getInt("rooms");room++){
            // Respaldo ante explosiones o comandos. Se escalona una inspección por
            // segundo y por sector, sin recorrer el grafo de compartimentos.
            boolean periodic=(time+team.hashCode()+room*7L)%20==0;
            if(!periodic&&leaks==null&&checks==null)continue;
            String id=Integer.toString(room);
            var damage=leaks!=null&&leaks.contains(id)?leaks.getCompound(id):null;
            boolean scan=periodic||checks!=null&&checks.contains(id);
            if((damage==null&&!scan)||!OrbitalStation.loaded(l,t,room))continue;
            if(scan){
                if(checks!=null)checks.remove(id);
                var hole=OrbitalStation.breach(l,t,room);
                OrbitalAnnexSurvey.sample(t,room,hole,time);
                if(hole!=null){
                    if(leaks==null){leaks=new CompoundTag();t.put(LEAKS,leaks);}
                    if(damage==null){
                        damage=new CompoundTag();
                        damage.putInt("air",Math.min(CAPACITY,Math.max(0,t.getInt("issO2"))));
                        leaks.put(id,damage);
                    }
                    if(!damage.getBoolean("open")){
                        damage.putBoolean("open",true);
                        damage.remove("isolated");
                        damage.remove("fill");
                        damage.remove("pass");
                        if(room==0)t.putBoolean("seal",false);
                        if(damage.getInt("air")>0)sound(l,hole,"leak",1.10f);
                        for(var p:l.players())if(!p.isSpectator()&&OrbitalStation.roomAt(t,p.blockPosition())==room){
                            String action=CabinInteraction.wallAnchor(p)!=null?"Cable mural tenso":"Usá el anclaje mural";
                            p.displayClientMessage(Component.literal("§cFuga · "+action+" §7· "+hole.toShortString()),true);
                        }
                        dirty=true;
                    }
                    if(!damage.contains("at")||damage.getLong("at")!=hole.asLong()){
                        if(damage.contains("at"))releaseAt(l,BlockPos.of(damage.getLong("at")));
                        damage.putLong("at",hole.asLong());
                        dirty=true;
                    }
                }else if(damage!=null&&damage.getBoolean("open")){
                    releaseAt(l,BlockPos.of(damage.getLong("at")));
                    damage.putBoolean("open",false);
                    damage.remove("isolated");
                    dirty=true;
                }
            }
            if(damage==null)continue;
            int pass=damage.getInt("pass");
            if(pass>0){
                dirty=true;
                if(pass>1){damage.putInt("pass",pass-1);continue;}
                damage.remove("pass");
            }
            // Romper un mamparo después del cierre invalida el aislamiento.
            // El perímetro secundario protege a los demás módulos, pero para
            // bombear de nuevo hay que restaurar el mamparo del sector.
            if(scan||!damage.getBoolean("isolated")||!damage.getBoolean("open")){
                var rooms=zone(l,t,room);
                boolean closed=perimeterClosed(l,t,rooms,true)&&rooms.size()==1;
                if(closed!=damage.getBoolean("isolated")){
                    damage.putBoolean("isolated",closed);
                    dirty=true;
                }
            }
            var hole=BlockPos.of(damage.getLong("at"));
            int air=damage.getInt("air");
            if(damage.getBoolean("open")){
                if(air<=0)continue;
                int lost=Math.min(Math.min(air,CAPACITY/VENT_TICKS),Math.max(0,t.getInt("issO2")));
                if(lost>0){
                    vent(l,t,room,hole,air);
                    Book.inc(t,"issO2",-lost);
                }
                damage.putInt("air",t.getInt("issO2")>0?air-lost:0);
                if(damage.getInt("air")==0)releaseAt(l,hole);
                dirty=true;
                continue;
            }
            // issO2 incluye las cabinas. La bomba redistribuye el saldo restante
            // sin cobrar dos veces la misma pérdida y sin reemplazar bloques.
            if(!damage.getBoolean("isolated")||t.getInt("issFE")<PUMP_FE)continue;
            int step=damage.getInt("fill")+1;
            int fill=Math.min(CAPACITY,air+step*CAPACITY/FILL_TICKS-(step-1)*CAPACITY/FILL_TICKS);
            if(t.getInt("issO2")<fill)continue;
            if(fill==CAPACITY&&!scan&&OrbitalStation.breach(l,t,room)!=null){inspect(t,room);continue;}
            if(step==1)sound(l,hole,"vent",.6f);
            Book.inc(t,"issFE",-PUMP_FE);
            damage.putInt("fill",step);
            damage.putInt("air",fill);
            dirty=true;
            if(fill==CAPACITY){
                leaks.remove(id);
                if(room==0)t.putBoolean("seal",OrbitalStation.sealed(l,t,0));
                tell(l,t,room,"§aISS · Presión recuperada");
            }
        }
        if(checks!=null&&checks.isEmpty())t.remove(CHECKS);
        if(leaks!=null&&leaks.isEmpty())t.remove(LEAKS);
        if(dirty)Book.get(l.getServer()).setDirty();
    }

    private static void sound(ServerLevel l,BlockPos at,String key,float volume){
        l.playSound(null,at,Orbital.sounds.get(key).get(),SoundSource.BLOCKS,volume,1f);
    }
    private static void tell(ServerLevel l,CompoundTag t,int room,String message){
        for(var p:l.players())if(!p.isSpectator()&&OrbitalStation.roomAt(t,p.blockPosition())==room)
            p.displayClientMessage(Component.literal(message),true);
    }
    private static void vent(ServerLevel l,CompoundTag t,int room,BlockPos hole,int air){
        var target=Vec3.atCenterOf(hole);
        var origin=Vec3.atCenterOf(OrbitalStation.center(t,room).above(2));
        Vec3 normal=outward(l,t,room,hole);
        Vec3 axis=normal!=null?normal:target.subtract(origin).normalize();
        double pressure=air/(double)CAPACITY;
        double strength=Math.min(1,(CAPACITY-air+5)/40.0)*Math.sqrt(pressure);
        drawCrew(l,t,room,hole,target,normal,strength);
        var rng=l.getRandom();
        for(int n=0;n<1+(int)(pressure*3);n++){
            var scatter=new Vec3(rng.nextDouble()-.5,rng.nextDouble()-.5,rng.nextDouble()-.5);
            Vec3 from=target.subtract(axis.scale(.5+rng.nextDouble()*1.65)).add(scatter.scale(.9));
            Vec3 v=target.subtract(from).normalize().scale(.15+.34*strength);
            l.sendParticles(ParticleTypes.CLOUD,from.x,from.y,from.z,0,v.x,v.y,v.z,1);
            if(n==0){
                Vec3 plume=target.add(axis.scale(.4));
                Vec3 jet=axis.scale(.1+.32*strength).add(scatter.scale(.09));
                l.sendParticles(ParticleTypes.POOF,plume.x,plume.y,plume.z,0,jet.x,jet.y,jet.z,1);
            }
        }
    }

    // En un hueco de la pared la normal es ortogonal al panel. El vector radial
    // del módulo, que sale inclinado en los extremos, no permite cruzar un vano de 1×1.
    private static Vec3 outward(ServerLevel l,CompoundTag t,int room,BlockPos hole){
        if(!l.getBlockState(hole).getCollisionShape(l,hole).isEmpty())return null;
        for(var side:Direction.values()){
            var in=hole.relative(side.getOpposite());
            var out=hole.relative(side);
            if(!l.hasChunkAt(in)||!l.hasChunkAt(out))continue;
            if(OrbitalStation.roomAt(t,in)!=room||OrbitalStation.roomAt(t,out)>=0)continue;
            if(!l.getBlockState(in).getCollisionShape(l,in).isEmpty()||!l.getBlockState(out).getCollisionShape(l,out).isEmpty())continue;
            return Vec3.atLowerCornerOf(side.getNormal());
        }
        return null;
    }

    private static Vec3 tether(ServerPlayer p,Vec3 velocity){
        var n=p.getPersistentData();
        return n.contains("moAnchor")?Microgravity.tether(p.position(),velocity,BlockPos.of(n.getLong("moAnchor"))):velocity;
    }
    private static Vec3 limit(Vec3 v,double max){
        return v.lengthSqr()>max*max?v.normalize().scale(max):v;
    }

    private static void drawCrew(ServerLevel l,CompoundTag t,int room,BlockPos hole,Vec3 target,Vec3 normal,double strength){
        for(var p:l.players()){
            var pull=impulses.get(p);
            boolean following=pull!=null&&pull.hole.equals(hole);
            if(held(p)){
                if(following)clearImpulse(p);
                continue;
            }
            Vec3 delta=target.subtract(p.getBoundingBox().getCenter());
            // La posición de los pies puede estar fuera antes de que cruce el torso.
            if(OrbitalStation.roomAt(t,p.blockPosition())!=room&&(!following||delta.lengthSqr()>9))continue;
            if(!following){
                clearImpulse(p);
                pull=new Pull(hole);
                impulses.put(p,pull);
            }
            pull.tick=p.tickCount;
            if(normal!=null&&delta.lengthSqr()<=3*3&&p.getForcedPose()==null){
                var body=p.getDimensions(Pose.SWIMMING);
                if(body.width<1&&body.height<1&&l.noCollision(p,body.makeBoundingBox(p.position()))){
                    pull.previous=p.getPose();
                    p.setForcedPose(Pose.SWIMMING);
                    p.setPose(Pose.SWIMMING);
                    delta=target.subtract(p.getBoundingBox().getCenter());
                }
            }
            // El servidor recibe posiciones del jugador, pero su velocidad local
            // puede volver a cero entre paquetes. Integrar el impulso previo evita
            // perder la aceleración y deja las colisiones en manos de Entity.move.
            var v=following?pull.velocity:p.getDeltaMovement();
            boolean near=normal!=null&&pull.previous!=null;
            if(near){
                double gap=delta.dot(normal);
                Vec3 cross=delta.subtract(normal.scale(gap));
                // Primero centra el cuerpo, luego lo impulsa por el eje del hueco.
                // Solo se entrega la deriva al verificar que el cuerpo cruzó por completo.
                double clear=normal.y<0?2.1:.86;
                if(gap<=-clear&&cross.lengthSqr()<.25&&l.noCollision(p,p.getBoundingBox())){
                    double speed=Math.min(SPEED,v.dot(normal));
                    clearImpulse(p);
                    if(speed>0)Microgravity.eject(p,normal.scale(speed));
                    continue;
                }
                double speed=SPEED*(.61+.39*strength);
                if(cross.lengthSqr()>.10*.10)speed=Math.min(speed,Math.max(0,(gap-.92)*.5));
                Vec3 flow=normal.scale(speed).add(limit(cross.scale(.44),.19));
                v=v.lerp(limit(flow,SPEED),.68);
            }else{
                Vec3 flow=delta.normalize().scale(.23*strength);
                v=v.lerp(flow,.28);
            }
            // Entity.move resuelve todas las colisiones durante el movimiento normal.
            pull.velocity=tether(p,limit(v,SPEED));
            p.setDeltaMovement(pull.velocity);
            p.hurtMarked=true;
            p.fallDistance=0;
        }
    }
}
