package ar.orbital;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Plans {
    record Job(String id,String mode,int count,int ticks,int cost,Map<String,Integer> needs) {
        boolean frame(){return mode.equals("bastidor")||mode.equals("revision");}
        boolean vehicle(){return mode.equals("portico")||mode.equals("linea");}
        Job paidMotors(int paid){
            if(needs.getOrDefault("motor",0)==paid)return this;
            var original=new LinkedHashMap<>(needs);
            original.put("motor",paid);
            return new Job(id,mode,count,ticks,cost,original);
        }
    }
    static final Map<String,Job> recipes=new LinkedHashMap<>();
    // Las piezas antiguas siguen registradas en mundos existentes. Solo se ofrecen trabajos con uso real.
    static final Set<String> retiredTable=Set.of("bus_datos","matriz","util_juntas","util_electronica","util_estructuras","util_trajes");
    static final Set<String> retiredBench=Set.of("puerto_datos","pavimento","pelicula","maniobra","rampa","forro","aislante","parche","rescate","adaptador_iss");
    private static final Map<String,Job> savedBench=new HashMap<>();
    private static final Map<String,Job> savedPress=new HashMap<>();
    private static final Job legacyVehicle;
    record Cnc(String id,String machine,String material,int amount,int count,String mold) {}
    static final Map<String,Cnc> cnc=new LinkedHashMap<>();
    private static final List<String> registeredIds;
    static final Map<String,String> raw=new LinkedHashMap<>();
    static final Set<String> hidden=Set.of("anillo","curso","primera","segunda","dragon","tronco","retorno","etapa_a","etapa_b","a_recuperable","b_recuperable","reactor","taller","portico","plataforma","torre","captura","linea_ligera","pesada","falcon_carga","falcon_dragon","reapilar","reposicion_a","reposicion_b","rev_corta","rev_larga","quinta_a","quinta_b","quinta_f","cambio","revuelo_dragon","traje","agua_lunar_mb");
    static final Set<String> hulls=Set.of("pesada","falcon_carga","falcon_dragon","reapilar","revuelo_dragon","revuelo_carga","reposicion_a","reposicion_b","estreno_dragon");
    static final Set<String> rolling=Set.of("laminador","perfil","curvado","alambre");
    static final List<String> ordered=new ArrayList<>();
    static final List<String> suits=List.of("eva_casco","eva_pecho","eva_pantalon","eva_botas");
    static final List<String> cabin=List.of("casco_cabina","pecho","pantalon","botas");
    static final Map<String,List<Job>> catalogue=new HashMap<>();
    private static BufferedReader open(String file){
        var s=Objects.requireNonNull(Plans.class.getResourceAsStream("/orbital/"+file),file);
        return new BufferedReader(new InputStreamReader(s,StandardCharsets.UTF_8));
    }
    private static void readJobs(BufferedReader table,Map<String,Job> target){
        for(String line:table.lines().toList()){
            if(line.isBlank()||line.startsWith("[")||line.startsWith("#"))continue;
            var bits=line.split("\\|");
            String[] out=bits[0].split("\\*");
            if(bits[2].equals("0")&&out[0].equals("traje"))continue;
            target.put(out[0],parse(out[0],bits[1],out.length==2?Integer.parseInt(out[1]):1,
                Integer.parseInt(bits[2]),bits[3].equals("nativo")?0:Integer.parseInt(bits[3]),bits[4]));
        }
    }
    static {
        try(var r=open("insumos.json");var table=open("taller.txt");var legacy=open("banco_013.txt")){
            JsonParser.parseReader(r).getAsJsonObject().entrySet().forEach(e->raw.put(e.getKey(),e.getValue().getAsString()));
            readJobs(table,recipes);
            readJobs(legacy,savedBench); // Sólo al terminar o desmontar una orden iniciada antes del pase a la mesa.
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
        // Sólo al reanudar una orden ya pagada. El comprobante migra en el inventario.
        savedBench.put("traje_eva",parse("canje_eva","bastidor",1,400,180,
            "casco_cabina pecho pantalon botas oro vidrio*2 avanzado manta*4 tableta tanque_gas sello*2 piston*2 reforzada*2"));
        define("cimiento","compactador",1,100,80,"cuaderna placa*4");
        define("estreno_dragon","linea",1,14400,300,"segunda dragon tronco envase*4");
        define("revuelo_carga","linea",1,7200,300,"segunda cofia");
        define("parabola","banco",1,240,150,"estructura*9 actuador*2 caja chapa*12 receptor");

        define("metanacion","reactor",1,200,400,"-");
        define("raices","compactador",1,60,40,"fibra sustrato");
        define("aislante","banco",4,100,60,"hdpe lana");
        define("parche","banco",4,80,60,"chapa sello");
        define("rescate","bastidor",1,400,180,"bateria antena filtro*2");
        define("adaptador_iss","bastidor",1,320,180,"puerto arnes*2");
        define("kit_retorno","bastidor",1,960,240,"superficie*4 motor*2 guia reserva arnes*2");
        registeredIds=List.copyOf(recipes.keySet());
        // Modificación de la torre existente, sin añadir un segundo bloque de torre.
        define("torre_mk2","obra",1,0,0,"actuador*4 almohadilla*2 escaner arnes*2 bancada");
        raw.put("laminadora_cnc","mekmm:cnc_rolling_mill");
        define("taller","obra",1,0,0,"laminadora_cnc laminador banco soporte*7 cuna");
        // Guardar el lote anterior completo. Las máquinas CNC cobran su propia energía y gestionan el molde.
        try(var file=open("mekmm.json")){
            for(var route:new Gson().fromJson(file,Cnc[].class)){
                Job old=Objects.requireNonNull(recipes.get(route.id),route.id);
                (rolling.contains(old.mode)?savedPress:savedBench).put(route.id,old);
                cnc.put(route.id,route);
                recipes.put(route.id,new Job(route.id,"mekmm:"+route.machine,route.count,0,0,Map.of(route.material,route.amount)));
            }
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
        recipes.keySet().removeAll(retiredTable);
        for(String id:retiredBench)savedBench.put(id,recipes.remove(id));
        recipes.remove("luz"); // El invernadero usa el panel de Additions mediante Orbital.item.
        recipes.remove("parabolica"); // El banco ya fabrica la antena completa con el id parabola.
        // Solo permite finalizar un montaje reservado, devolver sus insumos o volar una nave de 0.1.0.
        // No se registra como receta, ítem, sugerencia de comando ni opción del taller.
        legacyVehicle=flat(parse("desechable","portico",1,36000,600,"etapa_a etapa_b manta*12")).paidMotors(9);
        for(Job j:recipes.values()){
            if(hulls.contains(j.id)){
                add("controlador",flat(j));continue;
            }
            if(cnc.containsKey(j.id)||hidden.contains(j.id)||j.mode.equals("obra")||j.mode.equals("mesa")||j.mode.equals("horno")||j.mode.equals("prc")||j.mode.equals("en_portico")||j.mode.equals("en_linea"))continue;
            if(j.mode.equals("fundidor"))continue;
            add(rolling.contains(j.mode)?"laminador":j.mode.equals("compactador")?"compactador":j.mode.equals("reactor")?"nucleo":"banco",j);
        }
        add("fundidor_hielo",recipes.get("agua_lunar_mb"));
        ordered.addAll(recipes.keySet());
    }
    static void define(String id,String mode,int n,int t,int fe,String needs){
        recipes.put(id,parse(id,mode,n,t,fe,needs));
    }
    private static Job parse(String id,String mode,int n,int t,int fe,String needs){
        var m=new LinkedHashMap<String,Integer>();
        if(!needs.equals("-"))for(String token:needs.split(" ")){
            var parts=token.split("\\*");m.merge(parts[0],parts.length>1?Integer.parseInt(parts[1]):1,Integer::sum);
        }
        return new Job(id,mode,n,t,fe,m);
    }
    static Job flat(Job j){
        Map<String,Integer> parts=new LinkedHashMap<>();
        expand(j,1,parts);
        return new Job(j.id,j.mode,j.count,j.ticks,j.cost,parts);
    }
    static void expand(Job j,int n,Map<String,Integer> parts){
        j.needs.forEach((key,c)->{
            if(hidden.contains(key)&&recipes.containsKey(key))expand(recipes.get(key),c*n,parts);
            else parts.merge(key,c*n,Integer::sum);
        });
    }
    static void add(String kind,Job j){catalogue.computeIfAbsent(kind,k->new ArrayList<>()).add(j);}
    static List<Job> jobs(String kind){return catalogue.getOrDefault(kind,List.of());}
    static List<String> itemKeys(){
        var list=new ArrayList<String>();
        for(String k:registeredIds)if(!hidden.contains(k)&&!hulls.contains(k)&&!Set.of("metanacion","parabolica","lecho").contains(k))list.add(k);
        list.add("manual");list.add("muestra");
        return list;
    }
    static String input(String key){return raw.getOrDefault(key,"mekorbital:"+key);}
    static Job get(String type,String id){return jobs(type).stream().filter(j->j.id.equals(id)).findFirst().orElse(null);}
    // Una máquina cargada desde una partida anterior puede terminar la operación pagada o devolver los insumos.
    static Job current(String type,String id,int work){
        if(work>=0&&type.equals("controlador")&&legacyVehicle.id.equals(id))return legacyVehicle;
        if(work>0&&type.equals("banco")&&savedBench.containsKey(id))return savedBench.get(id);
        if(work>0&&type.equals("laminador")&&savedPress.containsKey(id))return savedPress.get(id);
        return get(type,id);
    }
}
