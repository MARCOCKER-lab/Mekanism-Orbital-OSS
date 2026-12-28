package ar.orbital;

/** La secuencia de demostración utiliza las mismas bisagras que el vehículo en órbita. */
final class OrbitalPayload {
    private OrbitalPayload(){}
    static void draw(Hull h,String mission,double deployment){
        YardVisualPayload.draw(h,mission,0,deployment);
    }
}
