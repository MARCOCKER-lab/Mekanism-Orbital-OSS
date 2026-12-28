# Mekanism Orbital 0.1.3 · Informe de pruebas

El servidor de Forge pasó las 50 pruebas. La prueba formerInputs verifica las cinco recetas, el orden de las entradas, el bloqueo cuando se llena la salida, la persistencia de la configuración de redstone y la expulsión a un cofre vecino.

En el cliente de desarrollo, ShopCheck abrió la [conformadora](Pruebas/19-conformadora.png), comprobó el inicio automático, pausó y reanudó la operación mediante redstone, abrió la configuración de caras y volvió al proceso. Las pruebas anteriores de exploración y los videos se conservan como referencia de la versión 0.1.2.

## Historial de pruebas de 0.1.2

Minecraft Java 1.20.1 · Forge 47.4.28 · Java 17 · Mekanism, Generators, Tools y Additions 10.4.16.80 · More Machine 1.2.1

[Guía interactiva](Inicio.html) · [Manual](LEEME.md) · [Recetas](Maquinas.md) · [Resultados medidos](Pruebas/Resultados.txt)

## Cómo comprobar los cambios en una partida

1. Abrí una copia de **OrbitalDemo** y mirá al norte. La [conformadora](Pruebas/09-conformadora.png) está a la derecha de la pista. Iniciá un lote de paneles curvos sin mejoras. La barra completa 900 ticks de trabajo, equivalentes a 45 s a 20 TPS. Una pausa o un corte de energía prolongan el tiempo de espera.
2. Abrí el **Control de lanzamiento** con la mano vacía y elegí **Misión → Tierra → Luna**. En F5 se ven las dos etapas todavía [acopladas en órbita](Pruebas/61-acoplada.png). [Super Heavy se separa](Pruebas/61b-separacion.png) y [enciende Starship](Pruebas/62-orbita.png). En la Luna, abrí la consola de la rampa y desplegá la base.
3. En la M-01, ubicá el [único control de colonia](Pruebas/64-colonia.png) al fondo. Conectá un cable universal a la [toma FE trasera derecha](Pruebas/67-puerto-fe.png). Para ampliar sin mover el tendido, salí hacia el este y conectá la parte inferior del generador solar. Comprobá las reservas en **Proyectos → Noche lunar**.
4. Para volver, usá la consola de la rampa de Starship. Observá el ascensor, el cierre de la puerta y los motores inferiores. Los pulsos de las válvulas del casco se disipan antes que el chorro de los motores. En la Tierra, los brazos interceptan la etapa superior. La recuperación independiente de Super Heavy requiere una Torre Mk2 y el kit instalado antes de salir.
5. En otra prueba, usá un escritorio sincronizado a 100 bloques de la plataforma y elegí una misión automática. Podés enviar la carga desde ahí. Las misiones tripuladas empiezan junto a la nave.

## Qué se verificó

