package ar.orbital;

import net.minecraft.core.BlockPos;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Espina de la ISS. Las dos semialas comparten la misma plantilla reflejada en X. */
final class StationWings {
    private static final int HEIGHT=10, Z=-3, END=54, PITCH=32, LENGTH=30;
    private static final int LIMIT=1+(960-END)/PITCH;
    private static final String TRUSS="orb_truss_iss", BEARING="orb_giro_iss";
    private static final Map<BlockPos,String> ROOT=section(true), EXTENSION=section(false);

    private StationWings(){}

    static boolean canExtend(int sets){return sets>=0&&sets<LIMIT;}

    // Las dos mitades se instalan en una sola entrega. Verificar el último
    // empalme de cada mitad antes de construir el siguiente tramo de viga.
    static BlockPos joint(BlockPos origin,int sets,int side){
        return origin.offset(side*(END+(sets-1)*PITCH),HEIGHT,Z);
    }

    // El plan de la estación comprueba todo el volumen antes de escribir el primer bloque.
    // No se vuelven a colocar los apoyos de y=5 e y=6, instalados al crear el núcleo.
    static void wings(Map<BlockPos,String> plan,BlockPos origin,int sets){
        if(!canExtend(sets))throw new IllegalArgumentException("Ampliación fuera de la parcela orbital");
        int shift=sets*PITCH;
        var pieces=sets==0?ROOT:EXTENSION;
        for(var entry:pieces.entrySet()){
            BlockPos local=entry.getKey();
            int x=local.getX()+shift;
            plan.put(origin.offset(x,local.getY(),local.getZ()),entry.getValue());
            if(x>0)plan.put(origin.offset(-x,local.getY(),local.getZ()),entry.getValue());
        }
    }

    // Las consultas de pertenencia usan las mismas celdas de la geometría.
    // Un bloque roto sigue perteneciendo a la estación. Los huecos no se reservan.
    static boolean contains(BlockPos origin,BlockPos p,int sets){
        int x=Math.abs(p.getX()-origin.getX()),y=p.getY()-origin.getY(),z=p.getZ()-origin.getZ();
        if(y==6)return x==4&&z==0;
        if(sets<=0||y<7||y>HEIGHT+1||x>960||Math.abs(z-Z)>LENGTH+2)return false;
        int section=x<=END?0:1+(x-END-1)/PITCH;
        if(section>=sets||section>=LIMIT)return false;
        return (section==0?ROOT:EXTENSION).containsKey(new BlockPos(x-section*PITCH,y,z));
    }

    private static Map<BlockPos,String> section(boolean first){
        var cells=new LinkedHashMap<BlockPos,String>();
        if(first){
            // Dos ménsulas escalonadas. No se cruza el vidrio del núcleo en |x|<=2, |z|<=1.
            for(int y=7;y<=9;y++)put(cells,4,y,0,"orb_celosia");
            put(cells,4,HEIGHT,0,"orb_chasis");
            put(cells,4,8,-1,"orb_celosia");
            put(cells,4,9,-1,"orb_revestido");
            put(cells,4,HEIGHT,-1,"orb_celosia");
        }

        // Cordones longitudinales con revestimiento discontinuo. El sector central
        // es más angosto para librar tanto el óculo como el corredor de Dragon.
        for(int x=first?0:END-PITCH+1;x<=END;x++){
            boolean root=x<=25&&first;
            boolean pivot=x==32||x==48;
            boolean radiator=first&&(x==11||x==17||x==23);
            boolean joint=x==4||x==8||x==25||x==40||x==END;
            put(cells,x,HEIGHT,Z,pivot?BEARING:joint?"orb_chasis":TRUSS);
            // Los ejes de cada radiador se enchufan en una placa maciza de la
            // viga. El centro de la cara lateral de una celosía abierta es hueco.
            put(cells,x,HEIGHT,Z+1,pivot||radiator?"orb_nucleo_solar":TRUSS);
            if(x>6)put(cells,x,HEIGHT,Z-1,pivot||radiator&&x==23?"orb_nucleo_solar":TRUSS);
            if(root||pivot||x==31||x==33||x==47||x==49){
                put(cells,x,HEIGHT-1,Z,TRUSS);
                put(cells,x,HEIGHT-1,Z+1,x==4?"orb_chasis":TRUSS);
            }
            if(root&&x>6){
                put(cells,x,HEIGHT-1,Z-1,TRUSS);
                if(x%6<4)put(cells,x,HEIGHT+1,Z,"manta_blanca");
            }
            if(pivot)put(cells,x,HEIGHT+1,Z,"orb_revestido");
        }
        if(first){
            // Radiadores de servicio. Cada paño tiene una rótula sobre el eje
            // central y una calle libre para ver la estructura entre paños.
            for(int hub=11;hub<=23;hub+=6)radiator(cells,hub,1,9);
            radiator(cells,23,-1,7);
        }
        for(int hub=32;hub<=48;hub+=16){
            blankets(cells,hub,-1,"orb_ala_oro");
            blankets(cells,hub,1,"orb_ala_azul");
        }
        return Collections.unmodifiableMap(cells);
    }

    private static void radiator(Map<BlockPos,String> cells,int hub,int sign,int length){
        put(cells,hub,HEIGHT,Z+2*sign,BEARING);
        for(int d=3;d<3+length;d++)for(int x=hub-2;x<=hub+2;x++)
            put(cells,x,HEIGHT,Z+d*sign,"orb_radiador_iss");
    }

    // Ocho pares de mantas por entrega. Hojas independientes de 5×30 y un mástil
    // central que deja pasar la luz a ambos lados de su alma.
    private static void blankets(Map<BlockPos,String> cells,int hub,int sign,String face){
        put(cells,hub,HEIGHT,Z+2*sign,BEARING);
        for(int d=3;d<3+LENGTH;d++){
            int z=Z+d*sign;
            put(cells,hub,HEIGHT,z,"orb_larguero");
            for(int i=1;i<=5;i++){
                put(cells,hub-i,HEIGHT,z,face);
                put(cells,hub+i,HEIGHT,z,face);
            }
        }
    }

    private static void put(Map<BlockPos,String> cells,int x,int y,int z,String key){
        var p=new BlockPos(x,y,z);
        if(cells.putIfAbsent(p,key)!=null)throw new IllegalStateException("Dos piezas de la viga en "+p);
    }
}
