package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;

/** Secuencias de servidor. Las posiciones y los intervalos corresponden a Portico.
 * No hay bucles de reproducción ni llamadas al renderizador desde el servidor. */
final class RecoveryAudio {
    private RecoveryAudio(){}

    private static void play(Machine m,BlockPos at,String name,float volume,float pitch){
        var level=m.getLevel();
        if(level!=null&&!level.isClientSide)
            level.playSound(null,at,Orbital.sounds.get(name).get(),SoundSource.BLOCKS,volume,pitch);
    }

    static void boosterTick(Machine m,int age){
        var pad=Frames.axis(m).above();
        var drive=pad.offset(-6,12,0);
        if(BoosterRecovery.phase(m)==BoosterRecovery.Phase.LOST){
            if(age==BoosterRecovery.CAPTURE){
                play(m,pad.above(7),"engine",1.8f,1.35f);
                play(m,drive,"alarm",1.25f,1.12f);
            }
            return;
        }
        switch(age){
            case 1420 -> play(m,drive,"winch",2.1f,.92f);
            case 1440 -> play(m,pad.above(13),"descent",3.2f,1);
            case 1630 -> play(m,drive,"winch",2.1f,70f/90);
            case 1720 -> play(m,pad.above(29),"capture",3.1f,.86f);
            case 1732 -> play(m,drive,"lock",2.2f,.75f);
            case 1840 -> play(m,pad,"settle",2.2f,.85f);
            case 1892,1942 -> play(m,drive,"winch",1.62f,1.32f);
            case 2000 -> play(m,drive,"lock",1.46f,.82f);
        }
    }

    // Tiempo normalizado al recorrido del carro, independiente de la receta del servidor.
    static void restack(Machine m,int t){
        var bay=Frames.axis(m).offset(16,2,0);
        var hoist=Frames.axis(m).above(12);
        switch(t){
            case 1 -> play(m,hoist,"motor",1.65f,.89f);
            case 200 -> play(m,hoist,"winch",1.65f,.91f);
            case 500 -> play(m,hoist,"lock",1.74f,.88f);
            case 560,780,1000 -> play(m,hoist,"winch",1.7f,.74f);
            case 1160 -> play(m,bay,"lock",1.7f,.92f);
            case 1220 -> play(m,bay,"winch",1.65f,.76f);
            case 1320 -> play(m,bay,"motor",1.8f,.81f);
            case 1560 -> play(m,bay.west(8),"motor",1.65f,.86f);
            case 1800 -> play(m,bay.west(16),"winch",1.36f,.75f);
            case 1960 -> play(m,bay.west(16),"settle",1.7f,.84f);
            case 2000,2230 -> play(m,hoist,"winch",1.62f,.83f);
        }
    }

    // Se llama después de entregar la carga y de completar cualquier trasvase.
    // Un vuelo detenido en el tick 1800 o pendiente de salida en 3000 queda mudo.
    static void returnTick(Machine m,int flight){
        if(flight<1820||flight>2520||m.vehicle.isEmpty()||
           m.vehicle.equals("desechable")||m.mission.equals("tanque_aux"))return;
        var pad=Frames.axis(m).above();
        if(Launch.light(m.vehicle)){
            // 14 s de frenado a 1,12× ocupan 250 ticks hasta el contacto.
            switch(flight){
                case 2070 -> play(m,pad.above(11),"descent",3.1f,1.12f);
                case 2150 -> play(m,pad.above(12),"motor",2.1f,.84f);
                case 2300 -> play(m,pad.above(2),"lock",1.84f,.91f);
                case 2320 -> play(m,pad,"settle",2.3f,1.04f);
                case 2326 -> play(m,pad.above(9),"motor",1.9f,.74f);
                case 2390 -> play(m,pad.above(9),"lock",1.87f,1.18f);
            }
            return;
        }

        // El sonido de la aproximación se irradia desde el eje de la torre.
        // Los actuadores suenan en su bancada y el impacto, en los pernos a Y+28,7.
        boolean compact=m.state.getBoolean("compact");
        boolean switching=!m.state.getBoolean("away")&&BoosterRecovery.ticks(m)>=BoosterRecovery.CAPTURE;
        var drive=pad.offset(-6,12,0);
        if(BoosterRecovery.caught(m)){
            switch(flight){
                case 1870 -> play(m,pad,"motor",1.32f,.95f);
                case 1908 -> play(m,pad,"lock",1.5f,.86f);
                case 1934 -> play(m,pad.east(6),"motor",1.74f,.75f);
                case 2034 -> play(m,pad.east(16),"winch",1.5f,1.25f);
                case 2058 -> play(m,pad.east(16),"settle",1.6f,.91f);
                case 2076 -> play(m,pad.east(16),"open",1.5f,1.2f);
            }
        }
        switch(flight){
            case 1820 -> {if(compact)play(m,drive,"winch",2.1f,70f/110);}
            case 1900 -> {if(!compact&&!switching)play(m,drive,"winch",1.6f,1.95f);}
            case 1920 -> play(m,pad.above(14),"descent",3.6f,1);
            case 1930 -> {if(!switching)play(m,drive,"winch",2.45f,70f/130);}
            case 2000 -> {if(switching)play(m,drive,"winch",2.15f,70f/105);}
            case 2060 -> {if(!switching)play(m,drive,"lock",1.9f,.87f);}
            case 2105 -> {if(switching)play(m,drive,"lock",1.9f,.87f);}
            case 2110 -> play(m,drive,"winch",2.45f,70f/80);
            case 2190 -> play(m,drive,"lock",1.9f,1.08f);
            case 2200 -> play(m,pad.above(29),"capture",3.2f,1);
            case 2212 -> play(m,drive,"lock",2.2f,.78f);
            case 2250 -> play(m,drive,"winch",2.5f,1);
            case 2320 -> play(m,pad,"settle",2.3f,.88f);
            case 2352 -> play(m,drive,"open",1.75f,1.45f);
            case 2372 -> play(m,drive,"winch",2.2f,70f/50);
            case 2422 -> {
                play(m,drive,"lock",1.95f,1.12f);
                play(m,drive,"winch",1.7f,70f/(compact?98:58));
            }
            case 2480 -> {if(!compact)play(m,drive,"lock",1.4f,.9f);}
            case 2520 -> {if(compact)play(m,drive,"lock",1.4f,.9f);}
        }
    }

