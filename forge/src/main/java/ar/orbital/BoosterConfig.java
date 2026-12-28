package ar.orbital;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Configuración por mundo. Forge envía la copia del servidor al entrar en la partida. */
final class BoosterConfig {
    private BoosterConfig() {}

    private static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.BooleanValue LONG_NIGHT;
    private static final IntValue FUEL, CLEARANCE, CAPTURE_FE, REVIEW_FE, REPAIR_FE;
    private static final IntValue LIFE, SPARES, MOTORS, FINS;
    private static final IntValue REVIEW, REPAIR, OVERHAUL;
    private static final Map<String,IntValue> REPAIR_PARTS, OVERHAUL_PARTS;

    static {
        var b=new ForgeConfigSpec.Builder();
        b.comment("Luna · Moon").push("moon");
        LONG_NIGHT=b.comment("Noche de 14 días de Minecraft (4 h 40 min a 20 TPS). El valor predeterminado es 40 min.",
            "Use a 14-Minecraft-day night instead of 40 min. Daylight lasts just as long.")
            .worldRestart().define("longNight",false);
        b.pop();

        b.comment("Super Heavy · Recuperación con Torre Mk2 y kit de retorno.",
            "Apply changes before starting the server or opening the world.").push("superHeavy");
        FUEL=b.comment("Reserva extra de CH4 y LOX por línea (%). 96 000 mB + 33% caben en 128 000 mB.",
            "Additional methane and liquid oxygen for recovery, in percent.")
            .worldRestart().defineInRange("fuelPercent",15,0,33);
        CLEARANCE=b.comment("Radio libre al capturar, en bloques. Clear radius for capture, in blocks.")
            .worldRestart().defineInRange("clearance",21,1,128);
        CAPTURE_FE=b.comment("Energía por captura. One-time catch cost in FE.")
            .worldRestart().defineInRange("captureFE",60_000,1,Stores.ENERGY);
        REVIEW_FE=b.comment("Inspección automática. Automatic inspection in FE/t.")
            .worldRestart().defineInRange("reviewFE",100,1,10_000);
        REPAIR_FE=b.comment("Reparación y acople. Service and stacking in FE/t.")
            .worldRestart().defineInRange("repairFE",600,1,10_000);
        REVIEW=seconds(b,"reviewSeconds",60,"Inspección automática. Automatic inspection.");
        REPAIR=seconds(b,"repairSeconds",240,"Reposición y acople. Routine service and stacking.");
        OVERHAUL=seconds(b,"overhaulSeconds",480,"Reacondicionamiento y acople. Major overhaul and stacking.");
        LIFE=b.comment("Vuelos entre reacondicionamientos. Flights between major overhauls.")
            .worldRestart().defineInRange("life",10,1,10_000);
        SPARES=b.comment("Vuelos entre cambios de motores y rejillas. Flights between engine and fin replacements.")
            .worldRestart().defineInRange("sparesEvery",5,1,10_000);
        MOTORS=b.comment("Unidades motrices por cambio. Engines per replacement.")
            .worldRestart().defineInRange("sparesMotors",1,1,64);
        FINS=b.comment("Superficies por cambio. Grid fins per replacement.")
            .worldRestart().defineInRange("sparesFins",2,1,64);
        REPAIR_PARTS=parts(b,"repairParts",false);
        OVERHAUL_PARTS=parts(b,"overhaulParts",true);
        b.pop();
        SPEC=b.build();
    }

    private static IntValue seconds(ForgeConfigSpec.Builder b,String key,int value,String comment){
        return b.comment(comment+" Segundos / seconds.").worldRestart().defineInRange(key,value,1,3600);
    }

    private static Map<String,IntValue> parts(ForgeConfigSpec.Builder b,String section,boolean major){
        b.comment(major?"Reacondicionamiento · Major overhaul (47)":"Reposición normal · Routine service (15)")
            .push(section);
        Map<String,IntValue> counts=new LinkedHashMap<>();
        counts.put("loseta",b.comment("Thermal tiles").worldRestart().defineInRange("loseta",major?12:6,1,64));
        counts.put("sello",b.comment("Seals").worldRestart().defineInRange("sello",major?12:5,1,64));
        counts.put("aporte",b.comment("Welding wire").worldRestart().defineInRange("aporte",major?12:4,1,64));
        if(major){
            counts.put("panel",b.comment("Panels").worldRestart().defineInRange("panel",6,1,64));
            counts.put("arnes",b.comment("Wiring harnesses").worldRestart().defineInRange("arnes",2,1,64));
            counts.put("caja",b.comment("Control boxes").worldRestart().defineInRange("caja",1,1,64));
            counts.put("orejetas",b.comment("Lifting lugs").worldRestart().defineInRange("orejetas",2,1,64));
        }
        b.pop();
        return counts;
    }

    static void register(ModLoadingContext context){
        context.registerConfig(ModConfig.Type.SERVER,SPEC);
    }

    // Al registrar objetos y al volver al menú todavía no hay un SERVER config cargado.
    private static <T> T read(ForgeConfigSpec.ConfigValue<T> value){
        return SPEC.isLoaded()?value.get():value.getDefault();
    }
    private static Map<String,Integer> bill(Map<String,IntValue> quantities){
        Map<String,Integer> result=new LinkedHashMap<>();
        quantities.forEach((id,qty)->result.put(id,read(qty)));
        return result;
    }

    static boolean longNight(){return read(LONG_NIGHT);}
    static int nightTicks(){return longNight()?14*24_000:40*60*20;}
    static int fuelPercent(){return read(FUEL);}
    static int clearance(){return read(CLEARANCE);}
    static int captureFE(){return read(CAPTURE_FE);}
    static int reviewFE(){return read(REVIEW_FE);}
    static int repairFE(){return read(REPAIR_FE);}
    static int reviewTicks(){return read(REVIEW)*20;}
    static int repairTicks(){return read(REPAIR)*20;}
    static int overhaulTicks(){return read(OVERHAUL)*20;}
    static int life(){return read(LIFE);}
    static int sparesEvery(){return read(SPARES);}
    static int sparesMotors(){return read(MOTORS);}
    static int sparesFins(){return read(FINS);}
    static Map<String,Integer> repairParts(){return bill(REPAIR_PARTS);}
    static Map<String,Integer> overhaulParts(){return bill(OVERHAUL_PARTS);}
}
