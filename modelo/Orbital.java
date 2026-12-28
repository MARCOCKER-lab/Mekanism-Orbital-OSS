import java.util.*;
import java.io.*;

/** Modelo de dominio Java 17. Sin arranque de Forge ni acceso a un mundo. */
public final class Orbital {
    static void require(boolean ok) { if (!ok) throw new IllegalStateException(); }

    // Los doce juegos quedan en custodia al aceptar el manifiesto.
    record Portico(int tick, int anillos, long fe) implements Serializable {
        Portico() {this(0,0,0);}
        Portico paso(int disponible, boolean libre) {
            if (disponible < 600 || !libre || tick >= 36000) return this;
            int t = tick+1;
            int hechos = Math.max(0,Math.min(6,(t-2400)/1200))
                       + Math.max(0,Math.min(6,(t-15600)/1200));
            return new Portico(t,hechos,fe+600);
        }
        double arco() {
            int inicio=tick>=15600?15600:2400;
            if (tick<inicio || tick>=inicio+7200) return 0;
            return Math.max(0,Math.min(1,((tick-inicio)%1200-560)/400.0));
        }
    }

    record Destino(UUID equipo,String id) implements Serializable {}
    record Punto(int x,int z) implements Serializable {}
    record Muestra(double pendiente, String suelo, double temperatura) implements Serializable {
        boolean valida() {
            return Double.isFinite(pendiente) && pendiente>=0 && pendiente<=90
                && suelo!=null && !suelo.isBlank() && Double.isFinite(temperatura);
        }
    }
    static boolean informar(Set<Destino> informes,Destino d,Map<Punto,Muestra> datos,
                            Punto zona,boolean baliza,boolean enlaceTierra) {
        if (!baliza || !enlaceTierra || datos.size()<3 || !datos.containsKey(zona)
            || !datos.values().stream().allMatch(Muestra::valida)) return false;
        Muestra m=datos.get(zona);
        return m.pendiente<=8 && Set.of("regolito","basalto").contains(m.suelo)
            && informes.add(d);
    }
    record Tanque(int ch4,int lox) implements Serializable {
        Tanque { require(ch4>=0&&lox>=0&&ch4<=96000&&lox<=96000); }
        boolean lleno(){return ch4==96000&&lox==96000;}
    }
    // Se sustituyen las dos cuentas juntas. La revisión del manifiesto vive en el servidor.
    record Descarga(Tanque auxiliar,Tanque carga,int revision) implements Serializable {
        Descarga paso(int esperado, boolean energia,boolean lineaA,boolean lineaB) {
            if(!energia||esperado!=revision) return this;
            int a=lineaA?Math.min(10,Math.min(96000-auxiliar.ch4,carga.ch4)):0;
            int b=lineaB?Math.min(10,Math.min(96000-auxiliar.lox,carga.lox)):0;
            if(a+b==0)return this;
            return new Descarga(new Tanque(auxiliar.ch4+a,auxiliar.lox+b),
                    new Tanque(carga.ch4-a,carga.lox-b),revision+1);
        }
    }
    static boolean abrir(boolean informe,boolean sat,boolean iss,boolean acoplado,Tanque t){
        return informe && sat && iss && acoplado && t.lleno();
    }
    enum Fase { ISS, ORBITA, TRANSFERIDA, SUELO, REENCUENTRO, REGRESO }
    record Viaje(Fase fase,int nave,int capsula,int gastado) implements Serializable {
        Viaje { require(nave>=0&&capsula>=0&&gastado>=0&&nave+capsula+gastado==96); }
        Viaje avanzar(Fase esperada, boolean l01) {
            if(fase!=esperada)return this;
            return switch(fase) {
                case ISS -> new Viaje(Fase.ORBITA,nave-36,0,gastado+36);
                case ORBITA -> l01 ? new Viaje(Fase.TRANSFERIDA,nave-24,24,gastado) : this;
                case TRANSFERIDA -> l01 ? new Viaje(Fase.SUELO,nave,capsula-12,gastado+12) : this;
                case SUELO -> new Viaje(Fase.REENCUENTRO,nave,capsula-12,gastado+12);
                case REENCUENTRO -> new Viaje(Fase.REGRESO,nave-24,0,gastado+24);
                case REGRESO -> this;
            };
        }
    }
    record Orden(boolean mayor,boolean motor,int indice) implements Serializable {}
    static final class Serie implements Serializable {
        private static final long serialVersionUID=1;
        final UUID id;
        final Set<UUID> recuperadas=new HashSet<>();
        Orden orden;
        Serie(UUID id){this.id=id;}
        void capturar(UUID vuelo,int motores,int porcentaje){
            if(recuperadas.contains(vuelo))return;
            require(orden==null&&motores>0&&porcentaje>=0&&porcentaje<=100);
            recuperadas.add(vuelo);
            int vuelta=recuperadas.size();
            boolean mayor=vuelta%5==0;
            var rng=new SplittableRandom(id.getMostSignificantBits()^id.getLeastSignificantBits()^vuelta);
            boolean cambiar=mayor&&rng.nextInt(100)<porcentaje;
            orden=new Orden(mayor,cambiar,cambiar?rng.nextInt(motores):-1);
        }
        void cerrar(boolean piezas,boolean motorInstalado){
            if(orden!=null&&piezas&&(!orden.motor||motorInstalado))orden=null;
        }
    }
    record Noche(long fe,int saldoO2,int segundosCubiertos) {}
    // Dos personas, con CO2, filtros y agua disponibles. Corte a 0 FE.
    static Noche noche(int minutos,int bandejas,long bateria,int oxigeno) {
        require(minutos>0&&minutos<=10080&&bandejas>=0&&bandejas<=8&&bateria>=0&&oxigeno>=0);
        int s=minutos*60;
        int activos=(int)Math.min(s,bateria/4000);
        int saldo=oxigeno-2*s+activos*(bandejas/4);
        return new Noche(4000L*s,saldo,activos);
    }

