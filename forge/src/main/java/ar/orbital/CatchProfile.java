package ar.orbital;

/** Altura de la falda de Starship sobre la plataforma. El servidor y el
 * pórtico usan el mismo reloj, incluso durante la compresión del patín. */
final class CatchProfile {
    private CatchProfile(){}
    // Todas las cotas son relativas al plano de apoyo de la nave. Los carros
    // no se guardan bajo la plataforma, ni siquiera en la base de prueba.
    static final double PIN=19, READY=PIN+9.70, COMPACT_PARK=10.5, TOWER_PARK=24.5;
    record Rig(double rail,double offset,double elbow,double reach,double close,double latch){}

    private static double step(double tick,double from,double to){
        double u=Math.min(1,Math.max(0,(tick-from)/(to-from)));
        return u*u*(3-2*u);
    }

    static double height(double f){
        if(f<2200){
            // Al hacer contacto, la velocidad coincide con la del pistón.
            return 9.70+170.3*(1-step(f,1800,2200))+.73/6*(2200-f)*step(f,2160,2200);
        }
        if(f<2212){
            double u=(2212-f)/12;
            return 8.97+.73*u*u;
        }
        return (8.97+.23*step(f,2212,2227)-.12*step(f,2227,2244))*(1-step(f,2250,2320));
    }

    // Primero sale la horquilla del perno. Sólo después de plegar ambos
    // brazos el carro regresa a la misma posición que tenía antes del vuelo.
    static Rig rig(double f,boolean compact){
        double park=compact?COMPACT_PARK:TOWER_PARK;
        double approach=step(f,compact?1820:1900,1930);
        double rail=park+(READY-park)*approach-.62*step(f,2227,2244)
                    -9.08*step(f,2250,2320)+(park-PIN)*step(f,2422,compact?2520:2480);
        double offset=f<2200?0:f<2352?PIN+height(f)-rail:
            -.28*(step(f,2364,2372)-step(f,2391,2410));
        return new Rig(rail,offset,step(f,1930,1980)-step(f,2405,2422),
            step(f,1965,2060)-step(f,2391,2410),step(f,2110,2190)-step(f,2372,2391),
            step(f,2200,2212)-step(f,2352,2364));
    }
}
