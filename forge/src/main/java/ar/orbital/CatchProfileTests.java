package ar.orbital;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class CatchProfileTests {
    private static final double EPS=1e-8;

    private static boolean parked(CatchProfile.Rig r,double y){
        return Math.abs(r.rail()-y)<EPS && Math.abs(r.offset())<EPS
            && r.elbow()==0 && r.reach()==0 && r.close()==0 && r.latch()==0;
    }

    @GameTest(template="empty")
    public static void starshipCatchCycle(GameTestHelper h){
        for(boolean compact:new boolean[]{true,false}){
            String pad=compact?"compact":"tower";
            double park=compact?10.5:24.5;
            int end=compact?2520:2480;
            var last=CatchProfile.rig(0,compact);
            h.assertTrue(parked(last,park),"initial rig "+pad);
            // El controlador salta de 1799 a 1800 al regresar y de 3000 a 0 al desembarcar.
            // Muestrear también la interpolación del cliente entre ticks de servidor.
            for(double f=1799;f<=3000;f+=.25){
                var r=CatchProfile.rig(f,compact);
                if(f<=1800||f>=end)
                    h.assertTrue(parked(r,park),"lost parking position "+pad+" at "+f);
                // Por cuarto de tick, hasta 0,063 m de recorrido del carro y 1/32
                // de carrera en la articulación más rápida (seguro de 12 ticks).
                if(!(r.rail()>=Math.min(park,19)-EPS && r.rail()<=28.70+EPS
                    && Math.abs(r.rail()-last.rail())<.063 && Math.abs(r.offset()-last.offset())<.032
                    && Math.abs(r.elbow()-last.elbow())<.032 && Math.abs(r.reach()-last.reach())<.032
                    && Math.abs(r.close()-last.close())<.032 && Math.abs(r.latch()-last.latch())<.032))
                    h.fail("rig discontinuity "+pad+" at "+f+" "+last+" -> "+r);
                // La cara inferior de la orejeta debe descansar sobre el patín,
                // incluso al comprimirse el pistón y transferir el peso a la base.
                if(f>=2200&&f<=2352){
                    double pin=CatchProfile.height(f)+18.79;
                    h.assertTrue(Math.abs(r.rail()+r.offset()-.21-pin)<EPS
                        && r.elbow()==1 && r.reach()==1 && r.close()==1,"unsupported ship "+pad+" at "+f);
                }
                last=r;
            }
            var touch=CatchProfile.rig(2200,compact);
            var compressed=CatchProfile.rig(2212,compact);
            h.assertTrue(Math.abs(touch.rail()-28.70)<EPS && Math.abs(touch.offset())<EPS
                && touch.latch()==0 && compressed.latch()==1 && compressed.rail()==touch.rail()
                && Math.abs(compressed.offset()+.73)<EPS,"shoe compression "+pad);
            h.assertTrue(Math.abs(CatchProfile.height(2320))<EPS && parked(CatchProfile.rig(2422,compact),19),
                "fold before parking "+pad);
        }
        h.succeed();
    }
}