    // Copia solo datos locales creados en esta prueba, nunca paquetes ni NBT del usuario.
    static <T extends Serializable> T copia(T objeto,Class<T> tipo) throws Exception {
        var bytes=new ByteArrayOutputStream();
        try(var out=new ObjectOutputStream(bytes)){out.writeObject(objeto);}
        try(var in=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))){
            return tipo.cast(in.readObject());
        }
    }
    static long casos;
    static void probar(boolean ok,String nombre){
        if(!ok)throw new AssertionError(nombre);
        casos++;
    }
    public static void main(String[] args) throws Exception {
        Portico p=new Portico();
        for(int i=0;i<5560;i++)p=p.paso(600,true);
        probar(p.anillos==2 && p.arco()==0.5,"04:38");
        Portico congelado=p;
        for(int i=0;i<200;i++) p=p.paso(599,true);
        p=copia(p,Portico.class);
        probar(congelado.equals(p)&&p.paso(600,false).equals(p),"corte y volumen ocupado");
        for(int i=5560;i<36000;i++)p=p.paso(600,true);
        probar(p.tick==36000&&p.fe==21600000&&p.anillos==12&&p==p.paso(600,true),"montaje");
        var equipo=new UUID(3,5);
        var luna=new Destino(equipo,"mekorbital:moon");
        Set<Destino> informes=new HashSet<>();
        var zona=new Punto(0,0);
        var datos=new HashMap<Punto,Muestra>();
        for(int x:new int[]{0,16,16})datos.put(new Punto(x,0),new Muestra(3,"regolito",10));
        probar(!informar(informes,luna,datos,zona,true,true),"punto repetido");
        datos.put(new Punto(32,0),new Muestra(6,"brecha",-55));
        probar(!informar(informes,luna,datos,zona,true,false),"sin enlace");
        probar(informar(informes,luna,datos,zona,true,true),"informe");
        probar(!informar(informes,luna,datos,zona,true,true)
             &&!informes.contains(new Destino(equipo,"mekorbital:mars"))
             &&!informes.contains(new Destino(new UUID(3,6),luna.id)),"aislamiento");
        Tanque t=new Tanque(0,0);
        for(int viaje=1;viaje<=6;viaje++){
            Descarga d=new Descarga(t,new Tanque(16000,16000),0);
            for(int k=0;k<1600;k++){
                int anterior=d.revision;
                d=d.paso(anterior,true,true,k!=200);
                if(k==201){
                    d=copia(d,Descarga.class);
                    probar(d==d.paso(anterior,true,true,true)&&d==d.paso(d.revision,false,true,true),"corte y reenvío");
                }
                probar(d.auxiliar.ch4+d.carga.ch4==16000*viaje
                     &&d.auxiliar.lox+d.carga.lox==16000*viaje,"conservación");
            }
            probar(!d.auxiliar.lleno()&&d.carga.lox==10,"línea independiente");
            t=d.paso(d.revision,true,true,true).auxiliar;
            probar(t.lleno()==(viaje==6),"seis cisternas");
        }
        for(int i=0;i<16;i++)
            probar(abrir((i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0,t)==(i==15),"cuatro condiciones "+i);
        probar(!abrir(true,true,true,true,new Tanque(96000,95999)),"falta 1 mB");
        Viaje v=new Viaje(Fase.ISS,96,0,0).avanzar(Fase.ISS,false);
        probar(v==v.avanzar(Fase.ORBITA,false),"espera de L-01");
        v=v.avanzar(Fase.ORBITA,true);
        v=copia(v,Viaje.class);
        probar(v.nave==36&&v.capsula==24&&v==v.avanzar(Fase.ORBITA,true),"transferencia única");
        v=v.avanzar(Fase.TRANSFERIDA,true).avanzar(Fase.SUELO,false).avanzar(Fase.REENCUENTRO,false);
        probar(v.fase==Fase.REGRESO&&v.gastado==84&&v.nave==12&&v.capsula==0,"regreso sin señal");
        for(int porcentaje:new int[]{0,25,100}){
            Serie a=new Serie(equipo);
            for(int i=1;i<=10;i++){
                UUID vuelo=new UUID(9,i);
                a.capturar(vuelo,6,porcentaje);
                Orden antes=a.orden;
                a=copia(a,Serie.class);
                a.capturar(vuelo,6,100-porcentaje);
                probar(antes.equals(a.orden)&&a.recuperadas.size()==i&&antes.mayor==(i%5==0),"serie "+i);
                if(porcentaje!=25)probar(antes.motor==(antes.mayor&&porcentaje==100),"azar forzado");
                if(antes.motor){
                    a.cerrar(true,false);
                    probar(a.orden!=null&&antes.indice>=0&&antes.indice<6,"falta motor");
                }
                a.cerrar(true,true);
            }
        }
        probar(noche(40,8,12000000,6000).equals(new Noche(9600000,6000,2400)),"dos personas");
        probar(noche(40,7,12000000,6000).saldoO2==3600,"un grupo incompleto");
        probar(noche(40,8,0,6000).saldoO2==1200,"reserva sin corriente");
        System.out.println("OK · "+casos+" comprobaciones internas en dominio Java 17, incluidas las de conservación por tick.");
    }
}
