package ar.orbital;

/** El estado real del enlace viene del servidor. La predicción sólo describe la geometría. */
record FlightWindows(int repeaters,int satelliteFE,int groundFE,boolean linked,boolean demo,boolean l01,Fuel fuel){
    // La cápsula guarda su propia reserva. El tanque ya pagó subida y bajada al separarse.
    record Fuel(int methane,int lox,int ascent,boolean travelling,boolean transferred){
        int lots(){return Math.min(methane,lox)/1000;}
        int milestone(){
            if(travelling)return transferred?36:60;
            return transferred&&lots()==12?12:96;
        }
    }

    static FlightWindows read(String[] lines){
        if(lines.length<5||!lines[4].startsWith("@"))return null;
        String[] fields=lines[4].substring(1).split("\\|",-1);
        // El escritorio desconectado sólo conoce su red, nunca las reservas remotas.
        if(fields.length!=5&&fields.length!=11)return null;
        int[] a=new int[fields.length];
        try{for(int i=0;i<a.length;i++)a[i]=Integer.parseInt(fields[i]);}
        catch(NumberFormatException invalid){return null;}
        Fuel fuel=a.length==11?new Fuel(a[6],a[7],a[5],a[9]!=0,a[10]!=0):null;
        return new FlightWindows(a[0],a[1],a[2],a[3]!=0,a[4]!=0,a.length==11&&a[8]!=0,fuel);
    }

    String status(Forecast f,boolean lunar){
        if(repeaters<1)return "Sin repetidor";
        if(lunar&&!l01)return "Falta L-01";
        if(linked)return demo?"Enlace de prueba":"Enlace activo";
        if(groundFE<800)return "Radio sin energía";
        if(satelliteFE<=0)return "Satélite sin energía";
        return f.visible(0)?"Sin enlace":"Fuera de cobertura";
    }

    // Worlds.server comprueba el enlace cada 20 ticks. Un ciclo completo dura 720 muestras.
    // Se precalcula una vez para que mover el cursor no dispare cientos de cálculos trigonométricos.
    private static final int ORBIT=720,SUN=4;
    private static final boolean[][] active=new boolean[5][ORBIT];
    private static final int[][] next=new int[5][ORBIT];
    static{
        for(int row=0;row<=SUN;row++){
            for(int s=0;s<ORBIT;s++){
                active[row][s]=row==SUN?Worlds.sun(20L*s):Worlds.coverage(20L*s,row);
            }
            int wait=0;
            for(int i=2*ORBIT-1;i>=0;i--){
                int s=i%ORBIT;
                if(active[row][s]!=active[row][(s+1)%ORBIT])wait=1;
                else if(wait>0)wait++;
                next[row][s]=wait;
            }
        }
    }
    Forecast forecast(long gameTime){
        return new Forecast(Math.max(0,Math.min(3,repeaters)),Math.floorMod(gameTime,ORBIT*20)/20);
    }
    static String clock(int seconds){return seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;}
    record Forecast(int row,int second){
        boolean visible(int offset){return active[row][(second+offset)%ORBIT];}
        boolean sun(int offset){return active[SUN][(second+offset)%ORBIT];}
        int radioChange(){return next[row][second];}
        int sunChange(){return next[SUN][second];}
        String coverage(){
            if(row==0)return "Sin cobertura";
            if(radioChange()==0)return "Cobertura continua";
            return (visible(0)?"Fin de ventana en ":"Ventana en ")+clock(radioChange());
        }
        String eclipse(){return (sun(0)?"Eclipse en ":"Sol en ")+clock(sunChange());}
    }
}