    // Un solo tick pagado por invocación. Los 60 s finales son del erector.
    // Un revuelo reserva además los 60 s iniciales para tender la etapa recuperada.
    static void falconAssembly(Machine m){
        int tick=m.progress;
        if(tick<=0||tick>=m.work||!Launch.light(m.recipe))return;
        var pad=Frames.axis(m).above();
        var mast=pad.south(11);
        boolean reuse=m.recipe.startsWith("revuelo")||m.recipe.equals("estreno_dragon");
        int lead=reuse?1200:0;
        if(tick<=lead){
            switch(tick){
                case 2 -> play(m,pad,"open",1.1f,.87f);
                case 240 -> play(m,mast,"winch",1.45f,.71f);
                case 820 -> play(m,mast.south(8),"motor",1.42f,.88f);
                case 1199 -> play(m,mast,"lock",1.2f,.95f);
            }
            return;
        }
        int lift=tick-(m.work-1200);
        if(lift>=0){
            switch(lift){
                case 0 -> play(m,mast,"winch",1.45f,.78f);
                case 192 -> play(m,mast.south(7),"motor",1.33f,.89f);
                case 384 -> play(m,mast,"lock",1.24f,.92f);
                case 394 -> play(m,mast,"winch",1.55f,.64f);
                case 780 -> play(m,mast,"motor",1.42f,.81f);
                case 1080 -> play(m,pad,"lock",1.28f,.82f);
                case 1140 -> play(m,pad,"motor",1.26f,.93f);
            }
            return;
        }

        // Portico.Falcon.line normaliza este intervalo entre 0 y 1. La
        // primera etapa de un revuelo ya está armada y no se vuelve a soldar.
        int elapsed=tick-lead,span=m.work-lead-1200;
        if(!reuse){
            int seam=elapsed-Math.round(.28f*span);
            if(elapsed==Math.round(.04f*span))play(m,mast.south(7),"motor",1.4f,.9f);
            if(seam==0)play(m,mast.south(5),"lock",1.24f,1);
            if(seam>=0&&elapsed+38<=Math.round(.58f*span)&&seam%48==8){
                int joint=Math.min(2,10*seam/span);
                var head=pad.offset(0,3,14+Math.round(2.5f*joint));
                play(m,head,"weld",1.32f,.96f+.02f*((seam/48)%5));
            }
            if(elapsed==Math.round(.56f*span))play(m,mast,"motor",1.34f,1.12f);
            if(elapsed==Math.round(.71f*span))play(m,mast,"lock",1.26f,1.05f);
        }
        // Segunda etapa, carga y valvas de la cofia, sobre los carros del sur.
        var upper=pad.offset(0,3,24);
        var cargo=upper.south(5);
        if(elapsed==Math.round(.48f*span))play(m,upper,"winch",1.65f,.92f);
        if(elapsed==Math.round(.68f*span))play(m,upper,"lock",1.6f,.86f);
        if(elapsed==Math.round(.70f*span))play(m,cargo,"motor",1.78f,.84f);
        if(elapsed==Math.round(.86f*span))play(m,cargo,"lock",1.8f,1.12f);
        if(!Launch.dragon(m.recipe)&&elapsed==Math.round(.87f*span))play(m,cargo,"winch",1.78f,1.1f);
        if(elapsed==Math.round(.98f*span))play(m,cargo,"scan",1.66f,1);
    }
}
