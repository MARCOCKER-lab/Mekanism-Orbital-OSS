package ar.orbital;

/** Mensajes guardados una sola vez en la partida, resueltos por destinatario. */
final class LunarConvoyText {
    static String translate(boolean en,String text){
        if(!en||text.isEmpty())return text;
        int dot=text.indexOf(" · ");
        String key=dot<0?text:text.substring(0,dot);
        String after=dot<0?"":text.substring(dot+3);
        String result=switch(key){
            case "Subite al camión"->"Board truck";
            case "Falta una baliza"->"Beacon missing";
            case "Fin de recorrido"->"End of route";
            case "Ruta"->"Route";
            case "Cargá la baliza y manejá de regreso al garaje"->"Load the beacon and drive back to base";
            case "No hay camión disponible"->"No truck available";
            case "Estacioná en una superficie firme"->"Park on solid ground";
            case "Camión ocupado"->"Truck busy";
            case "Energía insuficiente"->"Insufficient power";
            case "Viaje autorizado"->"Trip authorized";
            case "Necesitás el mismo camión sin ocupantes."->"Use the same truck with no passengers.";
            case "Despejá el punto de salida."->"Clear the starting point.";
            case "Recargá el camión antes de salir."->"Recharge the truck before departure.";
            case "Depositá mineral o excavá en la baliza final."->"Deposit ore or excavate at the end beacon.";
            case "Liberá espacio en la salida del garaje."->"Clear the garage output.";
            case "Saliendo del garaje"->"Departing garage";
            case "Detenido por el equipo"->"Paused by team";
            case "Cargador vacío"->"Loader empty";
            case "Cargador"->"Loader";
            case "En garaje"->"Docked";
            case "Salida llena"->"Output full";
            case "Falta baliza"->"Missing beacon";
            case "Repará la vía"->"Repair road";
            case "Lote en la salida del garaje"->"Batch in garage output";
            case "Tramo"->"Leg";
            case "Tocá a mano vacía para marcar la mina"->"Use an empty hand to mark the mine";
            case "Retiraste el lote de la baliza"->"Batch removed from beacon";
            case "Usá material para cargar o Mayús + mano vacía para excavar"->"Deposit ore or Shift + empty hand to excavate";
            case "Conducí al menos 5 bloques desde el garaje"->"Drive at least 5 blocks from the garage";
            case "Estacioná el camión junto a la baliza"->"Park the truck by the beacon";
            case "Elegí una baliza distinta para la mina"->"Choose another beacon for the mine";
            case "Ruta guardada"->"Route saved";
            case "El lote admite un solo material"->"One material per batch";
            case "Baliza llena"->"Beacon full";
            case "Lote reservado"->"Batch reserved";
            case "Estacioná la excavadora a menos de 7 m"->"Park your excavator within 7 m";
            case "Recargá la excavadora"->"Recharge excavator";
            case "Baliza llena o sin suelo extraíble fuera de la vía"->"Beacon full or no mineable soil off the road";
            case "Ruta automática"->"Autopilot";
            case "Control manual"->"Manual control";
            default->key.replace("Volvé con el camión a ","Drive the truck back to ")
                .replace("Restaurá el garaje en ","Rebuild the garage at ").replace("Baliza ","Beacon ").replace("Extraídos ","Mined ");
        };
        return dot<0?result:result+" · "+after.replace("controlá el viaje desde el garaje","control this trip at the garage")
            .replace("último punto","last checkpoint").replace("listo para recibir","pending delivery").replace("carga a bordo","cargo aboard")
            .replace("volvé al garaje","return to the garage").replace("volvé a ","go back to ").replace("fijá la última baliza","mark the last beacon")
            .replace("usá mineral o Mayús + mano vacía en la baliza","use ore or Shift + empty hand on the beacon")
            .replace("pasos","steps").replace("hasta otra baliza","to next beacon").replace("FE mín.","FE min.")
            .replace("2.000 FE por bloque","2,000 FE per block").replace("lote de ","batch of ").replace(" en baliza"," at beacon");
    }
}
