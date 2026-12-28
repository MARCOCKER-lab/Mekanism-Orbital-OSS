package ar.orbital;

import mekanism.common.item.interfaces.IItemHUDProvider;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import java.util.*;

final class Gear extends ArmorItem implements IItemHUDProvider {
    static final int FILTER_SECONDS=1800;
    static final int THRUST_FE=4;
    private static final Map<ServerPlayer,Integer> reserveWarnings=new WeakHashMap<>();
    private static final List<EquipmentSlot> BODY=List.of(EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
    static final UUID SLOW=UUID.fromString("2b60c221-8bd7-4575-b3bc-82ab92aa401d");
    static final UUID GRAV=UUID.fromString("007bca5b-baf9-4992-87db-7ab212986639");
    final boolean eva;
    Gear(boolean eva,ArmorItem.Type type){
        super(ArmorMaterials.IRON,type,new Item.Properties().stacksTo(1));this.eva=eva;
    }
    static Item create(String key){
        int i=Plans.suits.indexOf(key);
        boolean eva=i>=0;
        if(i<0)i=Plans.cabin.indexOf(key);
        if(i>=0)return new Gear(eva,List.of(Type.HELMET,Type.CHESTPLATE,Type.LEGGINGS,Type.BOOTS).get(i));
        if(key.equals("manual"))return new Item(new Item.Properties().stacksTo(1)){
            @Override public void appendHoverText(ItemStack s,Level l,List<Component> tip,TooltipFlag f){
                tip.add(Component.translatable("mekorbital.guide.tooltip"));
            }
            @Override
            public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand h){
                if(!l.isClientSide){
                    var stack=p.getItemInHand(h);
                    var tag=stack.getOrCreateTag();
                    // «page» guarda la próxima página hacia adelante, incluso al retroceder.
                    int index=Math.floorMod(tag.getInt("page"),help.size());
                    if(p.isShiftKeyDown())index=Math.floorMod(index-(tag.contains("page")?2:1),help.size());
                    p.sendSystemMessage(Component.translatable("mekorbital.guide.page",index+1,help.size(),help.get(index).get()));
                    tag.putInt("page",(index+1)%help.size());
                }
                return InteractionResultHolder.sidedSuccess(p.getItemInHand(h),l.isClientSide);
            }
        };
        return new Item(new Item.Properties().stacksTo(Set.of("m01","r01","rv01","capsula","tanque_aux","cisterna","repetidor","espia","telescopio","pulso_ficticio","muestra").contains(key)?1:64));
    }
    // Keep existing page indices stable for saved manuals. Read the active world's
    // configuration on use and let the receiving player's language resolve the text.
    private static final List<java.util.function.Supplier<Component>> help=List.of(
        ()->Component.translatable("mekorbital.guide.choose"),
        ()->Component.translatable("mekorbital.guide.panel"),
        ()->Component.translatable("mekorbital.guide.workbench"),
        ()->Component.translatable("mekorbital.guide.sides"),
        ()->Component.translatable("mekorbital.guide.pad"),
        ()->Component.translatable("mekorbital.guide.network"),
        ()->Component.translatable("mekorbital.guide.move"),
        ()->Component.translatable("mekorbital.guide.propellant"),
        ()->Component.translatable("mekorbital.guide.methane"),
        ()->Component.translatable("mekorbital.guide.suit"),
        ()->Component.translatable("mekorbital.guide.air"),
        ()->Component.translatable("mekorbital.guide.starship"),
        ()->Component.translatable("mekorbital.guide.outbound"),
        ()->Component.translatable("mekorbital.guide.landing"),
        ()->Component.translatable("mekorbital.guide.inbound"),
        ()->Component.translatable("mekorbital.guide.recovery"),
        ()->Component.translatable("mekorbital.guide.cargo"),
        ()->Component.translatable("mekorbital.guide.foundations"),
        ()->Component.translatable("mekorbital.guide.colony"),
        ()->Component.translatable("mekorbital.guide.falcon"),
        ()->Component.translatable("mekorbital.guide.rover"),
        ()->Component.translatable("mekorbital.guide.station"),
        ()->Component.translatable("mekorbital.guide.dragon"),
        ()->Component.translatable("mekorbital.guide.return"),
        ()->Component.translatable("mekorbital.guide.anchor"),
        ()->Component.translatable("mekorbital.guide.rail",Microgravity.CABLE_LENGTH),
        ()->Component.translatable("mekorbital.guide.thrust",THRUST_FE),
        ()->Component.translatable("mekorbital.guide.hydrogen"),
        ()->Component.translatable("mekorbital.guide.mk2",BoosterConfig.fuelPercent(),BoosterConfig.clearance()),
        ()->Component.translatable("mekorbital.guide.ores"),
        ()->Component.translatable("mekorbital.guide.night",BoosterConfig.nightTicks()/1200),
        ()->Component.translatable("mekorbital.guide.projects")
    );
    @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer){
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions(){
            @Override public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(LivingEntity actor,ItemStack gear,EquipmentSlot slot,net.minecraft.client.model.HumanoidModel<?> reference){
                // Forge copia la pose y la visibilidad de cada pieza al devolver el modelo.
                return SuitModel.select(eva,slot);
            }
        });
    }
    @Override public String getArmorTexture(ItemStack s,Entity e,EquipmentSlot slot,String type){
        return "mekorbital:textures/models/armor/"+(eva?"eva":"cabina")+(slot==EquipmentSlot.LEGS?"_2":"_1")+".png";
    }
    int o2Capacity(){return eva?1200:300;}
    int energyCapacity(){return eva?30000:12000;}
    static int remainingFilter(CompoundTag t){
        if(t==null||!t.contains("filter")&&!t.getBoolean("used"))return FILTER_SECONDS;
        return Math.max(0,Math.min(FILTER_SECONDS,t.getInt("filter")));
    }
    @Override public boolean doesSneakBypassUse(ItemStack stack,LevelReader level,BlockPos pos,Player player){
        return getType()==Type.CHESTPLATE&&level.getBlockEntity(pos) instanceof Machine;
    }
    // Use Mekanism's existing equipment overlay, including its scale, visibility and alignment.
    @Override public void addHUDStrings(List<Component> lines,Player p,ItemStack stack,EquipmentSlot slot){
        if(eva&&slot==EquipmentSlot.HEAD&&getType()==Type.HELMET)EvaHud.add(lines,p);
    }
    @Override public void appendHoverText(ItemStack s,Level l,List<Component> tip,TooltipFlag f){
        if(eva&&getType()==Type.HELMET){
            tip.add(Component.translatable("mekorbital.eva.hud"));
            tip.add(Component.translatable("mekorbital.eva.duration"));
            tip.add(Component.translatable("mekorbital.eva.navigation"));
        }
        if(getType()==Type.CHESTPLATE){
            var t=s.getTag();
            int gas=t==null?0:t.getInt("o2"),fe=t==null?0:t.getInt("fe");
            tip.add(Component.translatable("mekorbital.eva.supplies",gas,o2Capacity(),fe,energyCapacity()));
            tip.add(Component.translatable("mekorbital.eva.filter_left",remainingFilter(t)));
            tip.add(Component.translatable("mekorbital.eva.replace"));
            tip.add(Component.translatable("mekorbital.eva.refill"));
            if(eva)tip.add(Component.translatable("mekorbital.eva.thrust",THRUST_FE));
        }
    }
    private static Gear equipped(Player p){
        if(!(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof Gear helmet)||helmet.getType()!=Type.HELMET)return null;
        for(var slot:BODY){
            if(!(p.getItemBySlot(slot).getItem() instanceof Gear piece)
                ||piece.getEquipmentSlot()!=slot||piece.eva!=helmet.eva)return null;
        }
        return helmet;
    }
    static boolean suit(Player p){return equipped(p)!=null;}
    static boolean eva(Player p){
        Gear helmet=equipped(p);
        return helmet!=null&&helmet.eva;
    }
    static boolean thrustReady(Player p){
        var tag=p.getItemBySlot(EquipmentSlot.CHEST).getTag();
        return eva(p)&&tag!=null&&tag.getInt("fe")>=THRUST_FE;
    }
    static boolean payThrust(ServerPlayer p){
        if(!thrustReady(p))return false;
        var tag=p.getItemBySlot(EquipmentSlot.CHEST).getOrCreateTag();
        tag.putInt("fe",tag.getInt("fe")-THRUST_FE);
        p.getInventory().setChanged();
        return true;
    }
    static boolean charge(ItemStack s,Machine m,ServerPlayer p){
        if(!(s.getItem() instanceof Gear g)||g.getType()!=Type.CHESTPLATE)return false;
        var t=s.getOrCreateTag();
        int gas=Math.min(m.store.gas[0],Math.max(0,g.o2Capacity()-t.getInt("o2")));
        int fe=Math.min(m.store.fe,Math.max(0,g.energyCapacity()-t.getInt("fe")));
        m.store.gas[0]-=gas;m.store.fe-=fe;Book.inc(t,"o2",gas);Book.inc(t,"fe",fe);
        // The original filter was paid for in the chestplate recipe.
        int filter=remainingFilter(t);
        boolean replace=filter==0||p.isShiftKeyDown()&&filter<FILTER_SECONDS;
        if(replace&&m.store.pay(Map.of("filtro",1)))filter=FILTER_SECONDS;
        t.putInt("filter",filter);t.putBoolean("used",true);
        var report=Component.translatable("mekorbital.eva.refilled",t.getInt("o2"),t.getInt("fe"),filter);
        if(replace&&filter<FILTER_SECONDS)report.append(Component.translatable("mekorbital.eva.no_spare"));
        p.displayClientMessage(report,true);m.sync();return true;
    }
    static int drain(Player p){
        if(p.level().dimension()!=Orbital.MOON||Moon.sun(p.level().getGameTime(),p.getBlockX(),p.getBlockZ(),p.getBlockY()))return 20;
        if(p.level() instanceof net.minecraft.server.level.ServerLevel moon&&LunarThermal.inTube(moon,p.blockPosition()))return 24;
        return Moon.polar(p.getBlockZ())?80:40;
    }
    static int autonomy(int o2,int fe,int filter,int drain){
        return Math.max(0,Math.min(Math.min(o2,filter),fe/drain));
    }
    // Una maniobra puede consumir varios segundos de autonomía entre lecturas.
    // Avisar una sola vez al cruzar cada umbral, incluso si se salteó su valor exacto.
    private static boolean warnReserve(ServerPlayer p,int seconds){
        int tier=seconds<=5?4:seconds<=10?3:seconds<=30?2:seconds<=120?1:0;
        if(tier==0){reserveWarnings.remove(p);return false;}
        var previous=reserveWarnings.put(p,tier);
        return previous==null||tier>previous;
    }
    private static Component missing(CompoundTag t,int draw){
        var missing=Component.empty();
        if(t==null||t.getInt("o2")<=0)missing.append("O₂");
        if(t==null||t.getInt("fe")<draw){
            if(!missing.getSiblings().isEmpty())missing.append(", ");
            missing.append(Component.translatable("mekorbital.eva.battery_needed"));
        }
        if(remainingFilter(t)==0){
            if(!missing.getSiblings().isEmpty())missing.append(", ");
            missing.append(Component.translatable("mekorbital.eva.filter_needed"));
        }
        return missing;
    }
    static void modifier(AttributeInstance a,UUID id,double value){
        if(a==null)return;
        var old=a.getModifier(id);if(old!=null&&old.getAmount()==value)return;
        if(old!=null)a.removeModifier(id);
        if(value!=0)a.addTransientModifier(new AttributeModifier(id,"Orbital",value,AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    static void tick(ServerPlayer p){
        Microgravity.permission(p);
        if(!p.isAlive()){
            p.getPersistentData().remove("moOutside");
            reserveWarnings.remove(p);
            Microgravity.release(p);SuitTelemetry.clear(p);return;
        }
        boolean moon=p.level().dimension()==Orbital.MOON,orbit=p.level().dimension()==Orbital.ORBIT;
        Gear helmet=equipped(p);
        boolean suit=helmet!=null,eva=suit&&helmet.eva,seat=p.getVehicle() instanceof Craft;
        boolean free=!p.isPassenger()&&!p.isSpectator()&&!p.isSleeping()&&!p.getAbilities().flying;
        modifier(p.getAttribute(ForgeMod.ENTITY_GRAVITY.get()),GRAV,free?(orbit?-1:moon?-.835:0):0);
        modifier(p.getAttribute(Attributes.MOVEMENT_SPEED),SLOW,free&&!orbit&&suit?(eva?(moon?-.08:-.25):-.1):0);
        var personal=p.getPersistentData();
        // Un viaje puede terminar a cientos de bloques del pasamanos de partida.
        if(!orbit||!free)Microgravity.release(p);
        if(!moon&&!orbit){reserveWarnings.remove(p);SuitTelemetry.clear(p);return;}
        if(orbit&&free){
            p.fallDistance=0;
            // Descartar también los asientos y literas guardados por versiones
            // previas. Un cable en la cabina bloqueaba la marcha a los 12 m.
            BlockPos held=null;
            if(personal.contains("moGrip")){
                BlockPos pos=BlockPos.of(personal.getLong("moGrip"));
                if(p.isShiftKeyDown()||p.distanceToSqr(Vec3.atCenterOf(pos))>16||!CabinInteraction.exteriorRail(p,pos))
                    personal.remove("moGrip");
                else held=pos;
            }
            if(personal.contains("moAnchor")){
                var pos=BlockPos.of(personal.getLong("moAnchor"));
                boolean valid=held==null?CabinInteraction.exteriorRail(p,pos):held.equals(pos);
                if(!eva||!valid||!p.getInventory().contains(new ItemStack(Orbital.item("ancla_eva")))){
                    personal.remove("moAnchor");
                }else if(!personal.contains("moGrip")){
                    Vec3 anchor=Vec3.atCenterOf(pos);
                    // Solo corregir si el cliente se pasó del límite por latencia.
                    double limit=Microgravity.CABLE_LENGTH+.25;
                    if(p.position().distanceToSqr(anchor)>limit*limit){
                        p.setDeltaMovement(anchor.subtract(p.position()).normalize().scale(.16));p.hurtMarked=true;
                    }
                }
            }
        }
        if(orbit)Microgravity.sync(p,free);
        if(moon&&free)p.fallDistance=Math.min(6,p.fallDistance*.93f);
        if(!eva||p.isSpectator())SuitTelemetry.clear(p);
        if(p.tickCount%20!=0)return;
        if(p.isSpectator()){reserveWarnings.remove(p);return;}
        if(p.isCreative()){
            reserveWarnings.remove(p);
            if(eva)SuitTelemetry.update(p,SuitTelemetry.State.CREATIVE);
            return;
        }
        if(seat&&((Craft)p.getVehicle()).sealed()){
            reserveWarnings.remove(p);
            if(eva)SuitTelemetry.update(p,SuitTelemetry.State.CABIN);
            return;
        }
        if(Worlds.air(p)){
            reserveWarnings.remove(p);
            personal.putDouble("moDose",Math.max(0,personal.getDouble("moDose")-.02));
            if(eva)SuitTelemetry.update(p,SuitTelemetry.State.AIR);
            return;
        }
        int draw=drain(p);
        var t=p.getItemBySlot(EquipmentSlot.CHEST).getTag();
        if(suit&&t!=null&&autonomy(t.getInt("o2"),t.getInt("fe"),remainingFilter(t),draw)>0){
            Book.inc(t,"o2",-1);Book.inc(t,"fe",-draw);t.putInt("filter",remainingFilter(t)-1);
            double dose=personal.getDouble("moDose")+(eva?.45:.9)/60;
            personal.putDouble("moDose",dose);
            if(dose>=80)p.hurt(p.damageSources().magic(),1);
            int reserve=autonomy(t.getInt("o2"),t.getInt("fe"),t.getInt("filter"),draw);
            if(warnReserve(p,reserve))
                p.displayClientMessage(Component.translatable(moon?"mekorbital.eva.reserve_base":"mekorbital.eva.reserve_iss",reserve),true);
            else if(!eva){
                boolean sun=moon?draw==20:Worlds.sun(p.level().getGameTime());
                p.displayClientMessage(Component.translatable("mekorbital.eva.suit",reserve,t.getInt("o2"),t.getInt("fe"),
                    Component.translatable(sun?"mekorbital.eva.sun":"mekorbital.eva.shade"),(int)dose),true);
            }
            // Quedarse sin presión en un módulo no cuenta como una salida EVA.
            if(eva&&orbit&&!p.isPassenger()&&!Microgravity.cabin(p))personal.putBoolean("moOutside",true);
        } else {
            reserveWarnings.remove(p);
            p.displayClientMessage(suit?Component.translatable("mekorbital.eva.vacuum_check",missing(t,draw)):
                Component.translatable("mekorbital.eva.incomplete"),true);
            p.hurt(p.damageSources().drown(),2);
        }
        if(eva)SuitTelemetry.update(p,SuitTelemetry.State.VACUUM);
    }
}
