package ar.orbital;

import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** Un carácter por paso (desplazamiento, parada y posición). Máximo 481 caracteres.
 * No se envían inventarios, UUID ni el NBT de la ruta al cliente. */
final class LunarConvoyMap {
    static String encode(CompoundTag r){
        long[] path=r.getLongArray("path");
        if(path.length<2||path.length>LunarConvoy.MAX+1)return "";
        BitSet markers=new BitSet();
        for(int i:r.getIntArray("stops"))if(i>=0&&i<path.length)markers.set(i);
        boolean moving=LunarConvoy.active(r);
        int truck=moving?r.getInt("index"):r.getString("phase").equals(LunarConvoy.RECORD)?path.length-1:-1;
        StringBuilder out=new StringBuilder(path.length);
        long previous=path[0];
        for(int i=0;i<path.length;i++){
            long next=path[i];
            int dx=BlockPos.getX(next)-BlockPos.getX(previous),dz=BlockPos.getZ(next)-BlockPos.getZ(previous);
            if(Math.abs(dx)>1||Math.abs(dz)>1)return "";
            int step=(dx+1)+3*(dz+1);
            if(markers.get(i))step|=16;
            if(i==truck)step|=32;
            out.append((char)('!'+step));previous=next;
        }
        return out.toString();
    }
}
