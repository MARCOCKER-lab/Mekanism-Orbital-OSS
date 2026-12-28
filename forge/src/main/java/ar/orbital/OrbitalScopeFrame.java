package ar.orbital;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Una misma plantilla para desplegar, comprobar y reparar. Todas las coordenadas
 * son locales al centro óptico. El anclaje es la costilla del hábitat este, no su vidrio. */
final class OrbitalScopeFrame {
    private OrbitalScopeFrame(){}
    static final int FULL=63;
    static final String HUB="orb_giro_iss", BEAM="orb_truss_iss", COAT="orb_ala_oro", FIN="orb_radiador_iss";
    static final BlockPos ROOT=new BlockPos(0,-6,-10);
    static final BlockPos[] PINS={
        new BlockPos(0,-1,-2),new BlockPos(2,-1,-1),new BlockPos(2,-1,1),
        new BlockPos(0,-1,2),new BlockPos(-2,-1,1),new BlockPos(-2,-1,-1)
    };
    static final BlockPos[] COOLERS={new BlockPos(-1,-2,-6),new BlockPos(1,-2,-6)};
    static BlockPos center(CompoundTag t){return Book.iss(t).offset(19,11,31);}

    static Map<BlockPos,String> plan(int inner,int outer,int radiators){
        var parts=new LinkedHashMap<BlockPos,String>();
        for(int y=-5;y<-2;y++)parts.put(new BlockPos(0,y,-10),BEAM);
        for(int z=-10;z<=0;z++)parts.put(new BlockPos(0,-2,z),BEAM);
        parts.put(BlockPos.ZERO,HUB);
        parts.put(BlockPos.ZERO.above(),"orb_pilar_solar");
        // El larguero nace en la columna central. Seis rótulas se accionan
        // desde debajo de la óptica con espacio para frenar en EVA.
        for(int z=-1;z<=1;z++){
            parts.put(new BlockPos(0,-1,z),z==0?"orb_nucleo_solar":BEAM);
            if(z!=0)for(int x:new int[]{-1,1})parts.put(new BlockPos(x,-1,z),BEAM);
        }
        for(var pin:PINS)parts.put(pin,HUB);
        for(int i=0;i<2;i++){
            parts.put(COOLERS[i],HUB);
            if((radiators&(1<<i))!=0)for(int x=2;x<=5;x++)for(int z=-7;z<=-5;z++)
                parts.put(new BlockPos(i==0?-x:x,-2,z),FIN);
        }
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
            int r=x*x+z*z;
            if(r==0||r>13)continue;
            int sector=Math.floorMod((int)Math.round(Math.atan2(x,-z)*3/Math.PI),6);
            if((((r<=6?inner:outer)>>sector)&1)!=0)parts.put(new BlockPos(x,0,z),COAT);
        }
        return parts;
    }
    static Map<BlockPos,String> current(CompoundTag t){
        return plan(t.getInt("scopeFaces"),t.getInt("scopeWings"),t.getInt("scopeRad"));
    }
    private static boolean loaded(Level level,BlockPos pos){
        return level.getChunkSource().hasChunk(pos.getX()>>4,pos.getZ()>>4);
    }
    static boolean intact(ServerLevel l,BlockPos o,Map<BlockPos,String> parts){
        if(!mounted(l,o))return false;
        for(var e:parts.entrySet()){
            var q=o.offset(e.getKey());
            if(!loaded(l,q)||!l.getBlockState(q).is(Orbital.block(e.getValue())))return false;
        }
        return true;
    }
    private static boolean mounted(ServerLevel l,BlockPos o){
        var a=o.offset(ROOT);
        if(!loaded(l,a))return false;
        var state=l.getBlockState(a);
        return state.is(Orbital.block("orb_chasis"))||state.is(Orbital.block("casco_iss"));
    }
    /** El control de colisiones es previo al primer cambio. Si el mundo rechaza
     * una pieza, sólo retiramos las que acabamos de instalar. */
    static String assemble(ServerLevel l,BlockPos o,Map<BlockPos,String> before,Map<BlockPos,String> after){
        return assemble(l,o,before,after,false);
    }
    static String assemble(ServerLevel l,BlockPos o,Map<BlockPos,String> before,Map<BlockPos,String> after,boolean en){
        if(!mounted(l,o))return (en?"Check the habitat rib at ":"Revisá la costilla del hábitat en ")+o.offset(ROOT).toShortString();
        var additions=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:after.entrySet()){
            var q=o.offset(e.getKey());
            if(!loaded(l,q))return (en?"Move closer to ":"Acercate a ")+q.toShortString()+(en?" to load the frame":" para cargar el bastidor");
            if(!l.getWorldBorder().isWithinBounds(q)||l.isOutsideBuildHeight(q))return (en?"Outside world border":"Fuera del límite");
            if(before.containsKey(e.getKey())){
                if(!l.getBlockState(q).is(Orbital.block(e.getValue())))return (en?"Check component at ":"Revisá la pieza en ")+q.toShortString();
                continue;
            }
            if(!l.isEmptyBlock(q))return (en?"Space occupied at ":"Espacio ocupado en ")+q.toShortString();
            if(!l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(q),ent->ent.isAlive()&&!ent.isSpectator()).isEmpty())
                return (en?"Stay clear of deployment at ":"Alejate del despliegue en ")+q.toShortString();
            additions.put(q,Orbital.block(e.getValue()).defaultBlockState());
        }
        var placed=new ArrayList<BlockPos>();
        for(var e:additions.entrySet()){
            var q=e.getKey();
            if(!l.isEmptyBlock(q)||!l.setBlock(q,e.getValue(),3)){
                for(var put:placed)if(l.getBlockState(put).equals(additions.get(put)))l.removeBlock(put,false);
                return (en?"Deployment interrupted at ":"Despliegue interrumpido en ")+q.toShortString();
            }
            placed.add(q);
        }
        for(var q:placed)l.sendParticles(ParticleTypes.ELECTRIC_SPARK,q.getX()+.5,q.getY()+.61,q.getZ()+.5,3,.28,.08,.28,.03);
        return "";
    }
}
