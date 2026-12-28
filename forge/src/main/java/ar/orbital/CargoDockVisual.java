package ar.orbital;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;

/** La grúa usa la misma marca de tiempo para operadores, carga y observadores. */
final class CargoDockVisual {
    private CargoDockVisual(){}
    private static double ease(double value){
        double u=Hull.clip(value);
        return u*u*(3-2*u);
    }
    static void draw(Machine m,float partial,PoseStack pose,MultiBufferSource buf,int light){
        var level=m.getLevel();
        if(level==null||!m.state.contains("dockLift")||!m.state.contains("dockOrigin"))return;
        double age=level.getGameTime()+partial-m.state.getLong("dockLift");
        if(age<0||age>=CargoDockHoist.CYCLE)return;
        var o=BlockPos.of(m.state.getLong("dockOrigin"));
        if(!level.hasChunkAt(o)||!level.getBlockState(o.above(4)).is(Orbital.block("grua")))return;
        var a=o.subtract(m.getBlockPos());
        var h=new Hull(pose,buf,Math.max(light,0xa00080));
        h.at(a.getX()+.5,a.getY(),a.getZ()+.5);
        double drop=ease((age-5)/53),release=ease((age-65)/12),returning=ease((age-74)/46);
        double hook=3.83-2.01*drop+2.01*returning;
        for(int s:new int[]{-1,1}){
            double x=s*.29;
            h.box(x,(4+hook)/2,0,.045,4-hook,.045,Hull.DARK);
            h.box(x,hook+.06,0,.105,.15,.13,Hull.AL);
            h.box(s*(.48+.16*release),hook-.085,0,.08,.25,.5,Hull.DARK);
            h.box(s*(.48+.16*release),hook-.19,0,.09,.045,.51,Hull.SAFETY);
        }
        h.box(0,hook,0,1.47,.125,.45,0x495562);
        h.box(0,hook,-.235,.35,.05,.02,drop<1?0xffd377:0x73ffd2);
        double y=3.09-2.01*drop-.96*ease((age-78)/34);
        if(y>.15){
            h.box(0,y+.31,0,.88,.62,.81,0x74838d);
            for(int s:new int[]{-1,1}){
                h.box(0,y+.31+s*.31,0,.92,.075,.84,Hull.DARK);
                h.box(s*.28,y+.31,0,.06,.68,.86,0x27343d);
                h.box(0,y+.48,s*.412,.3,.09,.03,Hull.SAFETY);
                h.box(0,y+.22,s*.412,.2,.06,.03,Hull.WHITE);
            }
        }
        h.back();
    }
}
