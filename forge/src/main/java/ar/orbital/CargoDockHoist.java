package ar.orbital;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/** Pórtico de recepción al oeste de M-01. Nunca excava ni fuerza la carga de un sector. */
final class CargoDockHoist {
    private CargoDockHoist(){}
    static final int CYCLE=120, COST=12_000;
    static BlockPos origin(CompoundTag t){return Book.site(t).north(12).offset(-6,0,1);}
    static BlockPos control(CompoundTag t){return Habitat.control(t);}

    // Un inventario de salida ya protegido por equipo, el del control original de M-01.
    static Machine terminal(ServerLevel moon,CompoundTag t,String team){
        var p=control(t);
        return moon.hasChunkAt(p)&&moon.getBlockEntity(p) instanceof Machine m&&!m.isRemoved()
            &&m.kind().equals("terminal_lunar")&&m.team.equals(team)?m:null;
    }
    private static String block(int x,int y){
        if(y==4)return x==0?"grua":"estructura";
        if(Math.abs(x)==2)return y==0?"cuna":"estructura";
        return y==0&&x==0?"estante":"";
    }

    record Plan(Map<BlockPos,String> missing,Map<String,Integer> bill,BlockPos blocked){
        boolean complete(){return blocked==null&&missing.isEmpty();}
        BlockPos problem(){return blocked==null?missing.keySet().iterator().next():blocked;}
    }
    static Plan plan(ServerLevel moon,BlockPos o){
        var missing=new LinkedHashMap<BlockPos,String>();
        Map<String,Integer> bill=new TreeMap<>();
        for(int x=-2;x<=2;x++){
            var col=o.east(x);
            if(!moon.hasChunkAt(col)||!moon.getWorldBorder().isWithinBounds(col))
                return new Plan(missing,bill,col);
            int start=0;
            if(x%2==0){
                while(start>=-6){
                    var below=col.above(start-1);
                    var state=moon.getBlockState(below);
                    if(state.is(Orbital.block("estructura"))){start--;continue;}
                    if(state.isFaceSturdy(moon,below,net.minecraft.core.Direction.UP))break;
                    if(!state.isAir()&&!state.is(Orbital.block("huella")))return new Plan(missing,bill,below);
                    start--;
                }
                if(start< -6)return new Plan(missing,bill,col.below(7));
            }
            for(int y=start;y<=4;y++){
                var p=col.above(y);
                String key=y<0?"estructura":block(x,y);
                var state=moon.getBlockState(p);
                if(!key.isEmpty()&&state.is(Orbital.block(key)))continue;
                if(!state.isAir()&&!state.is(Orbital.block("huella")))return new Plan(missing,bill,p);
                if(!key.isEmpty()){
                    missing.put(p,key);
                    bill.merge(key,1,Integer::sum);
                }
            }
        }
        return new Plan(missing,bill,null);
    }

    static boolean build(ServerLevel moon,Machine core,CompoundTag t){
        if(!core.getBlockPos().equals(control(t))||!CargoDock.unlocked(t))return false;
        var plan=plan(moon,origin(t));
        if(plan.blocked()!=null)return false;
        for(var q:plan.missing().keySet())
            if(!moon.noCollision(new AABB(q))||!moon.getEntities((net.minecraft.world.entity.Entity)null,new AABB(q),e->e.isAlive()&&e.isPickable()).isEmpty())return false;
        if(!core.store.pay(plan.bill()))return false;
        plan.missing().forEach((p,key)->Habitat.place(moon,p,key,core.team));
        t.putBoolean("dockBuilt",true);
        core.sound("lock",.7f,.8f);
        return true;
    }

    // Habitat.addLunar necesita leer estas huellas. No se lo llama para un destino
    // parcialmente descargado, incluso al reanudar una transferencia después de reiniciar.
    static boolean ready(ServerLevel moon,CompoundTag t,String key){
        var base=Book.site(t).north(12);
        BlockPos a,b;
        if(key.equals("red_lunar")){
            int span=14+12*t.getInt("banks");
            if(span<14||span>2048)return false;
            a=base.offset(-span,0,-9);b=base.offset(span,0,2);
        }else if(Set.of("tractor","camion","excavadora","prospector").contains(key)){
            var p=base.east(6+3*t.getInt("trucks"));
            a=p.offset(-2,0,-2);b=p.offset(2,0,2);
        }else{
            var o=base.north(t.getInt("modules")*7);
            a=o.offset(-2,0,-3);b=o.offset(4,0,4);
        }
        if(!moon.getWorldBorder().isWithinBounds(a)||!moon.getWorldBorder().isWithinBounds(b))return false;
        for(int x=a.getX()>>4;x<=b.getX()>>4;x++)for(int z=a.getZ()>>4;z<=b.getZ()>>4;z++)
            if(!moon.hasChunk(x,z))return false;
        return true;
    }
    static void animate(Machine core,long time){
        if(time==0){core.state.remove("dockLift");core.state.remove("dockOrigin");}
        else core.state.putLong("dockLift",time);
        core.sync();
    }

    private static BlockPos occupied(ServerLevel moon,BlockPos low,BlockPos high){
        var entities=moon.getEntities((net.minecraft.world.entity.Entity)null,
            new AABB(low,high.offset(1,1,1)),e->e.isAlive()&&!e.isSpectator()&&
                (e instanceof Craft||e instanceof net.minecraft.world.entity.LivingEntity));
        return entities.isEmpty()?null:entities.get(0).blockPosition();
    }
    static BlockPos occupied(ServerLevel moon,CompoundTag t,String key){
        var crane=origin(t);
        var obstruction=occupied(moon,crane,crane.above(3));
        if(obstruction!=null||key.isBlank())return obstruction;
        var base=Book.site(t).north(12);
        if(key.equals("red_lunar")){
            for(int dir:new int[]{-1,1}){
                var mid=base.offset(dir*(8+12*t.getInt("banks")),0,-7);
                var hit=occupied(moon,mid.offset(dir<0?-6:-5,-1,-2),mid.offset(dir<0?5:6,3,2));
                if(hit!=null)return hit;
            }
            return null;
        }
        if(Set.of("tractor","camion","excavadora","prospector").contains(key)){
            var o=base.east(6+3*t.getInt("trucks"));
            return occupied(moon,o.offset(-1,-6,-1),o.offset(1,6,1));
        }
        var o=base.north(t.getInt("modules")*7);
        return occupied(moon,o.offset(-2,-1,-3),o.offset(2,3,3));
    }
}
