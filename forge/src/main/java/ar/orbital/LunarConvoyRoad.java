package ar.orbital;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static ar.orbital.LunarConvoy.*;

/** Balizas reales. Una muestra por celda; no se acepta teletransporte, caída ni saltos de tramo. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class LunarConvoyRoad {
    static boolean loaded(ServerLevel l,BlockPos p){
        return l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;
    }
    // En una losa baja la celda de la entidad es la propia losa. La ruta siempre
    // guarda la celda libre y el render respeta el plano de contacto real.
    private static double floor(BlockGetter level,BlockPos q){
        var state=level.getBlockState(q);
        if(state.isAir())return 0;
        if(state.isFaceSturdy(level,q,Direction.UP))return 1;
        var shape=state.getCollisionShape(level,q);
        if(shape.isEmpty())return 0;
        var box=shape.bounds();
        return box.maxY>=.375&&box.maxY<1&&box.getXsize()>=.95&&box.getZsize()>=.95
            &&shape.toAabbs().size()==1?box.maxY:0;
    }
    private static BlockPos feet(ServerLevel l,BlockPos q){
        if(!loaded(l,q))return q;
        double y=floor(l,q);return y>0&&y<1?q.above():q;
    }
    static Vec3 center(ServerLevel l,BlockPos q){
        double y=loaded(l,q)?floor(l,q.below()):1;
        return Vec3.atBottomCenterOf(q).add(0,y>0?y-1:0,0);
    }
    static boolean clear(ServerLevel l,BlockPos p){
        if(!l.getWorldBorder().isWithinBounds(p)||!loaded(l,p)
                ||floor(l,p.below())==0)return false;
        for(int i=0;i<3;i++){
            var q=p.above(i);var state=l.getBlockState(q);
            if(!state.getCollisionShape(l,q).isEmpty()||!state.getFluidState().isEmpty())return false;
        }
        return true;
    }
    // La plataforma admite escalones de un bloque, no postes que atraviesen la cabina.
    private static boolean lane(ServerLevel l,BlockPos p){
        if(!clear(l,p))return false;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            if(dx==0&&dz==0)continue;
            var a=p.offset(dx,1,dz);if(!loaded(l,a))continue;
            if(!l.getBlockState(a).getCollisionShape(l,a).isEmpty()
                ||!l.getBlockState(a.above()).getCollisionShape(l,a.above()).isEmpty())return false;
        }
        return true;
    }
    static String begin(ProjectBoard b,Craft c){
        if(c==null||!c.team.equals(b.m.team)||!c.type().equals("camion")||c.isVehicle()||c.level()!=b.m.getLevel()
            ||b.t.contains(KEY))return "No hay camión disponible";
        var l=b.p.serverLevel();var pos=feet(l,c.blockPosition());
        if(!clear(l,pos))return "Estacioná en una superficie firme";
        var r=new CompoundTag();
        r.putString("phase",RECORD);r.putUUID("truck",c.getUUID());
        r.putLong("home",b.m.getBlockPos().asLong());r.putLongArray("path",new long[]{pos.asLong()});
        r.putInt("x0",pos.getX()>>4);r.putInt("x1",pos.getX()>>4);
        r.putInt("z0",pos.getZ()>>4);r.putInt("z1",pos.getZ()>>4);
        r.putString("note","Subite al camión · "+pos.toShortString());
        b.t.put(KEY,r);return r.getString("note");
    }
    static void record(Craft c,ServerPlayer p){
        if(c.level().dimension()!=Orbital.MOON)return;
        var l=p.serverLevel();var book=Book.get(p.server);
        var r=book.teams.getCompound(c.team).getCompound(KEY);
        if(!r.getString("phase").equals(RECORD)||!c.getUUID().equals(r.getUUID("truck")))return;
        var q=feet(l,c.blockPosition());long[] path=r.getLongArray("path");
        int n=path.length;var prev=BlockPos.of(path[n-1]);
        if(q.getX()==prev.getX()&&q.getZ()==prev.getZ())return;
        if(!clear(l,q)){
            // El eje delantero puede haber subido un escalón antes que el centro.
            if(!clear(l,q.below()))return;
            q=q.below();
        }
        if(n>MAX||Math.abs(q.getX()-prev.getX())>1||Math.abs(q.getZ()-prev.getZ())>1||Math.abs(q.getY()-prev.getY())>1){
            if(c.tickCount%40==0)say(p,n>MAX?"Fin de recorrido · fijá la última baliza":"Volvé al último punto · "+prev.toShortString());
            return;
        }
        int[] stops=r.getIntArray("stops");int last=stops.length==0?0:stops[stops.length-1];
        if(n>1&&path[n-2]==q.asLong()){
            r.putLongArray("path",Arrays.copyOf(path,n-1));
            if(last==n-1){
                r.putIntArray("stops",Arrays.copyOf(stops,stops.length-1));
                r.putLongArray("beacons",Arrays.copyOf(r.getLongArray("beacons"),stops.length-1));
            }
            book.setDirty();return;
        }
        if(n-last>GAP){
            if(c.tickCount%30==0)say(p,"Falta una baliza · volvé a "+prev.toShortString());
            return;
        }
        var next=Arrays.copyOf(path,n+1);next[n]=q.asLong();r.putLongArray("path",next);book.setDirty();
        r.putInt("x0",Math.min(r.getInt("x0"),q.getX()>>4));r.putInt("x1",Math.max(r.getInt("x1"),q.getX()>>4));
        r.putInt("z0",Math.min(r.getInt("z0"),q.getZ()>>4));r.putInt("z1",Math.max(r.getInt("z1"),q.getZ()>>4));
        boolean found=false;
        if(n-last>=4)for(var b:BlockPos.betweenClosed(q.offset(-4,-2,-4),q.offset(4,2,4))){
            if(!loaded(l,b)||!l.getBlockState(b).is(Orbital.block("baliza")))continue;
            if(addStop(r,n,b)){
                found=true;say(p,"Baliza "+(stops.length+1)+" · "+b.toShortString());break;
            }
        }
        if(!found&&(n-last==24||n-last==GAP||n%16==0))
            say(p,"Ruta · "+n+" pasos · "+(GAP+last-n)+" hasta otra baliza · "+(cost(n)+RESERVE)+" FE mín.");
    }
    private static boolean addStop(CompoundTag r,int n,BlockPos b){
        int[] stops=r.getIntArray("stops");long[] marks=r.getLongArray("beacons");
        for(long mark:marks)if(mark==b.asLong())return false;
        int i=marks.length;stops=Arrays.copyOf(stops,i+1);marks=Arrays.copyOf(marks,i+1);
        stops[i]=n;marks[i]=b.asLong();r.putIntArray("stops",stops);r.putLongArray("beacons",marks);return true;
    }
    @SubscribeEvent(priority=EventPriority.LOW) public static void touch(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||e.getUseBlock()==Event.Result.DENY||e.getUseItem()==Event.Result.DENY
            ||!(e.getEntity() instanceof ServerPlayer p)||!p.isAlive()
            ||p.isSpectator()||!p.mayBuild()||p.isPassenger()||p.level().dimension()!=Orbital.MOON)return;
        var l=p.serverLevel();var pos=e.getPos();
        if(!p.canReach(pos,0)||!loaded(l,pos)||!l.getWorldBorder().isWithinBounds(pos)||!l.mayInteract(p,pos)
            ||!l.getBlockState(pos).is(Orbital.block("baliza")))return;
        String team=Worlds.team(p);var book=Book.get(p.server);var r=book.teams.getCompound(team).getCompound(KEY);
        if(!r.hasUUID("truck"))return;
        var hand=p.getMainHandItem();
        if(!hand.isEmpty()&&!material(hand))return;
        boolean recording=r.getString("phase").equals(RECORD);
        if(!recording&&(!r.contains("end")||r.getLong("end")!=pos.asLong()))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(recording)say(p,hand.isEmpty()?finish(l,r,pos,team):"Tocá a mano vacía para marcar la mina");
        else if(!hand.isEmpty())say(p,deposit(r,hand));
        else if(p.isShiftKeyDown())say(p,excavate(l,r,p,pos,team));
        else if(!active(r)&&r.contains("silo")){
            var s=stack(r,"silo");r.remove("silo");p.getInventory().placeItemBackInInventory(s);
            say(p,"Retiraste el lote de la baliza");
        }else say(p,"Usá material para cargar o Mayús + mano vacía para excavar");
        book.setDirty();
    }
    static String finish(ServerLevel l,CompoundTag r,BlockPos pos,String team){
        int n=r.getLongArray("path").length-1;
        if(n<5)return "Conducí al menos 5 bloques desde el garaje";
        if(!(l.getEntity(r.getUUID("truck")) instanceof Craft c)||!c.team.equals(team)||c.isVehicle()||
            c.blockPosition().distSqr(point(r,n))>4||c.blockPosition().distSqr(pos)>36)
            return "Estacioná el camión junto a la baliza · último punto "+point(r,n).toShortString();
        var marks=r.getLongArray("beacons");int[] stops=r.getIntArray("stops");
        if(marks.length>0&&marks[marks.length-1]==pos.asLong()){
            // La misma baliza sirve de última parada y tolva, sin dejar un tramo sin cobertura.
            if(n-(stops.length<=1?0:stops[stops.length-2])<=GAP){
                stops[stops.length-1]=n;r.putIntArray("stops",stops);
            }
        }else if(!addStop(r,n,pos))return "Elegí una baliza distinta para la mina";
        r.putLong("end",pos.asLong());r.putString("phase",READY);
        r.putString("note","Cargá la baliza y manejá de regreso al garaje");
        return "Ruta guardada · usá mineral o Mayús + mano vacía en la baliza";
    }
    static boolean material(ItemStack s){
        if(s.isEmpty()||s.hasTag())return false;
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem());
        if(id==null)return false;
        return switch(id.getNamespace()){
            case "mekorbital" -> Orbital.terrain.contains(id.getPath())&&!id.getPath().equals("lunar_bedrock")
                ||id.getPath().equals("alumina")||id.getPath().equals("bateria");
            case "minecraft"->Set.of("raw_copper","raw_gold","raw_iron","ice","packed_ice").contains(id.getPath());
            case "mekanism"->Set.of("raw_tin","raw_osmium","raw_lead","raw_uranium").contains(id.getPath());
            default->false;
        };
    }
    static String deposit(CompoundTag r,ItemStack hand){
        var s=stack(r,"silo");
        if(!material(hand)||!s.isEmpty()&&!ItemStack.isSameItemSameTags(s,hand))return "El lote admite un solo material";
        int n=Math.min(hand.getCount(),hand.getMaxStackSize()-s.getCount());
        if(n<=0)return "Baliza llena";
        if(s.isEmpty())s=hand.split(n);else {s.grow(n);hand.shrink(n);}
        stack(r,"silo",s);return "Lote reservado · "+s.getCount()+" · volvé al garaje";
    }
    private static String excavate(ServerLevel l,CompoundTag r,ServerPlayer p,BlockPos pos,String team){
        var excavator=l.getEntitiesOfClass(Craft.class,new AABB(pos).inflate(7),
            c->c.type().equals("excavadora")&&c.team.equals(team)&&!c.isVehicle()&&c.isAlive())
            .stream().min(Comparator.comparingDouble(c->c.blockPosition().distSqr(pos))).orElse(null);
        if(excavator==null)return "Estacioná la excavadora a menos de 7 m";
        int count=0;
        for(String kind:List.of("ice_rich_regolith","lunar_regolith")){
            var ore=Orbital.block(kind);var pile=stack(r,"silo");
            if(!pile.isEmpty()&&!pile.is(ore.asItem()))continue;
            for(var cell:BlockPos.betweenClosed(excavator.blockPosition().offset(-5,-2,-5),excavator.blockPosition().offset(5,0,5))){
                if(count==LOT||pile.getCount()>=64||excavator.battery()<2000)break;
                var q=cell.immutable();
                if(!loaded(l,q)||!l.getWorldBorder().isWithinBounds(q)||!l.mayInteract(p,q)
                    ||q.distSqr(pos.below())<4||q.distSqr(excavator.blockPosition())<9
                    ||!l.getBlockState(q).is(ore)||!l.getBlockState(q.above()).isAir()
                    ||nearRoad(r,q))continue;
                if(!l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new AABB(q.above()).inflate(.4)).isEmpty())continue;
                var check=new BlockEvent.BreakEvent(l,q,l.getBlockState(q),p);
                if(MinecraftForge.EVENT_BUS.post(check)||!l.getBlockState(q).is(ore)||!l.destroyBlock(q,false,p))continue;
                excavator.energy(excavator.battery()-2000);count++;
                if(pile.isEmpty())pile=new ItemStack(ore);else pile.grow(1);
                stack(r,"silo",pile);
            }
            if(count>0){Worlds.award(p,"mina");return "Extraídos "+count+" · lote de "+pile.getCount()+" en baliza";}
        }
        return excavator.battery()<2000?"Recargá la excavadora · 2.000 FE por bloque":"Baliza llena o sin suelo extraíble fuera de la vía";
    }
    private static boolean nearRoad(CompoundTag r,BlockPos q){
        for(long p:r.getLongArray("path"))if(q.distSqr(BlockPos.of(p))<10)return true;
        return false;
    }
    // Revisar hasta la próxima baliza ANTES de salir. En sectores descargados
    // conservamos la comprobación de la última visita, sin pedir tickets.
    static String inspect(ServerLevel l,CompoundTag r,int i,int goal){
        int[] stops=r.getIntArray("stops");long[] marks=r.getLongArray("beacons");
        int from=0,to=r.getLongArray("path").length-1;
        int lo=Math.min(i,goal),hi=Math.max(i,goal);
        for(int stop:stops){
            if(stop<=lo)from=stop;
            if(stop>=hi){to=stop;break;}
        }
        var faults=BitSet.valueOf(r.getLongArray("faults"));
        for(int j=0;j<marks.length;j++)if(stops[j]>=from&&stops[j]<=to){
            var b=BlockPos.of(marks[j]);
            if(loaded(l,b)?!l.getBlockState(b).is(Orbital.block("baliza")):faults.get(MAX+1+j))return "Falta baliza · "+b.toShortString();
        }
        for(int j=from;j<=to;j++){
            var q=point(r,j);
            if(loaded(l,q)?!lane(l,q):faults.get(j))return "Repará la vía · "+q.toShortString();
        }
        return "";
    }
    @SubscribeEvent public static void closing(ChunkEvent.Unload event){
        if(!(event.getLevel() instanceof ServerLevel l)||l.dimension()!=Orbital.MOON||l.getServer().overworld()==null)return;
        var teams=Book.get(l.getServer()).teams;var chunk=event.getChunk();
        for(String id:teams.getAllKeys()){
            var r=teams.getCompound(id).getCompound(KEY);
            if(!r.contains("path"))continue;
            var section=chunk.getPos();
            if(r.contains("x0")&&(section.x<r.getInt("x0")-1||section.x>r.getInt("x1")+1
                ||section.z<r.getInt("z0")-1||section.z>r.getInt("z1")+1))continue;
            var faults=BitSet.valueOf(r.getLongArray("faults"));boolean touched=false;
            var path=r.getLongArray("path");var marks=r.getLongArray("beacons");
            for(int i=0;i<path.length;i++){
                long pos=path[i];if((BlockPos.getX(pos)>>4)!=chunk.getPos().x||(BlockPos.getZ(pos)>>4)!=chunk.getPos().z)continue;
                var q=BlockPos.of(pos);touched=true;
                boolean damaged=floor(chunk,q.below())==0;
                for(int dy=0;dy<3&&!damaged;dy++){
                    var at=q.above(dy);var bs=chunk.getBlockState(at);
                    damaged=!bs.getCollisionShape(chunk,at).isEmpty()||!bs.getFluidState().isEmpty();
                }
                faults.set(i,damaged);
            }
            for(int i=0;i<marks.length;i++){
                var q=BlockPos.of(marks[i]);if((q.getX()>>4)!=chunk.getPos().x||(q.getZ()>>4)!=chunk.getPos().z)continue;
                touched=true;faults.set(MAX+1+i,!chunk.getBlockState(q).is(Orbital.block("baliza")));
            }
            if(touched){r.putLongArray("faults",faults.toLongArray());Book.get(l.getServer()).setDirty();}
        }
    }
}
