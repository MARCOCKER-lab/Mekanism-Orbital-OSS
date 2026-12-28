package ar.orbital;

import mekanism.common.capabilities.Capabilities;
import mekanism.common.integration.energy.forgeenergy.ForgeStrictEnergyHandler;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/** Permisos de automatización. Una dirección es siempre la cara del bloque, no la del tubo. */
final class SideConfig {
    static final int ITEM=0, FLUID=1, GAS=2, ENERGY=3;
    static final byte IN=1, OUT=2, BOTH=IN|OUT;
    private static final Direction[] FACES=Direction.values();
    private static final String[] OFF={"off0","off1","off2","off3","off4","off5"};
    private static final String KEY="sideModes";
    private final byte[] defaults=new byte[4];
    private final byte[] modes=new byte[FACES.length*defaults.length];

    SideConfig(Machine m){
        String kind=m.kind();
        if(kind.startsWith("puerto_"))return;
        if(kind.equals("parabola")){
            defaults[ENERGY]=IN;
            for(Direction face:FACES)if(face.getAxis().isHorizontal())restore(face);
            return;
        }
        defaults[ITEM]=BOTH;
        defaults[ENERGY]=IN;
        defaults[GAS]=kind.equals("nucleo")?BOTH:IN;
        defaults[FLUID]=switch(kind){
            case "controlador"->IN;
            case "nucleo","fundidor_hielo"->OUT;
            default->0;
        };
        for(Direction face:FACES)restore(face);
    }
    private int index(int channel,Direction face){return face.ordinal()*defaults.length+channel;}
    private void restore(Direction face){
        System.arraycopy(defaults,0,modes,index(0,face),defaults.length);
    }
    void save(CompoundTag tag){
        tag.putByteArray(KEY,modes.clone());
    }
    void load(CompoundTag tag){
        // El pie de la parábola tiene cuatro tomas fijas. Las partidas antiguas
        // guardaron todos sus canales en cero. El aislamiento manual vive en offN.
        if(defaults[ITEM]==0&&defaults[ENERGY]==IN)return;
        byte[] saved=tag.getByteArray(KEY);
        // Las partidas anteriores no incluyen la matriz. Un modo corrupto jamás
        // habilita, por ejemplo, la extracción de energía o la carga de metano gaseoso.
        for(int i=0;i<modes.length;i++){
            byte mask=defaults[i%defaults.length];
            modes[i]=saved.length==modes.length&&(saved[i]&~mask)==0?saved[i]:mask;
        }
    }
    static boolean supported(Machine m,int channel){
        return channel>=0&&channel<m.store.sides.defaults.length&&m.store.sides.defaults[channel]!=0;
    }
    static boolean supports(Machine m,int channel,int mode){
        return supported(m,channel)&&(mode&~m.store.sides.defaults[channel])==0;
    }
    static boolean isolated(Machine m,Direction face){
        return face!=null&&m.state.getBoolean(OFF[face.ordinal()]);
    }
    static int mode(Machine m,int channel,Direction face){
        if(!supported(m,channel)||isolated(m,face))return 0;
        SideConfig sides=m.store.sides;
        return face==null?sides.defaults[channel]:sides.modes[sides.index(channel,face)];
    }
    static int next(Machine m,int channel,Direction face,boolean reverse){
        int current=mode(m,channel,face);
        for(int i=0;i<4;i++){
            current=(current+(reverse?-1:1))&BOTH;
            if(supports(m,channel,current))return current;
        }
        return 0;
    }
    static String label(int mode){
        return switch(mode){
            case IN->"Entrada";
            case OUT->"Salida";
            case BOTH->"Entrada y salida";
            default->"Aislado";
        };
    }
    static int channel(Capability<?> token){
        if(token==ForgeCapabilities.ITEM_HANDLER)return ITEM;
        if(token==ForgeCapabilities.FLUID_HANDLER)return FLUID;
        if(token==Capabilities.GAS_HANDLER)return GAS;
        if(token==ForgeCapabilities.ENERGY||token==Capabilities.STRICT_ENERGY)return ENERGY;
        return -1;
    }
    static boolean enabled(Machine m,Capability<?> token,Direction face){
        if(face==null)return true;
        if(m.kind().startsWith("puerto_"))return !isolated(m,face);
        return mode(m,channel(token),face)!=0;
    }
    // Si una cara estaba cerrada, el tubo no tiene una referencia para invalidar.
    // Al reabrirla avisamos también al vecino del puerto real del reactor orientado.
    static void notifyPorts(Machine m,Direction face,int channel){
        if(!m.kind().equals("nucleo"))return;
        var level=m.getLevel();
        Frames.shapes.get("nucleo").forEach((delta,type)->{
            int resource=switch(type){
                case "puerto_fe"->ENERGY;
                case "puerto_fluido"->FLUID;
                case "puerto_gas"->GAS;
                default->-1;
            };
            if(resource<0||channel>=0&&channel!=resource)return;
            var pos=m.getBlockPos().offset(Frames.offset(m,"nucleo",delta));
            var neighbor=pos.relative(face);
            if(level.hasChunkAt(pos)&&level.hasChunkAt(neighbor)&&level.getBlockEntity(pos) instanceof Machine port
                &&port.kind().equals(type)&&port.connected()==m)
                level.neighborChanged(neighbor,port.getBlockState().getBlock(),pos);
        });
    }
    @SuppressWarnings("unchecked")
    static <T> T wrap(Machine m,Capability<T> token,Direction face,T source){
        // Los puertos delegan al almacén de su núcleo, nunca a su propio inventario.
        if(face==null||m.kind().startsWith("puerto_"))return source;
        if(token==ForgeCapabilities.ITEM_HANDLER)return (T)m.store.items(face);
        if(token==ForgeCapabilities.FLUID_HANDLER)return (T)m.store.fluids(face);
        if(token==Capabilities.GAS_HANDLER)return (T)m.store.gases(face);
        if(token==ForgeCapabilities.ENERGY)return (T)m.store.energy(face);
        if(token==Capabilities.STRICT_ENERGY)return (T)new ForgeStrictEnergyHandler(m.store.energy(face));
        return source;
    }
    static void press(Machine m,ServerPlayer player,String action){
        if(player.isSpectator()||!player.isAlive()||!(player.containerMenu instanceof Panel p)
            ||p.machine!=m||!p.stillValid(player))return;
        configure(m,action);
    }
    // El cliente solicita un modo absoluto. Un mensaje repetido no hace avanzar dos veces la cara.
    static boolean configure(Machine m,String action){
        if(m.isRemoved()||m.getLevel()==null||m.getLevel().isClientSide||!supported(m,ITEM))return false;
        SideConfig sides=m.store.sides;
        if("side/reset".equals(action)){
            boolean changed=false;
            for(Direction face:FACES){
                boolean reset=isolated(m,face);
                for(int c=0;c<sides.defaults.length;c++)reset|=sides.modes[sides.index(c,face)]!=sides.defaults[c];
                if(!reset)continue;
                sides.restore(face);
                m.state.remove(OFF[face.ordinal()]);
                m.invalidateSide(face,-1);
                changed=true;
            }
            if(changed)m.setChanged();
            return changed;
        }
        if(action==null||action.length()!=10||!action.startsWith("side/")||action.charAt(6)!='/'||action.charAt(8)!='/')return false;
        int channel=action.charAt(5)-'0',ordinal=action.charAt(7)-'0',mode=action.charAt(9)-'0';
        if(ordinal<0||ordinal>=FACES.length||!supports(m,channel,mode))return false;
        Direction face=FACES[ordinal];
        if(mode(m,channel,face)==mode)return false;
        boolean closed=isolated(m,face);
        if(closed){
            // Reabrir una vía desde la pestaña mantiene cerradas las otras tres.
            for(int c=0;c<sides.defaults.length;c++)sides.modes[sides.index(c,face)]=0;
            m.state.remove(OFF[ordinal]);
        }
        sides.modes[sides.index(channel,face)]=(byte)mode;
        m.invalidateSide(face,closed?-1:channel);
        m.setChanged();
        return true;
    }
}
