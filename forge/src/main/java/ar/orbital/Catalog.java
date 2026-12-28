package ar.orbital;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.item.CreativeModeTab;

/** Selección de la pestaña creativa. La visibilidad no altera los registros ni los permisos del mundo. */
final class Catalog {
    // Nueve columnas por fila. El primer vistazo reúne taller, conexiones, materiales, trajes y misiones.
    static final List<String> featured=List.of(
        "manual","laminador","banco","controlador","escritorio","parabola","nucleo","compactador","fundidor_hielo",
        "puerto_fe","puerto_fluido","puerto_gas","puerto_calor","revestimiento","estructura","soporte","cuna",
        "chapa","panel","larguero","aporte","sello","mamparo","motor","loseta","bateria",
        "casco_cabina","pecho","pantalon","botas","eva_casco","eva_pecho","eva_pantalon","eva_botas",
        "filtro","ancla_eva","repetidor","telescopio","espia","pulso_ficticio","rv01","descensor","l01",
        "iss_centro","iss_nodo","iss_energia","iss_reciclaje","iss_habitat","iss_esclusa","iss_radio","iss_lab","iss_cupula",
        "litera","pasamanos","anclaje_mural","muelle","tanque_aux","cisterna","capsula","palet","m01","r01",
        "bandera","lunar_regolith","placa","cimiento","nodo_lunar","red_lunar","radio_lunar","huerta","raices",
        "habitat_lunar","lab_lunar","taller_lunar","garaje","planta","tractor","excavadora","camion","prospector"
    );
    static Set<String> searchableParts(){
        // Derivar los repuestos de los planos reales evita esconder una pieza al ampliar una estructura.
        Set<String> parts=new LinkedHashSet<>();
        Frames.shapes.values().forEach(shape->parts.addAll(shape.values()));
        Plans.recipes.values().forEach(job->parts.addAll(job.needs().keySet()));
        parts.addAll(Book.cargo);
        // El kit se instala en el controlador, no se consume al construir la torre.
        parts.addAll(List.of("kit_retorno","banco_energia","ala_solar"));
        parts.addAll(Orbital.specialItems);
        parts.addAll(Orbital.terrain);
        parts.removeAll(featured);
        parts.removeAll(Plans.retiredTable);
        parts.removeAll(Plans.retiredBench);
        parts.removeIf(key->!Orbital.items.containsKey(key)||Orbital.internal(key));
        return parts;
    }
    static void display(CreativeModeTab.Output out){
        for(String key:featured)out.accept(Orbital.items.get(key).get());
        for(String key:searchableParts())out.accept(Orbital.items.get(key).get(),CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
    }
}