| Prueba | Resultado |
| --- | --- |
| 1. Fabricación | Las cinco recetas de la conformadora comparten el tiempo base. El banco conserva sobrantes, permite pausar y reanudar y deja el cofre ajeno intacto. Se comprobó el consumo de la metanación y la configuración de caras. |
| 2. Super Heavy | La reposición pide 33 motores y el conjunto inicial, 36. La prueba rechaza el montaje incompleto con 35. Las piezas pagadas se conservan por trabajo. También se ensayaron la reserva de propelente, la captura, la pérdida, la revisión y la persistencia de la Torre Mk2. |
| 3. Radio y mando remoto | Se pasó de la frecuencia 1 a la 42. Se midió el consumo de la antena durante la cuenta y al cancelarla. A 100 bloques se probaron repetidor, L-01, Luna y red lunar, incluida la protección contra órdenes duplicadas. |
| 4. Campaña | El escenario acelerado completó 25 misiones Falcon, seis trasvases y un viaje tripulado en Starship de ida y vuelta. El ascenso alcanzó 1.213,68 bloques de altura relativa. La transición ocurrió en el tick 840, la separación en el 1.140 y el encendido superior en el 1.180. |
| 5. Pasajeros | Dragon abrió la escotilla y admitió embarque manual, cancelación y una cuenta de 300 ticks. Quedó en tierra después de desembarcar. Se probaron permisos, dos tripulantes simulados, rechazo de un tercero y reconexión en órbita. |
| 6. Estación | El recorrido abarcó 10 salas, 9 compuertas, 141 ventanas, 176 interacciones y 10 anclajes de pared. Se comprobaron protección en supervivencia, brecha en creativo, aislamiento, inercia, frenado, reparación y presurización. Se ejercitaron anexos, óptica y logística en el servidor. |
| 7. Terreno lunar | La muestra de seis semillas abarcó 13.824 chunks. El 4,35 % contenía cobre, estaño u oro lunar en impactos. La prueba mide esos tres minerales añadidos. Los depósitos previos de osmio, bauxita e ilmenita se conservaron. |
| 8. Energía | La prueba usa un generador solar de Mekanism bajo sombra con una carga controlada y tres cables universales. Verifica transferencia, desconexión, reconexión, límite de almacenamiento y sellado tras una ampliación. No mide la producción del panel durante un ciclo solar entero. |
| 9. Base y superficie | Se verificaron un único control y la plaza de 12 bloques con el R-01. Las marcas del vehículo son temporales. La prueba de amanecer comprueba la pérdida del tendido, la reposición de un cable, el aporte de 200 FE/t del puesto de Orbital y las ocho bandejas iluminadas. |
| 10. Distribución y video | Se comparó el contenido del paquete con la instalación manual, se reabrió el mundo de demostración y se revisaron siete montajes de juego. Los tiempos de fabricación y los vuelos de los videos están acelerados. |

## Reproducción y límites

La suite de Forge pasó **49 de 49 pruebas** desde el proyecto y **49 de 49** con el JAR de distribución cargado en un segundo proyecto. El cliente de prueba y las herramientas de filmación quedan fuera del JAR. El mundo de la entrega se abrió con éxito en otro perfil usando el JAR, los cinco complementos requeridos y un asistente local para entrar en la demo. La comprobación de materiales revisó 197 planos y obras con seis cantidades de recambios del Falcon.

Desde la raíz del proyecto, ejecutá `java "-Dfile.encoding=UTF-8" VerificarEntrega.java 10` con Java 17. Las diez pasadas revisan integridad de archivos, referencias y recursos, sin volver a jugar diez campañas. En la carpeta `forge`, `node revisar-videos.mjs` requiere FFmpeg y comprueba la lectura de los MP4.

**Pendientes detectados.** Al poner todo el cableado en un solo tick del mundo de pruebas se registraron tres avisos de actualización anticipada de Mekanism. Los cables aparecieron y transfirieron energía. El encabezado de la pantalla lunar y el pronóstico se actualizan a ritmos distintos. En la [captura del pronóstico](Pruebas/69-pronostico.png) la diferencia es de 1.278 FE. La prueba opcional con JEI de Maven pasó al añadir MezzConfig 0.7.1 al entorno de ensayo. Se verificaron siete categorías, 164 recetas, 880 ranuras y cuatro consultas de recetas y usos en la demo reabierta. En esa misma corrida JEI aisló una excepción al registrar las recetas del replicador de More Machine 1.2.1. Esas recetas podrían faltar en el visor. La partida interactiva se abrió sin JEI.

Se usaron mundos descartables con relojes acelerados, materiales de ensayo y jugadores simulados en el servidor. Quedan sin verificar las sesiones largas con dos clientes humanos, la interrupción del proceso de servidor durante una captura, la migración completa de mundos con otras combinaciones de mods y todos los idiomas en cada pantalla. Algunos textos se muestran en español. Las partidas antiguas conservan su construcción. Hacé una copia antes de actualizar.

Las trayectorias, la velocidad de vuelo y la propulsión son simplificaciones para jugar. La superficie visitable es la Luna. Marte sigue pendiente.
