package ar.orbital;

/** Lado servidor. El ciclo de trabajo marca los golpes y las pausas interrumpen la secuencia. */
final class WorkshopEffects {
    static final String LINK="link", SEARCH="search", ACTIVE="active";

    static void start(Machine m){
        // El controlador tiene su propia secuencia en Launch. Las demás máquinas esperan
        // al primer tick pagado para no sonar al reservar ingredientes sin alimentación.
        if(m.kind().equals("controlador"))m.sound("cycle",.6f,1);
    }
    private static void firstTick(Machine m){
        switch(m.kind()){
            case "laminador"->stroke(m);
            case "banco"->{
                if(framed(m)){
                    if(m.work<240)m.sound("lock",.23f,1.10f);
                    else m.sound("motor",.29f,1.05f);
                }else m.sound("motor",.26f,1.2f);
            }
            case "nucleo"->m.sound("vent",.31f,.94f);
            case "compactador"->m.sound("motor",.28f,m.work<80?1.30f:.83f);
            case "fundidor_hielo"->m.sound("open",.29f,1.24f);
        }
    }
    // El ataque de la prensa cae a los 1,33 s. Repartir los golpes por ciclo
    // evita estirar la muestra de audio hasta que no coincida con la matriz.
    static int strokes(int work){return Math.max(3,Math.round(work*3f/160));}
    private static void stroke(Machine m){
        float pitch=Math.min(2f,(160f/3)*strokes(m.work)/Math.max(1,m.work));
        if(m.recipe.equals("aporte")||m.recipe.equals("tejido"))m.sound("motor",.24f,pitch*.85f);
        else m.sound("cycle",.37f,pitch);
    }
    static boolean framed(Machine m){
        var job=Plans.recipes.get(m.recipe);
        if(job==null)job=Plans.current("banco",m.recipe,m.work);
        return job!=null&&job.frame();
    }
    // El arco de weld.ogg está entre 0,13 y 1,45 s. Centrarlo en la pasada,
    // alternando el sentido del cabezal sin repetir una pista de fondo.
    static int passes(int work){return Math.max(2,(work+319)/320);}
    static int passAt(int work,double tick){return Math.min(passes(work)-1,(int)(tick*passes(work)/work));}
    static float weldPitch(int pass){return (pass&1)==0?1.06f:.92f;}
    static int weldStart(int work,int pass){
        return (int)Math.round((pass+.5)*work/passes(work)-15.8/weldPitch(pass));
    }
    static void tick(Machine m){
        if(m.progress<=0||m.progress>=m.work)return;
        if(m.progress==1){firstTick(m);return;}
        switch(m.kind()){
            case "laminador"->{
                int hits=strokes(m.work);
                if(m.progress*hits/m.work!=(m.progress-1)*hits/m.work)stroke(m);
            }
            case "banco"->{
                int pass=passAt(m.work,m.progress);
                if(m.progress==weldStart(m.work,pass)&&framed(m))m.sound("weld",.25f,weldPitch(pass));
                if(m.work>=100&&m.progress==m.work/2&&!framed(m))m.sound("scan",.18f,1.10f);
            }
            case "nucleo"->{
                if(m.progress==m.work/2)m.sound("motor",.23f,.78f);
            }
            case "compactador"->{
                if(m.progress==m.work*3/5)m.sound("lock",.32f,.7f);
            }
            case "fundidor_hielo"->{
                if(m.progress==m.work/4)m.sound("vent",.18f,1.13f);
            }
        }
    }
    static void finish(Machine m){
        switch(m.kind()){
            case "laminador"->m.sound("lock",.31f,.96f);
            case "banco"->m.sound("lock",.29f,1.28f);
            case "nucleo"->m.sound("open",.28f,.83f);
            case "compactador"->m.sound("open",.29f,1.05f);
            case "fundidor_hielo"->m.sound("lock",.21f,1.36f);
            default->m.sound("lock",.5f,1.15f);
        }
    }
    // Se llama al descontar el hielo y acreditar el agua, antes de facility en el mismo tick.
    static void iceBatch(Machine m){
        m.state.putLong("iceBatchEnd",m.getLevel().getGameTime()+20);
    }
    // Se consulta la reserva real una vez por segundo. Solo se sincronizan los cambios de estado.
    static void facility(Machine m,long time){
        String kind=m.kind();
        if(!kind.equals("escritorio")&&!kind.equals("puesto_radio")&&!kind.equals("reciclador")
            &&!kind.equals("cultivos")&&!kind.equals("planta_lunar"))return;
        var level=m.getLevel();
        if(level==null||level.isClientSide||level.getServer()==null||m.team.isEmpty())return;
        var data=Book.get(level.getServer()).teams.getCompound(m.team);
        boolean moon=level.dimension()==Orbital.MOON;
        int power=data.getInt(moon?"baseFE":"issFE");
        String state=switch(kind){
            case "escritorio"->!m.live?"":data.getBoolean("signal")?LINK:SEARCH;
            case "puesto_radio"->power<=0?"":data.getBoolean("signal")&&(!moon||data.getBoolean("l01"))?LINK:SEARCH;
            case "reciclador"->!moon&&power>0&&data.getBoolean("iss_reciclaje")&&data.getInt("issFilter")>0?ACTIVE:"";
            case "cultivos"->moon&&data.getBoolean("huertaLit")&&data.getInt("trays")>=4&&data.getInt("water")>0?ACTIVE:"";
            case "planta_lunar"->m.state.getLong("iceBatchEnd")>time?ACTIVE:"";
            default->"";
        };
        if(moon&&kind.equals("cultivos"))GreenhouseLights.update(m,data,state.equals(ACTIVE));
        if(state.equals(m.info))return;
        // Evitar ráfagas de avisos si la red de radio o la alimentación fluctúan.
        if((state.equals(LINK)||state.equals(ACTIVE))&&time>=m.state.getLong("nextServiceSound")){
            if(state.equals(LINK))m.sound("radio",.19f,kind.equals("escritorio")?1:.86f);
            else if(kind.equals("planta_lunar"))m.sound("vent",.17f,1.31f);
            else m.sound(kind.equals("reciclador")?"motor":"open",.16f,.83f);
            m.state.putLong("nextServiceSound",time+600);
        }
        m.info=state;
        m.sync();
    }
}
