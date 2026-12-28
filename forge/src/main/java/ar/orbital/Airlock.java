package ar.orbital;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// La cámara se extiende hacia el alunizador. Las dos hojas de cada umbral se mueven juntas.
// gate 0 = reposo, 1 = acceso, 2 = ciclo con ambas puertas cerradas, 3 = salida.
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class Airlock {
    static final int INNER=3, OUTER=6, STEP=4, CLEAN=40, CYCLE=100;
    static final int ENTRY_TIMEOUT=160, EXIT_HOLD=12;
    static final String BOTTOM="orb_nodo_puerta", TOP="orb_admision";

    static BlockPos obstruction(ServerLevel l,BlockPos o){
        for(int z=4;z<=6;z++)for(int x=-1;x<=1;x++)for(int y=-1;y<=2;y++)
            if(!Habitat.natural(l,o.offset(x,y,z)))return o.offset(x,y,z);
        for(int z=4;z<=5;z++)if(!Habitat.natural(l,o.offset(0,3,z)))return o.offset(0,3,z);
        for(var p:l.getEntitiesOfClass(ServerPlayer.class,new AABB(o.offset(-1,0,3),o.offset(2,3,7)),p->!p.isSpectator()))
            return p.blockPosition();
        return null;
    }
    static void build(ServerLevel l,BlockPos o,String team){
        for(int z=4;z<=6;z++){
            var center=o.south(z);
            Habitat.paving(l,center,"orb_piso_guia",team);
            if(z==OUTER)Habitat.place(l,center.above(2),"orb_acceso",team);
            else{
                // Luminaria empotrada. Hay dos bloques de paso completamente libres.
                Habitat.place(l,center.above(3),"casco_iss",team);
                Habitat.overhead(l,center.above(2));
            }
            for(int x:new int[]{-1,1}){
                var wall=center.offset(x,0,0);
                Habitat.paving(l,wall,"orb_chasis",team);
                String jamb=x<0?"orb_izquierdo":"orb_derecho";
                Habitat.place(l,wall,z==6?jamb:"orb_valvula",team);
                Habitat.place(l,wall.above(),z==6?jamb:z==4?"orb_botonera":"orb_revestido",team);
                Habitat.place(l,wall.above(2),z==6?"orb_revestido":"casco_iss",team);
            }
        }
        Habitat.place(l,o.south(INNER).above(2),"orb_marca_m01",team);
        for(int z:new int[]{INNER,OUTER}){
            Habitat.place(l,o.south(z),BOTTOM,team);
            Habitat.place(l,o.south(z).above(),TOP,team);
        }
    }
    static boolean closed(Level l,BlockPos door){
        return l.getBlockState(door).is(Orbital.block(BOTTOM))&&l.getBlockState(door.above()).is(Orbital.block(TOP));
    }
    private static boolean loaded(Level l,BlockPos o){
        var chunks=l.getChunkSource();
        for(int x=(o.getX()-1)>>4;x<=((o.getX()+1)>>4);x++)
            for(int z=(o.getZ()+INNER)>>4;z<=((o.getZ()+OUTER)>>4);z++)
                if(!chunks.hasChunk(x,z))return false;
        return true;
    }
    static boolean sealed(Level l,BlockPos o){
        if(!loaded(l,o))return false;
        if(!closed(l,o.south(INNER))&&!closed(l,o.south(OUTER)))return false;
        for(int z=INNER;z<=OUTER;z++)for(int x=-1;x<=1;x++)for(int y=-1;y<=2;y++){
            if(x==0&&(y==0||y==1))continue;
            var pos=o.offset(x,y,z);
            if(l.getBlockState(pos).isCollisionShapeFullBlock(l,pos))continue;
            // Una cámara anterior tiene techo macizo a y=2. En las nuevas el
            // casco continúa por encima del par de paneles, incluso si se quitan.
            if(x==0&&y==2&&z>INNER&&z<OUTER&&l.getBlockState(pos.above()).isCollisionShapeFullBlock(l,pos.above()))continue;
            return false;
        }
        return true;
    }
    private static boolean inPassage(BlockPos pos,BlockPos o){
        int y=pos.getY()-o.getY(),z=pos.getZ()-o.getZ();
        return pos.getX()==o.getX()&&y>=0&&y<=1&&z>=INNER&&z<=OUTER;
    }
    // La reserva autónoma de la cámara cubre también un corte de energía durante la maniobra.
    static boolean shelter(CompoundTag t,BlockPos pos){
        return t.getBoolean("airlock")&&inPassage(pos,Book.site(t).north(12));
    }
    private static CompoundTag owner(ServerLevel l,BlockPos pos){
        var teams=Book.get(l.getServer()).teams;
        for(String key:teams.getAllKeys()){
            var t=teams.getCompound(key);
            if(shelter(t,pos))return t;
        }
        return null;
    }
    static CompoundTag find(ServerLevel l,BlockPos pos){
        var t=owner(l,pos);
        return t!=null&&sealed(l,Book.site(t).north(12))?t:null;
    }
    @SubscribeEvent public static void protect(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel l&&l.dimension()==Orbital.MOON&&!e.getPlayer().isCreative()
            &&(e.getState().is(Orbital.block(BOTTOM))||e.getState().is(Orbital.block(TOP)))
            &&owner(l,e.getPos())!=null)e.setCanceled(true);
    }
    @SubscribeEvent public static void protect(BlockEvent.EntityPlaceEvent e){
        if(!(e.getLevel() instanceof ServerLevel l)||l.dimension()!=Orbital.MOON)return;
        if(owner(l,e.getPos())!=null||e instanceof BlockEvent.EntityMultiPlaceEvent multi&&
            multi.getReplacedBlockSnapshots().stream().anyMatch(s->owner(l,s.getPos())!=null))e.setCanceled(true);
    }
    // Una puerta pudo cerrarse mientras la persona estaba desconectada en el umbral.
    @SubscribeEvent public static void rescue(PlayerEvent.PlayerLoggedInEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.level().dimension()!=Orbital.MOON||p.isSpectator())return;
        var l=p.serverLevel();var teams=Book.get(l.getServer()).teams;
        for(String key:teams.getAllKeys()){
            var t=teams.getCompound(key);
            if(!t.getBoolean("airlock"))continue;
            var o=Book.site(t).north(12);
            for(int z:new int[]{INNER,OUTER}){
                var door=o.south(z);
                if(!p.getBoundingBox().intersects(aperture(door))||!closed(l,door))continue;
                // Siempre dentro de la cámara. El ciclo vuelve a ser obligatorio para salir.
                for(int step:new int[]{1,2}){
                    var safe=Vec3.atBottomCenterOf(door.south(z==INNER?step:-step));
                    if(!l.noCollision(p,p.getBoundingBox().move(safe.subtract(p.position()))))continue;
                    p.teleportTo(safe.x,safe.y,safe.z);
                    indicate(p,"§bM-01 · tocá la puerta de destino para reanudar el ciclo");
                    return;
                }
            }
        }
    }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock e){
        var l=e.getLevel();
        if(l.dimension()!=Orbital.MOON)return;
        var pos=e.getPos();var s=l.getBlockState(pos);
        if(!s.is(Orbital.block(BOTTOM))&&!s.is(Orbital.block(TOP)))return;
        e.setCancellationResult(InteractionResult.sidedSuccess(l.isClientSide));
        e.setCanceled(true);
        if(e.getEntity() instanceof ServerPlayer p){
            var t=owner(p.serverLevel(),pos);
            if(t==null)return;
            var o=Book.site(t).north(12);
            boolean outside=pos.getZ()==o.getZ()+OUTER;
            boolean within=inPassage(p.blockPosition(),o);
            // Dentro de la cámara, tocar la hoja cerrada solicita el trayecto inverso.
            if(!within&&(outside?p.getZ()<pos.getZ()+1:p.getZ()>pos.getZ()))return;
            enter(p,t,within?!outside:outside);
        }
    }
    static boolean ready(ServerPlayer p){
        if(p.isCreative())return true;
        var n=p.getItemBySlot(EquipmentSlot.CHEST).getTag();
        return Gear.eva(p)&&n!=null&&Gear.autonomy(n.getInt("o2"),n.getInt("fe"),Gear.remainingFilter(n),Gear.drain(p))>0;
    }
    static boolean enter(ServerPlayer p,CompoundTag t,boolean inward){
        if(!t.getBoolean("airlock")||p.level().dimension()!=Orbital.MOON||p.isSpectator())return false;
        var l=p.serverLevel();var o=Book.site(t).north(12);
        boolean within=inPassage(p.blockPosition(),o);
        if(!inward&&!ready(p)){
            indicate(p,"§ePara salir equipá el traje EVA con oxígeno, filtro y batería");return false;
        }
        int stage=t.getInt("gate");
        if(stage!=0&&!(within&&stage==3&&inward!=t.getBoolean("inward"))){
            indicate(p,"§eEsclusa ocupada · esperá que termine el ciclo");return false;
        }
        var from=o.south(inward?OUTER:INNER);
        var to=o.south(inward?INNER:OUTER);
        if(!clearChamber(l,o)||!close(l,to)||!(within?available(l,from):open(l,from))){
            indicate(p,"§cAcceso bloqueado · revisá las dos hojas y la cámara");return false;
        }
        t.putBoolean("inward",inward);
        phase(l,t,1);
        indicate(p,"§bM-01 · avanzá hasta el centro de la esclusa");
        return true;
    }
    private static void indicate(ServerPlayer p,String msg){p.displayClientMessage(Component.literal(msg),true);}
    private static void sound(ServerLevel l,BlockPos pos,String key,float pitch){
        l.playSound(null,pos,Orbital.sounds.get(key).get(),SoundSource.BLOCKS,.82f,pitch);
    }
    private static boolean available(ServerLevel l,BlockPos door){
        return (l.isEmptyBlock(door)||l.getBlockState(door).is(Orbital.block(BOTTOM)))
            &&(l.isEmptyBlock(door.above())||l.getBlockState(door.above()).is(Orbital.block(TOP)));
    }
    private static boolean clearChamber(ServerLevel l,BlockPos o){
        for(int z=4;z<=5;z++)if(!l.isEmptyBlock(o.south(z))||!l.isEmptyBlock(o.south(z).above()))return false;
        return true;
    }
    private static boolean open(ServerLevel l,BlockPos door){
        if(!available(l,door))return false;
        if(l.isEmptyBlock(door)&&l.isEmptyBlock(door.above()))return true;
        l.setBlock(door,Blocks.AIR.defaultBlockState(),3);
        l.setBlock(door.above(),Blocks.AIR.defaultBlockState(),3);
        if(!l.isEmptyBlock(door)||!l.isEmptyBlock(door.above()))return false;
        sound(l,door,"open",1.06f);
        return true;
    }
    private static AABB aperture(BlockPos door){
        return new AABB(door).expandTowards(0,1,0);
    }
    private static boolean close(ServerLevel l,BlockPos door){
        if(closed(l,door))return true;
        // Una interrupción entre las dos escrituras puede dejar una sola hoja. No reemplazar bloques ajenos.
        if(!available(l,door))return false;
        AABB space=aperture(door).inflate(.04,0,.04);
        if(!l.getEntities((Entity)null,space,e->e.isAlive()&&!e.isSpectator()&&(e.isPickable()||e.isPushable())).isEmpty())return false;
        if(l.isEmptyBlock(door))l.setBlock(door,Orbital.block(BOTTOM).defaultBlockState(),3);
        if(l.isEmptyBlock(door.above()))l.setBlock(door.above(),Orbital.block(TOP).defaultBlockState(),3);
        if(!closed(l,door))return false;
        sound(l,door,"lock",.95f);
        return true;
    }
    private static void phase(ServerLevel l,CompoundTag t,int phase){
        if(phase<=1)t.remove("gateAbort");
        t.putInt("gate",phase);t.putInt("gateTicks",0);Book.get(l.getServer()).setDirty();
    }
    static void tick(MinecraftServer server){
        var l=server.getLevel(Orbital.MOON);if(l==null)return;
        var teams=Book.get(server).teams;
        boolean inspect=server.overworld().getGameTime()%20==0;
        for(String key:teams.getAllKeys()){
            var t=teams.getCompound(key);
            if(inspect||t.getInt("gate")!=0)tick(l,t);
        }
    }
    static void tick(ServerLevel l,CompoundTag t){
        int stage=t.getInt("gate");
        if(!t.getBoolean("airlock"))return;
        var o=Book.site(t).north(12);
        if(!loaded(l,o))return;
        // El mundo y el libro del equipo se guardan por separado. Recuperar hojas
        // incompletas también en reposo, sin cargar chunks ni sustituir objetos ajenos.
        if(stage<1||stage>3){
            close(l,o.south(INNER));close(l,o.south(OUTER));
            if(stage!=0)phase(l,t,0);
            return;
        }
        boolean inward=t.getBoolean("inward");
        var from=o.south(inward?OUTER:INNER);
        var to=o.south(inward?INNER:OUTER);
        var center=o.south(4);
        var space=new AABB(center).expandTowards(0,1,1);
        List<ServerPlayer> crew=l.getEntitiesOfClass(ServerPlayer.class,space,p->!p.isSpectator()&&p.isAlive());
        int last=t.getInt("gateTicks");
        int elapsed=Math.min(ENTRY_TIMEOUT-STEP,Math.max(0,last))/STEP*STEP+STEP;
        if(elapsed!=last){
            t.putInt("gateTicks",elapsed);Book.get(l.getServer()).setDirty();
        }
        if(stage==1){
            if(!close(l,to)){
                for(var p:crew)indicate(p,"§eM-01 · despejá el umbral opuesto");
                return;
            }
            if(crew.isEmpty()){
                if(elapsed>=ENTRY_TIMEOUT&&close(l,from))phase(l,t,0);
                return;
            }
            if(!close(l,from)){
                for(var p:crew)indicate(p,"§eDespejá la puerta · avanzá hasta el centro");
                return;
            }
            phase(l,t,2);
            sound(l,center,"cycle",1.35f);
            for(var p:crew)indicate(p,"§bM-01 · Descontaminación §f0 %");
            return;
        }
        if(stage==2){
            if(!closed(l,from)||!closed(l,to)){
                // Una hoja ausente invalida el ciclo completo, incluso tras recargar.
                close(l,from);close(l,to);phase(l,t,1);
                for(var p:crew)indicate(p,"§eM-01 · se perdió el sello, reiniciando el ciclo");
                return;
            }
            if(crew.isEmpty()){phase(l,t,0);return;}
            if(!inward&&crew.stream().anyMatch(p->!ready(p))){
                // Si ya se empezó a evacuar, hay que volver a presurizar durante 3 s.
                inward=true;t.putBoolean("inward",true);to=o.south(INNER);
                if(elapsed>CLEAN){elapsed=CLEAN;t.putInt("gateTicks",elapsed);}
                t.putBoolean("gateAbort",true);
            }
            boolean clean=elapsed<CLEAN;
            if(elapsed==CLEAN)sound(l,center,"vent",inward?1.12f:1.17f);
            String action=clean?"Descontaminación":inward?"Presurización":"Despresurización";
            int percent=clean?elapsed*100/CLEAN:(elapsed-CLEAN)*100/(CYCLE-CLEAN);
            String status=t.getBoolean("gateAbort")?"§eRevisá el traje EVA · regreso a M-01 · ":"§bM-01 · ";
            for(var p:crew)indicate(p,status+action+" §f"+Math.min(100,percent)+" %");
            l.sendParticles(clean?ParticleTypes.CLOUD:ParticleTypes.END_ROD,center.getX()+.5,center.getY()+1.45,
                center.getZ()+1,clean?5:2,.26,.32,.49,.022);
            if(elapsed<CYCLE)return;
            if(open(l,to))phase(l,t,3);
            else for(var p:crew)indicate(p,"§eM-01 · despejá la puerta de salida");
            return;
        }
        if(!close(l,from)){
            close(l,to);phase(l,t,1);
            return;
        }
        if(!crew.isEmpty()){
            if(!inward&&crew.stream().anyMatch(p->!ready(p))){
                for(var p:crew)indicate(p,"§eFalta equipo EVA · volvé al centro para presurizar");
                if(close(l,to)){t.putBoolean("inward",true);phase(l,t,1);}
                return;
            }
            if(!open(l,to)){
                for(var p:crew)indicate(p,"§eUmbral bloqueado · tocá la otra puerta para volver");
                return;
            }
            String msg=inward?"§aPresión estable · pasá a M-01":"§eCiclo terminado · salida a la superficie";
            if(elapsed>=100)msg="§bPara volver, hacé clic en la puerta cerrada";
            for(var p:crew)indicate(p,msg);
            return;
        }
        if(elapsed>=EXIT_HOLD&&close(l,to))phase(l,t,0);
    }
}
