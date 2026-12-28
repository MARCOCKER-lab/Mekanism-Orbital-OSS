package ar.orbital;

import java.lang.ref.WeakReference;
import java.util.List;
import mekanism.common.config.MekanismConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

// Called only by Mekanism's client HUD or the PLAY_TO_CLIENT packet handler.
final class EvaHud {
    private static WeakReference<Player> wearer=new WeakReference<>(null);
    private static SuitTelemetry reading;
    private static final String[] ARROW={"↑","↗","→","↘","↓","↙","←","↖"};

    static void receive(SuitTelemetry sample){
        wearer=new WeakReference<>(Minecraft.getInstance().player);
        reading=sample;
    }
    private static MutableComponent text(String value,int color){
        return Component.literal(value).withStyle(s->s.withColor(color));
    }
    // Resolve on the client before measuring compact and full labels.
    private static String label(String key,Object... args){
        return Component.translatable("mekorbital.eva."+key,args).getString();
    }
    private static String clock(int seconds){
        return seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;
    }
    private static String battery(int fe,int capacity){
        // A partial charge must not look full, or like a whole percent near zero.
        int percent=fe*100/capacity;
        return percent==0&&fe>0?"<1%":percent+"%";
    }
    private static int color(int left){
        var config=MekanismConfig.client;
        return left<=30?config.hudDangerColor.get():left<=120?config.hudWarningColor.get():config.hudColor.get();
    }
    private static void gauge(List<Component> lines,String label,String value,int left,int quantity,int capacity,boolean bars){
        int tint=color(left);
        var row=Component.empty();
        if(bars){
            int lit=Math.min(6,(quantity*6+capacity-1)/capacity);
            row.append(text("|".repeat(lit),tint)).append(text("|".repeat(6-lit),0x53656a)).append(" ");
        }
        lines.add(row.append(text(label+" ",0xc5d4da)).append(text(value,tint)));
    }
    // Yaw zero faces +Z. The arrow rotates with the visor, even when radio is lost.
    static int sector(double x,double z,float yaw){
        return Math.floorMod((int)Math.round((Math.toDegrees(Math.atan2(-x,z))-yaw)/45),8);
    }
    private static void guide(List<Component> lines,Player p,int width){
        if(p.getVehicle() instanceof Craft c&&c.sealed())return;
        var mark=reading.waypoint();
        if(mark!=null){
            String name=switch(mark.home()){
                case BASE -> label("base");
                case CAPSULE -> width<90?label("capsule_short"):label("capsule");
                case ISS -> "ISS";
            };
            int tint=mark.airFault()?MekanismConfig.client.hudDangerColor.get():MekanismConfig.client.hudColor.get();
            bearing(lines,p,width,mark.pos(),name,tint);
            if(mark.airFault())lines.add(text(label(mark.home()==SuitTelemetry.Home.ISS?"danger":"no_air"),tint));
        }
        if(reading.starship()!=null){
            String name=width<Minecraft.getInstance().font.width("Starship ↑ 99 m")?label("ship"):"Starship";
            bearing(lines,p,width,reading.starship(),name,MekanismConfig.client.hudColor.get());
        }
    }
    private static void bearing(List<Component> lines,Player p,int width,BlockPos pos,String name,int tint){
        double x=pos.getX()+.5-p.getX(),y=pos.getY()-p.getY(),z=pos.getZ()+.5-p.getZ();
        double range=Math.sqrt(x*x+y*y+z*z);
        String arrow=x*x+z*z<1.5?label(y>0?"up":"down"):ARROW[sector(x,z,p.getYRot())];
        String distance=range>=10000?Math.round(range/1000)+" km":Math.round(range)+" m";
        String heading=range<1.5?label("here"):arrow+" "+distance;
        if(Minecraft.getInstance().font.width(name+" "+heading)>width){
            lines.add(text(name,tint));
            lines.add(text(heading,tint));
        }else lines.add(text(name+" "+heading,tint));
    }
    static void add(List<Component> lines,Player p){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=p||mc.options.renderDebug||p.isScoping()||mc.screen!=null)return;
        var config=MekanismConfig.client;
        int side=(mc.getWindow().getGuiScaledWidth()-182)/2-6;
        boolean offhandRight=p.getMainArm()==HumanoidArm.LEFT;
        if(!p.getOffhandItem().isEmpty()&&offhandRight==config.reverseHUD.get())side-=30;
        int width=(int)(side/config.hudScale.get());
        if(!Gear.eva(p)){
            // Equipment can arrive a frame after the server's initial pressure sample.
            // Keep it until the matching player and all four pieces are present.
            String unsealed=label("unsealed");
            lines.add(text(width>=mc.font.width(unsealed)?unsealed:label("unsealed_short"),config.hudDangerColor.get()));
            return;
        }
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        var pack=(Gear)chest.getItem();
        var tag=chest.getTag();
        int gas=tag==null?0:Math.max(0,Math.min(pack.o2Capacity(),tag.getInt("o2")));
        int fe=tag==null?0:Math.max(0,Math.min(pack.energyCapacity(),tag.getInt("fe")));
        int filter=Gear.remainingFilter(tag);
        boolean moon=p.level().dimension()==Orbital.MOON;
        boolean linked=wearer.get()==p&&reading!=null&&reading.moon()==moon;
        int draw=moon&&linked&&reading.cave()?24:Gear.drain(p);
        int left=Gear.autonomy(gas,fe,filter,draw);
        String filterName=label("filter");
        int filterWidth=mc.font.width(filterName+" "+clock(Gear.FILTER_SECONDS));
        boolean bars=width>=mc.font.width("|||||| ")+filterWidth;
        boolean compact=width<filterWidth;
        lines.add(text("EVA ",config.hudColor.get()).append(text(clock(left),color(left))));
        gauge(lines,"O₂",clock(gas),gas,gas,pack.o2Capacity(),bars);
        gauge(lines,"FE",battery(fe,pack.energyCapacity()),fe/draw,fe,pack.energyCapacity(),bars);
        gauge(lines,compact?label("filter_short"):filterName,clock(filter),filter,filter,Gear.FILTER_SECONDS,bars);
        boolean space=moon||p.level().dimension()==Orbital.ORBIT;
        if(!space||!linked)return;
        guide(lines,p,width);
        if(p.isCreative())return;
        String status=switch(reading.state()){
            case CABIN -> label("cabin");
            case AIR -> label("air");
            case VACUUM -> {
                if(draw==20)yield label("vacuum");
                String detail=draw==24?"cave":"cold";
                String full=label(detail,draw);
                if(width>=mc.font.width(full))yield full;
                String abbreviated=label(detail+"_short");
                yield width>=mc.font.width(abbreviated)?abbreviated:label("vacuum");
            }
            case CREATIVE -> label("creative");
        };
        lines.add(text(status,reading.state()==SuitTelemetry.State.VACUUM?config.hudWarningColor.get():config.hudColor.get()));
        int dose=reading.dose();
        lines.add(text(label(compact?"dose_short":"dose",dose),dose>=80?config.hudDangerColor.get():dose>=60?config.hudWarningColor.get():0xc5d4da));
    }
}
