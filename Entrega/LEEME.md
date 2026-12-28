# Mekanism Orbital · 0.1.4

Minecraft Java 1.20.1 · Forge 47.4.28 · Java 17

En **Orbital - Primer lanzamiento** podés subir a la Starship y viajar desde la Tierra hasta la superficie lunar. Para ir a la ISS usá Dragon en un Falcon 9. Las dos rutas son independientes.

La carpeta de entrega incluye siete videos con capítulos. Abrí **Inicio.html** para reproducirlos. Los MP4 se distribuyen por separado del paquete de instalación.

| Recorrido | Duración | Archivo |
| --- | --- | --- |
| Fabricación y primer encendido | 1:48 | `Starship - Del taller al despegue.mp4` |
| Falcon 9 y despliegue del módulo de luz | 1:16 | `Falcon 9 - Carga orbital.mp4` |
| De un módulo a la estación completa | 1:32 | `ISS - Montaje y vida orbital.mp4` |
| Viaje en Dragon y amerizaje | 1:24 | `Dragon - Ida y vuelta.mp4` |
| Alunizaje, construcción de M-01 y vehículos | 2:16 | `Starship - Mision lunar.mp4` |
| Captura entre los brazos de la torre | 0:28 | `Starship - Regreso.mp4` |
| El primer amanecer y el tendido solar | 0:48 | `Luna - El primer amanecer.mp4` |

Las tomas usan los modelos y escenarios del juego. Se aceleraron tiempos de montaje y vuelo y se hicieron cortes de cámara en mundos de prueba. El audio, los rótulos y los capítulos se montaron después de grabar.

[Primer lanzamiento](#primer-lanzamiento) · [Frecuencia](#frecuencia-de-la-plataforma) · [Visita a la ISS](#visita-de-prueba-a-la-iss) · [Máquinas y recetas](Maquinas.md) · [Trajes](#trajes) · [Campaña lunar](#del-rv-01-a-la-luna) · [Regreso](#alunizaje-y-regreso) · [Primera noche](#el-primer-amanecer) · [Astillero](#astillero-y-proyectos-de-la-iss)

## Instalación

Necesitás Minecraft Java Edition. Guardá una copia de tus mundos y elegí una de las dos instalaciones. **Si actualizás una partida anterior**, desde la versión 0.1.2, el mod retira el mástil terrestre de la plataforma y de los inventarios. Podés dejar libre su lugar.

- **Importación.** En un lanzador compatible con Modrinth, elegí **Importar desde archivo** y seleccioná `Mekanism-Orbital-0.1.4.mrpack`. Necesitás conexión para descargar las dependencias. Abrí el perfil nuevo. Ya incluye la demo.
- **Instalación manual.** Abrí Minecraft Java 1.20.1 una vez y cerralo. Ejecutá `forge-1.20.1-47.4.28-installer.jar` con Java 17 y elegí **Install client**. Asignale al perfil Forge una carpeta de juego nueva. Ahí copiá la carpeta `mods` de la entrega con los seis JAR. Dejá el instalador afuera. Extraé `OrbitalDemo.zip` de modo que quede `saves/OrbitalDemo/level.dat`. Iniciá el perfil Forge.

En **Mods** comprobá que aparezcan Mekanism Orbital 0.1.4 (`Mekanism-Orbital-1.20.1-0.1.4.jar`), Mekanism con Generators, Additions y Tools 10.4.16.80, y Mekanism More Machine 1.2.1. Usá los mismos seis mods en clientes y servidor. Si actualizás una partida anterior, reemplazá el JAR de Orbital en el perfil para que quede una sola versión. Si falta la partida en **Un jugador**, revisá que `level.dat` esté dentro de una sola carpeta bajo `saves` del perfil activo.

**Recetas con JEI.** Si querés consultar recetas desde el inventario, podés instalar Just Enough Items para Forge 1.20.1 en el cliente. La integración usa la API 15.75.0.244. Colocá el cursor sobre una pieza y pulsá **R** para ver su receta o **U** para ver en qué se usa. Podés consultar la conformadora, el banco con o sin bastidor, el compactador, el fundidor de hielo, el reactor de metanación y el Control de lanzamiento. Las CNC figuran en More Machine. Para los repuestos de una etapa concreta, seguí la lista del controlador. JEI es opcional.

**Para jugar con otras personas**

1. Usá Minecraft Java 1.20.1, Java 17 y Forge 47.4.28. En un servidor dedicado, instalá Forge con **Install server** y copiá los mismos seis JAR de la entrega en la carpeta `mods` del servidor y de cada cliente. Si abrís un mundo en LAN, cada jugador necesita también ese perfil. La guía cubre esta combinación de versiones. Otros mods, permisos de construcción o límites del mundo pueden afectar el montaje y los viajes.
2. Antes de colocar las máquinas, un operador con permiso de nivel 2 puede crear un equipo del marcador de Minecraft (scoreboard) con `/team add orbital`. Para sumar a los jugadores, ejecutá `/team join orbital Ana` y `/team join orbital Leo`, cambiando Ana y Leo por sus nombres de Minecraft. Comprobá los integrantes con `/team list orbital`. Si ya tienen un equipo, usá su nombre en lugar de `orbital`.
3. Construí la plataforma con ese equipo. Si cambiás de equipo, la ISS, las máquinas y la colonia quedan en el equipo original. Sin equipo, cada jugador tiene su propia campaña. El botón **Público** permite abrir el panel, pero para sincronizar y embarcar hay que pertenecer al equipo de la misión.
4. Desde el controlador o el escritorio, elegí **Frecuencia → Sincronizar**. Cada integrante puede comprobar el progreso con `/mek orbital estado`. Para jugar la campaña juntos, usá la instalación del equipo. Las plataformas de prueba de `/mek orbital starship` y `/mek orbital falcon9` tienen redes independientes.
5. En un vuelo tripulado pueden viajar **un piloto y un acompañante**. En supervivencia, cada uno necesita su propio traje. Para despegar, el piloto inicia la misión en el controlador, a pie. El acompañante se ubica a menos de cuatro bloques, también a pie, y mantiene **Mayús** al confirmar la salida. Los demás deben alejarse más de 21 bloques del eje antes del encendido. Para volver de la ISS, cada jugador sube por la escotilla de Dragon.
6. Durante la cuenta, quien dio la orden puede cancelarla. Si se desconecta o pierde acceso, otro integrante del equipo puede detenerla. Si perdés conexión en vuelo, volvé a entrar con el mismo personaje y equipo para retomar el asiento o llegar al destino si el viaje ya terminó.

## Primer lanzamiento

La primera vez que abras la copia de **Orbital - Primer lanzamiento**, Minecraft puede mostrar el aviso de generación experimental por las dimensiones del addon. En esa demo elegí **Continuar**. Para arrancar de cero podés volver a extraer el ZIP en otra carpeta de guardado.

1. Abrí la demo en **Un jugador**. Desde la franja celeste, mirá al norte. El escritorio **Control de misión** ya está sincronizado en la frecuencia 1. Con la mano vacía, hacé clic derecho en el **Control de lanzamiento** del piso, justo delante del escritorio.
2. Elegí **Misión → Tierra → Luna**. El depósito ya trae el filtro y la base móvil M-01. Cuando leas **Prevuelo correcto**, pulsá **Volar a la Luna · 30 s**. Si falta algo, pasá el cursor por el aviso de prevuelo.
3. Como piloto, dejá que el ascensor y la pasarela te lleven a la cabina. Los espectadores tienen que alejarse más de **21 bloques del eje** antes del encendido. A velocidad normal, la cuenta dura 30 segundos, el primer tramo 90 y el descenso 60. Llegás en **3 minutos** si el sitio está libre.
4. Al pie de la rampa, abrí la consola **Starship · Luna**. Probá **Desplegar M-01** o elegí **Luna → Tierra** y confirmá con **Volver en Starship**. El regreso tarda **2 min 30 s** a velocidad normal. En la Tierra, los brazos de la torre reciben la nave superior.

En la vista exterior de Starship, las cuatro **válvulas de maniobra** integradas en el casco expulsan pulsos breves de gas caliente durante el descenso y el ascenso lunar. El empuje continuo sale de los tres motores de popa. Los **33 motores de Super Heavy** pertenecen a la etapa inferior y se quedan en la Tierra o se pierden al separarse, según el equipo de recuperación.

Para probar el taller, a la derecha de la pista hay una **Conformadora de casco** con 24 chapas arriba. Poné aleación infundida abajo y retirá los paneles de la ranura azul. Para largueros, invertí el orden. Cada lote tarda 45 segundos sin mejoras. El botón rojo alterna entre ignorar redstone, señal alta y señal baja.

En las consolas, elegí una orden a la izquierda y confirmala a la derecha. Usá la rueda para recorrer las listas. Al pulsar el ícono de inventario del lateral, las 27 ranuras de la izquierda reciben insumos y las 9 de la derecha guardan los productos. Pulsá **Volver** para regresar al panel.

**Dónde abrir Proyectos.** Desde la pantalla principal de cada terminal, pulsá **Proyectos** arriba a la izquierda. En el escritorio terrestre aparece como **Plan**. Si ves el inventario de la máquina, volvé al panel principal. Poné los insumos en **Entradas y salidas**. Cuando hay un solo proyecto, el botón abre directamente ese panel.

| Terminal | Proyectos disponibles |
| --- | --- |
| Control de misión en la Tierra | Ampliar la ISS, Ruta del hielo y Telescopio |
| Terminal de la ISS | Astillero, Ampliar la ISS, Óptica, Telescopio, Mapa térmico, Muelle de carga y Ruta del hielo |
| Control de colonia en M-01 | Noche lunar, Mapa térmico, Muelle de carga, Ruta del hielo y Óptica |
| Cultivos o Banco de energía en la Luna | Noche lunar |
| Garaje lunar | Ruta del hielo |
| Puesto de radio | En la Luna, Radioastronomía, Mapa térmico y Telescopio. En la ISS, Astillero, Ampliar la ISS y Mapa térmico. En la Tierra, Mapa térmico y Telescopio. |

### Frecuencia de la plataforma

La **Red local** lleva 11 bloques. Poné la parabólica en el centro de un pedestal de **3 × 3 carcasas de acero** con cielo abierto y colocá el escritorio de **Control de misión**. Conectá un cable universal al costado del pie de la antena, encima de la carcasa central. Alimentá también el escritorio y el Control de lanzamiento.

Abrí **Frecuencia** en la cabecera del escritorio o del controlador. Elegí un canal de **1 a 9999** y pulsá **Sincronizar**. Si movés el escritorio o la antena, mantenelos a 160 bloques o menos del controlador, con la zona cargada, y volvé a sincronizar. Las plataformas compactas de los comandos ya traen el enlace configurado.

**Para comprobar la señal**, hacé clic derecho en la parabólica. El seguimiento consume **40 FE/t** durante la cuenta y el vuelo, o si hay repetidores en órbita. Usa primero la energía del plato y después la reserva de radio que carga el escritorio. Para ingresar líquidos, gases o piezas usá las conexiones del controlador o su depósito.

### Lanzar a distancia

Ubicá el **Control de misión** a 100 bloques del eje y sincronizalo antes de partir. Acercate a menos de 8 bloques del escritorio. Ahí abrí **Misión remota**, elegí la carga, revisá el prevuelo y pulsá **Lanzar**. Durante los 30 s de cuenta regresiva, el operador que dio la orden puede cancelar desde ese mismo puesto. El controlador necesita los insumos físicos. El enlace mantiene activa la plataforma durante el vuelo aunque salgas de la distancia de simulación.

Los vuelos remotos son automáticos. Si enviás Starship a la Luna desde el escritorio, puede desplegar M-01 y regresar sin llevarte. Este envío no desbloquea la recuperación de Super Heavy. Para despegar desde la Tierra a bordo de Starship o Dragon, iniciá la misión en el controlador de la plataforma.

Con un Falcon de carga podés lanzar el repetidor terrestre, el telescopio, el módulo de luz o el repetidor lunar L-01. La entrega de cada servicio deja un satélite con paneles desplegables. L-01 enlaza la superficie con la red de la Tierra.

### Mejoras de Mekanism

La conformadora, el banco, el reactor de metanación, el compactador y el fundidor de hielo aceptan las mejoras originales de **velocidad**, **energía** y **silencio**. Abrí la ventana de mejoras con la flecha de la derecha. Colocá la mejora en la ranura superior. Para retirarla, seleccionala en la lista, pulsá **Desinstalar** y recogela abajo. Las mejoras se aplican entre lotes.

La velocidad reduce el tiempo por pieza y aumenta el consumo instantáneo. Energía reduce el consumo y amplía el almacenamiento. Si al retirar una mejora la reserva no entra en la nueva capacidad, gastá primero parte de esa energía. En la pestaña podés comparar el consumo por ciclo y la potencia requerida antes de cambiar nada. El lanzamiento, las maniobras y la cuenta regresiva conservan sus tiempos.

### De dónde salen los materiales

En el banco, hacé clic en el nombre del plano. Buscá por nombre o elegí el ícono de la pieza. Las siluetas señalan lo que falta. **Cargar** muestra los materiales disponibles en tu inventario y la barra rápida. **Confirmar** los mueve al banco. También podés cargar las entradas a mano o con transportadores. Después pulsá **Iniciar**.

Para automatizar, abrí el engranaje **Configuración lateral**. Elegí el recurso y hacé clic en una cara para cambiar el modo. Por ejemplo, en el banco usá **Ítems → Arriba → Entrada** y **Ítems → Abajo → Salida**. El canal de energía se configura por separado.

## Comandos

También podés escribir `/mekorbital` en lugar de `/mek orbital`.

| En el chat | Para qué sirve |
| --- | --- |
| `/mek orbital ayuda` · `/mek orbital estado` | Ver comandos y progreso del equipo. |
| `/mek orbital receta panel` | Consultar insumos. Probá `chapa`, `hormigon`, `base`, `portico` o usá Tab. |
| `/mek orbital inspeccionar` | Ubicar faltantes en la máquina apuntada. También sirve un clic derecho con paxel de acero. |
| `/mek orbital radio` · `/mek orbital estacion` · `/mek orbital luna` | Consultar el enlace, la habitabilidad de la ISS y el estado de la misión lunar. |
| `/mek orbital starship` | Preparar una plataforma de 11 × 11 y una **Starship tripulada** para ir a la Luna. |
| `/mek orbital falcon9` | Preparar una plataforma de 7 × 7 y un **Falcon 9 de carga** con un repetidor. |

Los dos últimos admiten `invocar` antes del nombre. Requieren trucos o permiso de nivel 2. Usalos a pie en la Tierra, sobre suelo natural llano y seco, con cielo libre y salida al sur. El chat te indica la posición del controlador.

- **Starship.** En supervivencia equipate el traje EVA cargado. Abrí **Misión → Tierra → Luna** y pulsá **Volar a la Luna · 30 s**. Embarcás durante la cuenta.
- **Falcon 9.** Elegí **Misión → Repetidor → Lanzar**. Es un vuelo sin piloto. Retrocedé por la pista hacia el sur hasta quedar a más de 21 bloques del eje antes del encendido.

Cada base de prueba tiene su propia red y carga para un vuelo. Los lanzamientos de prueba quedan fuera de la campaña. Tras la revisión, repetí el comando a menos de 64 bloques de tu base para reutilizarla si sigue íntegra, privada y vacía.

### Visita de prueba a la ISS

En creativo, con trucos o permisos de operador, escribí `/mek orbital estacion visitar` a pie en la Tierra. Conservás tu inventario. Desde el núcleo, avanzá al sur por el nodo hasta la cúpula. Las compuertas arrancan cerradas. Abrilas con clic derecho en el mando del marco.

Para probar una brecha, equipate el traje EVA. Si estás volando en creativo, tocá dos veces Espacio para desactivar el vuelo. Hacé clic derecho en el **anclaje mural** de la sala, sacá un bloque de una ventana lateral y reponelo. Mientras estés sujeto, la fuga no te arrastra. La estación de prueba conserva los daños y está separada de tu campaña.

**Salí con `/mek orbital estacion volver`.** También podés elegir **Finalizar visita → Preparar regreso** en la terminal del núcleo y pulsar **Enter** en el chat. En una visita de prueba el viaje de vuelta en Dragon está deshabilitado.

## De la chapa a la Starship en supervivencia

1. Creá una partida de supervivencia. Si jugás en equipo, formalo antes de colocar las máquinas. Fabricá la guía con un libro y un lingote de acero. Leela con clic derecho en el aire. La **laminadora CNC** convierte dos lingotes de acero en una chapa. En la **conformadora**, tres chapas y una aleación infusionada dan un panel curvo.
2. Alimentá el **banco de integración** con cable universal. Buscá la pieza por nombre y elegí **Cargar → Confirmar → Iniciar → Sacar**. Fabricá siete soportes y una cuna. Dejá dos filas libres detrás del banco. Con las piezas en tu inventario, elegí **Obra → Bastidor → Construir**.
3. Poné el **Control de lanzamiento** con dos bloques libres debajo. El eje queda siete bloques al norte. En **Obra**, completá Plataforma, Red local, Pórtico y Torre, hasta 32 piezas de tu inventario por clic. Alimentá el escritorio, la parabólica y el controlador. Dejá cielo abierto sobre la antena y elegí **Frecuencia → Sincronizar**.
4. Consultá `/mek orbital receta pesada`. De las **274 piezas** del manifiesto, 140 son de Super Heavy y 134 de Starship. En el banco con bastidor fabricá las **36 unidades motrices** incluidas en esa cuenta, **33 para Super Heavy y 3 para Starship**. En el controlador elegí **Taller → Starship**. Si te faltan piezas en el depósito, usá **Aportar del inventario → Confirmar**. Pulsá **Iniciar montaje**. Lleva 30 minutos a 20 ticks por segundo y consume 600 FE/t. La redstone, los cortes de energía y los jugadores sobre el eje pausan el trabajo.
5. Para el primer viaje tripulado, colocá **1 filtro y 1 M-01** en las entradas del controlador desde **Misión → Tierra → Luna → Revisar carga**. Completá los depósitos de la tabla de abajo, equipate el traje EVA cargado y pulsá **Volar a la Luna · 30 s**. Podés viajar antes de construir la ISS o enviar el rover.

**Qué vuelve a la plataforma**

| Vuelo | Regreso | Qué preparar después |
| --- | --- | --- |
| Starship tripulada | La nave superior espera en la Luna hasta que ordenes el regreso desde la rampa. | Tras la revisión, elegí **Reapilar etapas** si recuperaste las dos o **Reponer Super Heavy** si volvió solo Starship. |
| Starship de carga lunar | La nave superior regresa automáticamente. La primera entrega se descarga en persona. El muelle permite automatizar las siguientes. | Revisá el estado del propulsor y la recepción de la carga antes de enviar otro palet. |
| Falcon 9 de carga o con Dragon | Vuelve la primera etapa. Si viajaste en Dragon, la cápsula queda acoplada en la ISS hasta que vuelvas a Tierra. | Usá **Revuelo de carga**, **Integrar Dragon** o **Revuelo de Dragon**, según la misión y las piezas recuperadas. |

**Sin recuperación del propulsor**, Super Heavy se descarta al separarse. Cuando vuelva Starship, consultá `/mek orbital receta reposicion_a`. En **Taller → Reponer Super Heavy**, el pórtico usa **140 piezas**, incluidos los 33 motores, y tarda 17 minutos con el acople de Starship.

**Después del primer alunizaje tripulado**, en la plataforma industrial libre, abrí **Obra → Torre Mk2**. Instalá la mejora y luego el kit de retorno fabricado en el banco con bastidor. Con ambos instalados, la torre intenta recuperar Super Heavy a los **86 s del encendido**. Mantené la frecuencia, la energía y la zona de captura despejada. Si la captura falla, se pierden el propulsor y su kit. La torre conserva la mejora. Las bases compactas de prueba siempre descartan el propulsor.

**Si recuperaste las dos etapas**, al terminar la revisión elegí **Taller → Reapilar etapas**. Con la configuración inicial, el lote normal lleva 15 piezas y tarda 4 min. Cada cinco capturas se suman repuestos y cada diez corresponde un reacondicionamiento. Consultá `/mek orbital receta reapilar` y el [detalle de costos y configuración](Maquinas.md).

Quedate cerca de la plataforma durante el montaje y la revisión. La revisión de Starship o de Falcon consume **100 FE/t**. Cada quinta recuperación pide repuestos en el depósito del controlador. Para Starship son 12 losetas y 1 juego de orejetas. Para Falcon son 4 patas. Puede hacer falta una unidad motriz. Si también se recuperó Super Heavy, al regresar Starship se suma una revisión de **60 s a 100 FE/t** con la configuración inicial.

### Reubicar el controlador con la nave en reposo

Solo el propietario puede trasladar el control. Esperá a que termine cualquier operación y cerrá todos los paneles del controlador. Con el **paxel de acero** en la mano principal, hacé **Mayús + clic derecho** sobre el control y repetí el gesto sobre la cara superior de un bloque sólido y seco, con aire arriba. Tenés **60 segundos**. Para cancelar, repetí el gesto en el mismo control.

Elegí un lugar en la Tierra a **6–32 bloques horizontales del eje** y hasta **12 bloques de desnivel**. El escritorio y la parabólica vinculados deben estar cargados y a 160 bloques o menos del nuevo puesto. La nave y el eje quedan en su lugar. El controlador conserva las cargas y la frecuencia. Volvé a conectar las tuberías y los cables en el destino. Si rompés el controlador después de la revisión, podés perder la etapa recuperada.

Para embarcar en Starship o Dragon desde la Tierra, iniciá la misión a pie a **6 bloques o menos del controlador** o a **12 bloques o menos del eje**. La torre te sube a la cabina durante la cuenta.

### Qué cargar en el controlador

Cada despegue requiere **60.000 FE y 4.000 mB de agua** además de los insumos de la tabla. Son cantidades base, sin reserva de retorno. Para distinguir las conexiones, abrí **Misión → O₂ y LOX**, elegí **Marcar O₂ gas** o **Marcar LOX** y cerrá el panel. Usá un tubo presurizado para el O₂ respirable y una tubería mecánica para el oxígeno líquido.

| Misión | Combustible líquido | LOX | O₂ gaseoso |
| --- | --- | --- | --- |
| Starship tripulada · Tierra → Luna | 96.000 mB de metano | 96.000 mB | 6.000 mB |
| Starship sin piloto · Red lunar, Nodo lunar, Garaje, Excavadora o Camión | 26.000 mB de metano | 26.000 mB | — |
| Starship sin piloto · demás cargas de la colonia | 25.000 mB de metano | 25.000 mB | — |
| Falcon 9 · repetidor, RV-01 o módulo de la ISS | 12.000 mB de aviación | 12.000 mB | 12.000 mB solo para Reciclaje |
| Falcon 9 · Dragon | 10.000 mB de aviación | 10.000 mB | 6.000 mB |

**Con la Torre Mk2 y el kit**, sumá la reserva que indique el prevuelo para Starship. Con el 15 % inicial, el viaje tripulado pide **110.400 mB de metano y 110.400 mB de LOX**. La carga de 26.000 mB pasa a 29.900 y la de 25.000 a 28.750 de cada líquido. Mantené **60.000 FE adicionales** en el controlador para la captura. El agua y el O₂ gaseoso quedan iguales.

Para el combustible de aviación, combiná etileno e hidrógeno en el infusor químico. Licuá el precursor en el condensador giratorio. Si elegís **Cisterna** en el Falcon 9, sumá la carga de trasvase que indica el panel, hasta 16.000 mB de LOX y 16.000 mB de metano líquido.

## Trajes

Dragon admite el traje de cabina si la estación está sellada. Para los vuelos tripulados a la Luna y las salidas al vacío, equipate el EVA desde la Tierra. En creativo es opcional.

1. Fabricá el casco, la mochila, el pantalón y las botas EVA por separado en el banco con bastidor. Cada pieza mejora la correspondiente de cabina. Si conservás un paquete antiguo, dejá tres espacios libres en el inventario para que se convierta en las cuatro piezas.
2. Con la mochila en la mano, hacé clic derecho en un controlador con energía y O₂ gaseoso. Para cambiar el filtro, dejá el repuesto en la entrada y repetí con Mayús y la otra mano libre. Volvé a llenar los depósitos del controlador antes de iniciar el vuelo.
3. Equipate las cuatro piezas del mismo traje. Antes de partir comprobá la mochila EVA llena con **1.200 de O₂, 30.000 FE y 1.800 s de filtro**. El visor calcula la autonomía exterior y señala el regreso. De noche, el traje consume más energía en la Luna.

**Para recargar durante el viaje**, usá la **Terminal de la ISS** o el **Control de colonia** dentro del módulo presurizado. Con la mochila EVA equipada y las manos vacías, hacé Mayús + clic derecho. La terminal aporta O₂ y energía de la red y cambia el filtro usado si llevás repuesto. Para conservar un filtro con carga, usá la mochila en la mano con clic derecho sin Mayús. Para renovar el filtro del hábitat, usá un repuesto sobre el bloque **Filtro de aire**.

## Del RV-01 a la Luna

**Podés elegir por dónde empezar.** Si querés pisar la Luna, lanzá una Starship desde la Tierra. Si querés explorar el terreno a distancia, usá dos vuelos de Falcon 9. Para visitar la ISS en supervivencia, armá sus módulos con Falcon y viajá en Dragon.

### Starship para el viaje tripulado

1. En el **Control de lanzamiento** elegí **Misión → Tierra → Luna**. El vuelo requiere **1 filtro** y, hasta que instales el campamento, **1 base móvil M-01**. Si querés llevar el auto biplaza, poné también **1 R-01** en las entradas del controlador junto a la base. Para construir la colonia y explorar cráteres, llevá un pico de hierro o mejor, filtros de repuesto y cuatro cuadernas extra en tu inventario.
2. Equipate el traje EVA cargado. Abrí **Revisar carga** y verificá las entradas y los depósitos. Cuando leas **Prevuelo correcto**, pulsá **Volar a la Luna · 30 s**.
3. Durante los primeros 12 segundos de la cuenta, la torre te lleva en ascensor y por la pasarela hasta la cabina. Tras los 30 segundos de cuenta se enciende Super Heavy. El vuelo y el descenso son automáticos.

**Desde el encendido**, a 20 ticks por segundo y con el sitio de alunizaje despejado, el viaje sigue esta secuencia.

| Tiempo | Qué pasa a bordo |
| --- | --- |
| 0–42 s | Starship y Super Heavy ascienden juntas más de 1.100 bloques y pasan a la dimensión de órbita por un corredor separado de la ISS. |
| 42–57 s | Las dos etapas giran juntas para alinearse con la trayectoria lunar. A los 57 s se separan. Con la Torre Mk2 y el kit instalados, Super Heavy emprende el regreso a la Tierra. |
| 59 s | Se encienden los motores de Starship para continuar hacia la Luna. |
| 90–150 s | La nave frena, se aproxima y desciende en vertical. Toca suelo a los 147 s y podés bajar a los 150 s. |

La nave espera tu orden de regreso en la superficie. Seguí con [Alunizaje y regreso](#alunizaje-y-regreso).

En Starship podés llevar **un acompañante del mismo equipo**. Debe llevar su propio traje cargado, estar a pie a menos de cuatro bloques del piloto y mantener pulsada Mayús **cuando el piloto inicia el viaje**. Repetí el embarque para la vuelta de la Luna.

### Falcon 9 para el satélite y el RV-01

1. Completá **Obra → Línea Falcon**. En **Taller** montá **Falcon 9 · carga**. La primera misión lleva un satélite de comunicaciones. Elegí **Misión → Repetidor → Revisar carga**, poné el satélite en una entrada y pulsá **Lanzar**. Alejate más de 21 bloques del eje antes del encendido.
2. Cuando vuelva la primera etapa y termine su revisión, montá un **Revuelo de carga**. Fabricá en el banco con bastidor **1 RV-01 y 1 descensor**. Cargalos por separado en las entradas del controlador. Con un repetidor operativo y señal, elegí **Misión → Enviar RV-01 → Lanzar**. Este vuelo también es automático.
3. Desde el escritorio enviá el rover a **planicie**, **borde** y **sombra**. Esperá cada llegada antes de elegir la siguiente ruta. Al reunir las tres mediciones, pulsá **Validar informe**. Si perdés cobertura, consultá `/mek orbital radio` y revisá la energía de la parabólica y la reserva del escritorio.
4. En la Luna, la **Baliza del explorador** permite consultar la posición y batería del RV-01. Conectale energía. Con el rover de tu equipo a **32 m o menos**, hacé **Mayús + clic derecho** en la baliza con la mano principal vacía. La recarga usa los FE de la baliza hasta alcanzar **100.000 FE** o agotar su reserva.

### Falcon 9 y Dragon para la ISS

1. Enviá **una entrega por vuelo de Falcon 9 de carga**. Las primeras siete son Núcleo central, Nodo, Energía, Reciclaje, Hábitat, otro Hábitat y Esclusa, en ese orden. Para Reciclaje cargá también 12.000 mB de O₂ gaseoso. Consultá el estado con `/mek orbital estacion`.
2. Con las siete entregas completas, energía en la ISS y el puerto libre, montá **Falcon 9 · Dragon**. Si conservás la primera etapa de Falcon, elegí **Integrar Dragon**. Si también recuperaste la cápsula, elegí **Revuelo de Dragon**. Cuando queden menos de 1.800 segundos de filtro en la ISS, agregá un filtro a las entradas.
3. Equipate el traje y elegí **Misión → Embarcar · Dragon → Volar a la ISS · 30 s**. Si van dos, al iniciar el viaje el acompañante del mismo equipo debe llevar el traje y mantener pulsada Mayús a pie a menos de cuatro bloques del piloto. La torre los sube durante la cuenta.

La entrega de **Energía** instala las alas solares. Por eso la terminal cuenta **seis módulos** después de los siete vuelos. La estación de visita también incluye Telecomunicaciones, Laboratorio, Cúpula y Muelle pesado.

**Acople asistido opcional.** Dragon se acopla sola si dejás pasar el aviso. Si querés intervenir, mantené visible el visor y pulsá **Saltar** (Espacio por defecto) cuando aparezca **Alinear**. Solo el piloto toma el mando. El avance hacia el puerto sigue siendo automático.

En los últimos cinco metros, corregí la posición con pulsaciones cortas de **A y D** hacia los lados y **W y S** hacia arriba y abajo. Dejá la marca verde a **10 cm o menos** del centro. Podés volver al piloto automático con otra pulsación de **Espacio**. Si llegás desalineado, Dragon retrocede hasta los cinco metros y reintenta el acople automáticamente con la misma tripulación.

**Para volver en Dragon desde la ISS**

1. En la **Terminal de la ISS** del núcleo, elegí **Regresar en Dragon → Volver a Tierra**. Se abre la escotilla circular de la pared norte. Si todavía nadie subió, podés usar **Cerrar acceso** en la terminal.
2. Con el traje completo, acercate al aro y hacé **clic derecho en la escotilla abierta**. Cruzás el túnel en dos segundos. Cuando el piloto se sienta, el visor indica **A BORDO** y empieza la cuenta de **15 segundos** para el desacople.
3. Hay **dos plazas**. Si viajan de a dos, el segundo tripulante del mismo equipo debe hacer clic derecho en la escotilla con el piloto ya sentado y antes de que falten **3 segundos**. Durante el embarque o la cuenta, cualquiera a bordo puede pulsar **Agacharse** (Mayús por defecto) para cancelar. Ambos vuelven al núcleo y Dragon sigue acoplada.
4. Tras el desacople, el escudo se rodea de plasma durante la reentrada. Luego se abren los paracaídas. Al llegar, bajás a tierra firme frente a la cápsula, que puede quedar flotando en el agua. La recuperación es automática. Hacé clic derecho en Dragon para consultar el revuelo.
5. Cuando termine la revisión de la primera etapa, elegí **Taller → Revuelo de Dragon** en el Control de lanzamiento. Aportá una segunda etapa, un tronco nuevo y dos filtros. Al iniciar el montaje, la cápsula pasa del lugar de llegada a la línea Falcon.

## Cómo moverte por la ISS

En cabina, usá **WASD** para desplazarte, **Espacio** para subir y **Mayús** para bajar. Las compuertas entre módulos nuevos se instalan cerradas. Hacé clic derecho en el mando del marco para abrir o cerrar. Dejá libre el umbral.

Buscá la **Terminal de la ISS** junto a la pared norte del núcleo, a la izquierda del centro si mirás al norte. Con F3 podés comprobar el rumbo. Abrila con clic derecho para consultar la energía, el O₂, el filtro, las plazas y el estado del puerto. Si aparece **Sin Dragon**, necesitás una cápsula de tu equipo acoplada para volver.

La barra de energía de las pantallas principales de la terminal, el reciclador y la esclusa indica la reserva común de la ISS. En **Entradas y salidas** y **Configuración lateral** ves la reserva local de la máquina.

**Partidas anteriores.** Los módulos ya instalados conservan su distribución, muebles e inventarios. En los accesos nuevos, seguí las guías del piso y leé el rótulo de destino en cada sentido. Para recorrer la estación nueva completa sin tocar la tuya, usá `/mek orbital estacion visitar` en un mundo nuevo con comandos habilitados.

| Desde el núcleo | Qué encontrás |
| --- | --- |
| Sur | Nodo. Los dos hábitats quedan a los costados. Seguí al sur para llegar a la cúpula si la instalaste. |
| Oeste | Reciclaje. Desde ahí, Telecomunicaciones queda al norte y el laboratorio opcional al oeste. |
| Este | Esclusa. Desde ahí, el muelle pesado queda al norte. |

En la esclusa, hacé clic derecho en **Bahía de carga** para abrir el armario. En el laboratorio, consultá **Análisis de muestras** para ver cuántas recogió el RV-01 y si el informe está validado. En el núcleo, **Enlace de radio** indica la señal y los repetidores.

### Cómo asegurarte dentro de un módulo

Cada módulo nuevo tiene un **Anclaje de pared**. Buscá el aro en la pared sur, soltá Mayús y hacé clic derecho. Podés moverte por toda la sala mientras el cable integrado te protege de la succión de una fuga. El aro funciona sin equipo adicional. Si cae la presión, necesitás el traje EVA para respirar.

El visor indica **Anclaje mural · Mayús para soltar**. También podés soltarte con otro clic en el aro. Al salir del módulo te desconectás automáticamente. En la sala siguiente, usá su propio anclaje.

### Salidas al vacío y deriva

Antes de salir, elegí **Comprobar traje** en la consola de la esclusa. Equipate el **traje EVA completo** y llevá el **Cable de anclaje** en el inventario. Los pasamanos están en el exterior de la ISS.

1. Cruzá la puerta estanca del núcleo o de la esclusa con clic derecho. Ya afuera, mirá hacia arriba. Hacé clic derecho en el pasamanos a menos de cuatro bloques. Te sujetás a la barra y, si llevás el equipo, el cable se engancha automáticamente. Antes de soltarte, comprobá que el visor diga **Cable de 12 m conectado**.
2. Pulsá **Espacio** para impulsarte hacia donde mirás o **Mayús** para soltar la barra sin impulso. El cable sigue conectado y limita la distancia a **12 m**. Para desconectarlo, hacé otro clic en la misma barra o volvé al interior.
3. Al soltar las teclas **seguís a la deriva**. Con propulsión, usá WASD, Espacio y Mayús para maniobrar. Mantené **Espacio + Mayús** hasta frenar. El visor superior indica velocidad y motor activo.
4. La mochila EVA gasta **4 FE por tick de empuje o frenado**, además del soporte vital. También podés maniobrar con un jetpack de Mekanism o el módulo de jetpack de la MekaSuit, activo y con hidrógeno. Si reemplazás la mochila EVA por un jetpack, el traje queda incompleto y perdés su protección contra el vacío.

### Si se abre una brecha

En supervivencia necesitás un **pico o paxel** para picar el casco de la ISS. Al abrirse una brecha, el aire puede arrastrarte y expulsarte incluso por un hueco de un bloque. Si el aro está a tu alcance, hacé clic derecho para sujetarte. Si ya saliste al vacío, frená con el propulsor y seguí la flecha del visor EVA hacia la estación.

Dejá libre el umbral para que el módulo se aísle. Si falta una hoja de la compuerta interior, el aire circula entre las dos salas. Cuando se abre una brecha en el casco, las compuertas sanas más cercanas aíslan la zona afectada.

Para entrar a reparar, esperá a que termine de despresurizarse y usá el EVA cargado. El paso de emergencia vuelve a cerrarse a los cuatro segundos. Reponé los bloques del casco y las piezas dañadas de las compuertas. Esperá el aviso **Presión recuperada**. La bomba necesita O₂ y energía de la estación. En Reciclaje, elegí **Revisar circuito** para consultar las reservas.

### Descansar y recargar

Desde el nodo, entrá al hábitat del este o al del oeste. Cada dormitorio nuevo tiene **cuatro literas de dos bloques**, con las almohadas contra la pared norte y un pasillo al pie. Los dos hábitats básicos suman **ocho plazas**. En la terminal, elegí **Revisar hábitat** para consultar las plazas y la duración del filtro.

En un hábitat presurizado de la ISS o la Luna, hacé clic derecho en cualquiera de los extremos de la **litera**. Dormís hasta cinco segundos y recargás el O₂ de la mochila equipada. Podés levantarte antes. El descanso suelta el agarre y el cable, conserva tu punto de reaparición y deja correr el reloj sin saltar la noche.

Para recargar solo O₂, usá **Mayús + clic derecho** con las manos vacías. La litera necesita aire, filtros, energía y espacio para levantarte. Si el módulo pierde soporte vital, te despertás. El armario **Víveres** guarda nueve pilas de objetos.

## Alunizaje y regreso

1. Al bajar, ubicá la consola **Starship · Luna** en el extremo sur de la rampa, a siete bloques del eje de la nave. Anotá sus coordenadas con F3. La zona de aterrizaje se elige según el terreno y puede quedar a cierta distancia del campamento.
2. En la primera visita, pulsá **Desplegar M-01** para instalar la base móvil. Caminá por el terreno hacia la baliza del techo y entrá por la esclusa sur. Para cruzarla en cualquiera de los dos sentidos, hacé clic derecho, avanzá al centro y esperá dos segundos de descontaminación y tres de ajuste de presión. En las bases nuevas hay un solo **Control de colonia**, centrado contra la pared norte. Pasá por su izquierda para llegar a las ampliaciones. Antes de salir verificá la carga del EVA.
3. **Para volver**, seguí la flecha **Starship** del visor EVA hasta la consola de la rampa. La flecha **Base** apunta al campamento. Dejá libres el casco y la rampa. Con el EVA cargado, elegí **Luna → Tierra** y confirmá con **Volver en Starship**. Podés volver sin fundar una colonia. Conservá la plataforma de origen y, en la instalación industrial, la torre de captura. Solo la nave superior sale de la Luna.
4. En la Tierra, los dos brazos sujetan los pernos de Starship y bajan la nave hasta los apoyos. Después la sueltan y quedan plegados a la vista durante la revisión.

**El R-01 y sus huellas.** Si cargaste el auto con la M-01, buscá su plaza de 3 × 4 bloques al este del módulo. Si lo dejaste en la Tierra, esa zona queda libre. Hacé clic derecho para subir, apuntá donde querés ir y usá **W** para avanzar o **S** para retroceder. Con **Mayús + clic derecho** consultás la energía. Si sostenés una batería de 100 kFE y falta carga, la consumís para completar la recarga.

Las ruedas dejan dos marcas temporales sobre terreno lunar natural. Cada jugador ve los tramos que presenció. Las marcas se desvanecen en unos cuatro minutos o antes si salís de la zona o cambia el suelo. Las huellas antiguas dejan de tener modelo y colisión.

**Para recargar en la base**, acercá el vehículo a 16 bloques o menos del **Garaje lunar** y elegí **Cargar flota**. Usa energía de la colonia y omite los vehículos asignados al convoy. Para grabar y despachar una ruta abrí **Proyectos → Ruta del hielo** en el garaje.

**Ojo con la primera noche.** M-01 sola almacena 1,2 MFE. A plena carga y sin consumos extra alcanza para 12 min 30 s. La noche predeterminada dura 40 min. Consultá **Control de colonia → Proyectos → Noche lunar** antes del ocaso y reservá autonomía en el traje para volver a la nave.

**Dónde buscar las menas de impacto**

En la Luna, explorá **terreno generado por primera vez con la versión 0.1.2 o posterior**. Los sectores ya generados conservan sus bloques. Solo algunos cráteres medianos y grandes tienen vetas. Recorré la ladera interior, entre la mitad y el 70 % del camino desde el centro hasta el borde. Por ejemplo, si el borde está a 30 bloques del centro, buscá a unos 15–21 bloques.

Fijate si asoman vetas rojizas con verde (**cobre**), plateadas (**estaño**) o doradas (**oro**). El comienzo de la veta puede estar tapado por hasta cuatro bloques. Si encontrás una, picá debajo y a los costados. En los cráteres grandes también conviene revisar la ladera opuesta.

Usá un **pico de piedra o mejor** para cobre y estaño, y **de hierro o mejor** para oro. Con **Fortuna** podés obtener más metal en bruto. Con **Toque de seda** te llevás la mena entera para procesarla en la **Cámara de enriquecimiento** de Mekanism. En [Máquinas y recetas](Maquinas.md) tenés los rendimientos y usos de cada metal.

### Ampliar el campamento

1. Reuní **65 regolitos lunares**, una brecha de impacto y un megarregolito. Buscá este último debajo de las primeras tres capas del suelo. En **Control de colonia**, depositá uno de cada tipo y pulsá **Analizar muestras**. En el compactador, convertí los otros 64 regolitos en 16 placas y combinalas con las cuatro cuadernas. Poné los cuatro cimientos en el depósito del Control de colonia y pulsá **Instalar cimientos**.
2. Con el campamento instalado aparecen misiones de carga en la Starship de la Tierra. Empezá por **Red lunar**. Cargá **una ampliación y un palet**, seleccioná esa misión y pulsá **Lanzar**. El vuelo es automático. Alejate más de 21 bloques del eje antes del encendido.
3. La bodega manual admite **una sola entrega pendiente**. Cuando vuelva la nave, completá la revisión y elegí **Reapilar etapas** o **Reponer Super Heavy** según lo recuperado. Hacé un nuevo viaje tripulado con **Tierra → Luna**. Al aterrizar, elegí **Descargar módulo** y confirmá con **Descargar carga** en la consola de la rampa. Dejá espacio libre para la ampliación. Después de la primera descarga manual podés montar la grúa del **Muelle de carga** para recibir el **Nodo lunar** y las entregas siguientes cuando la zona esté cargada.
4. Con los cimientos instalados, 7,2 MFE, 3.000 de O₂ y filtros, pulsá **Iniciar ensayo** en el Control de colonia. El ensayo dura 120 segundos. Para **Certificar colonia** necesitás el nodo instalado, el ensayo aprobado y señal terrestre.

### Si morís en la ISS

En supervivencia individual, sin LAN ni equipo compartido, al pulsar **Reaparecer** podés volver al núcleo si Dragon está acoplada y no hay vuelos activos. Si la ISS quedó inaccesible, reaparecés normalmente y perdés Dragon. El puerto queda libre. El inventario sigue las reglas de tu mundo.

## El primer amanecer

Entrá por la esclusa sur de M-01. En los campamentos nuevos, el **Control de colonia** está de frente, contra la pared del fondo. Abrí **Proyectos → Noche lunar → Reservas**. Antes de salir a explorar, fijate si la marca roja del primer faltante aparece antes que la blanca de la primera luz en un puesto.

### Alimentar la M-01 con Mekanism

1. Colocá el **generador solar de Mekanism** con el cielo despejado. Conectá un **cable universal** a su cara inferior.
2. Llevá el cable a la esquina noreste de la base, detrás del control de colonia. Enchufalo de costado por el **este** para que la ampliación quede libre. La cara norte también acepta energía.
3. En **Control de colonia**, mirá la reserva compartida. El puerto solo admite entrada y deja de aceptar energía cuando la reserva se llena o la base hiberna. Si el consumo de la colonia supera la generación, la reserva va a seguir bajando.

Los paneles de Mekanism usan las condiciones de luz de su propio generador. Para aprovechar que amanece antes hacia el este, usá los puestos de cuatro alas de Orbital. La proyección de la noche cuenta con los puestos registrados. El aporte de un generador externo depende de lo que entregue en cada momento.

En una partida anterior, fabricá un **puerto de energía** en la mesa de trabajo con un revestimiento, un circuito básico y un cable universal básico. Si el control está en el centro de la pared del fondo, adosá la toma al exterior del montante noreste por el este. Si está en la pared oeste del modelo anterior, colocala por fuera de esa pared, dos bloques al oeste del control. Mantené el casco intacto.

### Cuánto aguanta la base

En **Tripulación**, elegí cuántas personas van a pasar la noche adentro. La proyección incluye a quienes ya están en la Luna. Muestra el **mínimo de energía** previsto durante la noche y cuánto oxígeno, filtrado y agua quedaría al amanecer. Hacé la cuenta antes de confiar en una entrega pendiente o en el ahorro automático de emergencia.

| Situación al anochecer | Consumo nocturno | Energía para 40 min | Energía para 14 días de Minecraft |
|---|---:|---:|---:|
| M-01 sola | 80 FE/t | 3,84 MFE | 26,88 MFE |
| Colonia permanente | 120 FE/t | 5,76 MFE | 40,32 MFE |
| Colonia permanente con huerta encendida | 200 FE/t | 9,60 MFE | 67,20 MFE |

Estos valores suponen que no entra energía ni hay otros consumos. La noche predeterminada dura 40 minutos. Con `longNight = true` en la sección `[moon]` de `serverconfig/mekorbital-server.toml` del mundo, dura 4 h 40 min a 20 ticks por segundo. Dormir en la Tierra deja intacto el reloj lunar.

- **M-01 sola y llena** alcanza para 12 min 30 s de consumo normal. Podés alimentar el control con FE y oxígeno gaseoso de Mekanism. Poné filtros en **Entradas y salidas**. Cada uno suma 1.800 segundos de filtrado para una persona o 900 para dos. Para una noche larga, con las reservas iniciales y una persona sin reciclaje, necesitás 4.800 mB adicionales de O₂ y dos filtros de repuesto, además de la energía.
- **Refugio → Reservar** separa del suministro común hasta 240.000 FE, 300 mB de O₂ y 300 segundos de filtro. Volvé al núcleo si aparece la alarma. Con el casco sellado, la reserva llena da 5 minutos para una persona o 2 min 30 s para dos. Revisá el pronóstico después de apartarla.
- En **Reservas → Reposo**, elegí **sin gente** para hibernar al irse de la Luna el último integrante, o **sin conexión** para mantener la colonia activa hasta que se desconecte todo el equipo. La hibernación conserva los suministros y detiene el cultivo.

### Llevar luz desde el este

1. Empezá en el puerto FE de la M-01 o en un **Banco de energía** de tu equipo a 6 bloques o menos del centro del módulo. En el banco de integración, convertí un **Ala** en cuatro **Alas solares**.
2. Tendé **cable universal de Mekanism** hacia el este, donde aumenta X. Más allá del radio de 6 bloques instalá otro banco sobre el último cable, con el puerto inferior de energía habilitado. Adosale un ala solar a cada cara lateral, a la misma altura y a cielo abierto.
3. Hacé clic derecho con la mano vacía sobre un ala. Vas a ver la producción, la espera hasta recibir luz o qué tenés que corregir. En **Noche lunar → Puestos** revisá las coordenadas de cortes y obstrucciones. Cada puesto iluminado aporta **200 FE/t**. La red admite ocho puestos y 4.096 cables.

**Probá esta maniobra en una noche larga.** Una colonia con la huerta encendida y 7,2 MFE al ocaso tiene 30 minutos de autonomía. A 896 bloques al este de la base, fuera de la sombra polar, el puesto recibe luz a los 35 minutos. Si lo llevás 64 bloques más al este, recibe luz a los 17 min 30 s.

También podés dejar el puesto donde está y elegir **Huerta → Al ocaso · 15 min**. Si ya oscureció, usá **Pausar 15 min**. Una pausa nocturna completa ahorra 1,44 MFE. En el ejemplo quedan 240.000 FE cuando empieza a producir el puesto. Compará el O₂ con y sin pausa antes de confirmar. Las lámparas vuelven a encenderse solas si hay energía.

Para reciclar aire, enviá el **Invernadero orbital**. Poné lechos de raíces en el depósito de **Cultivos** y pulsá **Instalar bandeja** una vez por lecho. Con luz, agua y CO₂, tras 3 minutos de crecimiento, cuatro bandejas reciclan hasta 1 mB de O₂ por segundo y ocho, hasta 2. Durante la pausa también se detiene el reciclaje.

### Recibir módulos y suministros

Después de [descargar la primera ampliación](#ampliar-el-campamento), abrí **Control de colonia → Proyectos → Muelle de carga**. Al oeste de M-01 despejá el vano de 5 bloques de ancho sobre el eje X y 5 de alto. Poné en las entradas del control una grúa, un estante de piezas, dos cunas estructurales y las estructuras indicadas para ese terreno. Salí del área de montaje y pulsá **Montar grúa**.

- **Desde la Tierra**, enviá un módulo por vez en Starship. La grúa instala cada palet en 6 segundos por 12.000 FE por encima de la reserva vital. Si falta espacio o la zona está descargada, el palet queda pendiente. Podés **Pausar módulos** sin interrumpir los suministros de la ISS.
- **Desde la ISS**, necesitás el muelle pesado y la grúa lunar. En la primera entrada de la terminal de la ISS poné una caja de shulker con carga o un cubo de energía cargado. En **Proyectos → Muelle de carga**, elegí **Despachar** o **Al ocaso**. La reserva consume 96.000 FE de la ISS y retira el objeto. El vuelo tarda 3 minutos desde la salida. Seguí el envío por su número.
- En M-01, dejá libre **Depósito → Salida**. El cubo alimenta la colonia hasta agotarse o hasta que elijas **Retirar cubo**. Si el depósito se llena, liberá espacio para recibir el objeto antes de pedir otro.

### Encontrar un tubo de lava

En **Proyectos → Mapa térmico**, elegí un sector y pulsá **Relevar · 4 kFE** de día. Repetí de noche en el mismo sector y seleccioná **Contraste**. Las áreas claras cambian menos de temperatura. En la Luna podés medir directamente. Para medir desde la ISS necesitás una cámara térmica en servicio y cobertura.

Elegí un indicio y acercate con el R-01 cargado. Con enlace y el explorador disponible también podés pulsar **Enviar RV-01**. Gasta 20 FE por paso. Si el área de búsqueda es amplia, recorré los alrededores hasta pasar a menos de 25 bloques de la entrada. El equipo recibe las coordenadas al confirmarla. Si aparece **Roca maciza**, probá **Otro eco**. Los sectores generados antes de esta versión pueden carecer del tubo.

Bajo el techo natural de un tubo, de noche el traje consume 24 FE/s frente a los 40 FE/s habituales en el exterior. Conservá oxígeno y filtro para la vuelta.

### La ruta del hielo

1. Enviá el **Garaje** y un **Camión**. Buscá regolito con hielo en depresiones polares bajo Y 64, entre la segunda y la sexta capa de suelo. Prepará una vía de 3 × 3 con piso firme. Colocá **Balizas** a 2–4 bloques del costado del camino, cada 24 pasos y en la mina. El límite entre marcas es de 32 pasos.
2. Estacioná el camión vacío a menos de 16 bloques del garaje. En **Garaje lunar → Proyectos → Ruta del hielo**, pulsá **Grabar ida** y conducí el camión elegido entre 5 y 480 pasos. Las huellas de las ruedas se borran en unos minutos. Guiate por las balizas.
3. Bajate junto a la última baliza y hacé clic derecho con la mano vacía para guardar el recorrido. Volvé a tocarla con el material que querés dejar. Admite una pila de un solo tipo. Si tenés una excavadora libre a menos de 7 bloques, usá **Mayús + clic derecho** con la mano vacía para extraer hasta 8 bloques de regolito expuesto a 2.000 FE por bloque.
4. Conducí el mismo camión de vuelta al punto de partida y bajate. En el garaje elegí **Un viaje** o **Vaciar mina**. Cada vuelta trae hasta ocho objetos. Una ruta de 100 pasos cuesta 15.000 FE por vuelta y el camión debe conservar 10.000 FE de reserva.
5. Consultá la última posición desde el control de M-01 o la terminal de la ISS. Si se corta el paso, repará la vía o reponé la baliza en las coordenadas indicadas. El camión conserva la carga hasta que la zona del garaje esté cargada y haya espacio en la salida.

Para detener una serie después de la descarga actual, pulsá **Último viaje**. Si necesitás cambiar el trazado, esperá a que vuelva el camión, retirale el material a la baliza final con la mano vacía y elegí **Borrar ruta** en el garaje. El equipo comparte una sola ruta.

Llevá el **Regolito con hielo** a la **Planta lunar** del módulo de tratamiento. Con más de 1 MFE en la colonia y soporte vital cubierto, cada bloque se convierte en 250 unidades de agua por 8.000 FE.

### Mejorar la precisión del mapa

**Óptica.** Instalá el **Taller lunar** y apoyá un radiador sobre suelo firme a cielo abierto. Agachate y hacé clic derecho con la mano vacía para vincularlo. Poné cuatro vidrios de impacto en el Control de colonia. En **Proyectos → Óptica**, elegí **Pasivo** por 40.000 FE o **Activo** al sol por 120.000 FE. La fusión tarda 10 segundos. El enfriamiento pasivo necesita 20 segundos de sombra lunar. Retirá la preforma en la salida y llevala al [laboratorio de la ISS](#astillero-y-proyectos-de-la-iss). Después de alinear la lente con L-01, repetí el barrido nocturno.

**Radioastronomía.** Con **Radio lunar** instalada, abrí **Puesto radio → Proyectos → Radioastronomía** para ver la coordenada X de la cara oculta. Montá allí dos **Antenas de a bordo** a cielo abierto, dentro de los 1.600 bloques del sitio lunar. Separalas al menos 16 bloques en horizontal y vinculá cada una como hiciste con el radiador. La resolución mejora a 64 y 192 bloques de separación y cuando ambas están a oscuras.

Esperá a que termine la fusión del vidrio. Pausá las máquinas que estén trabajando a 24 bloques o menos de M-01 o de alguna de las antenas. Pulsá **Grabar · 20 kFE**. Necesitás 30 segundos sin interferencias. L-01 transmite el registro cuando tiene cobertura y mejora la precisión del mapa durante 40 minutos.

## Astillero y proyectos de la ISS

Para tu primera operación, convertí un **Observador cenital** en una **Cámara térmica**. Así podés buscar cuevas lunares desde la ISS sin interrumpir las comunicaciones de tu equipo.

Abrí **Proyectos** arriba a la izquierda en la **Terminal de la ISS** del núcleo. Usá **Entradas y salidas** para cargar las piezas en las entradas de esa misma terminal. La energía de las maniobras sale de la red de la estación. En multijugador, la reserva del muelle y el trabajo en curso se comparten con el equipo de la misión.

### Primera salida al muelle

1. Completá las [siete entregas de la ISS](#falcon-9-y-dragon-para-la-iss). Enviá el **Muelle pesado** y el **Observador cenital** en vuelos separados de Falcon 9. Conservá al menos un repetidor operativo. Un satélite deja de prestar servicio al empezar la aproximación.
2. Llevá en Dragon **2 juegos de Sensores y 1 escáner**, además del traje EVA cargado y el **Cable de anclaje**. Reservá **88 kFE** para la operación con brazo o **72 kFE** para la captura manual, más el consumo habitual de la estación.
3. Entrá en **Proyectos → Astillero** y anotá las coordenadas del sensor. Desde el núcleo, andá al este hasta la esclusa. El muelle está al norte de la esclusa y la grúa sobresale hacia el este. Seguí las [instrucciones para salir al vacío](#salidas-al-vacio-y-deriva).
4. Desde la grúa, contá dos bastidores hacia el oeste. Con **Sensores** en la mano principal, hacé clic derecho en el segundo. Volvé al astillero y pulsá **Probar sensor**. La calibración cuesta **4 kFE** y queda guardada.
5. Con **Anterior** o **Siguiente**, buscá la matrícula del observador. Revisá **Próximo paso** y elegí una maniobra. Podés **Cancelar** sin gastar energía mientras figure **Reserva**.

| Maniobra | Energía | Qué tenés que hacer |
| --- | ---: | --- |
| **Usar brazo** | 48 kFE | El brazo recoge el satélite en la próxima pasada. Podés dejar la consola. |
| **Captura EVA** | 32 kFE | Esperá junto a la grúa. Cuando se habiliten los anclajes, hacé clic derecho con la mano vacía en el primer y el tercer bastidor al oeste de la grúa. Tenés 120 segundos. |

La ventana de cada matrícula dura un minuto y se repite cada 12 minutos. Si no alcanzás a fijar ambos anclajes, el satélite vuelve a prestar servicio y podés reservar otra pasada. En cooperativo, un integrante puede seguir la cuenta desde la terminal mientras otro asegura los bastidores.

### Cambiar el instrumento y soltar el satélite

Cuando veas **Acoplado**, cargá en el depósito los materiales del instrumento que querés instalar. Para la cámara térmica usá el segundo juego de sensores que trajiste.

| Servicio nuevo | Materiales por cambio |
| --- | --- |
| Cámara térmica | 1 juego de Sensores y 1 escáner |
| Repetidor | 2 antenas de a bordo y 1 receptor |
| Observador | 1 catalejo y 2 actuadores |

Elegí el instrumento. El montaje consume **24 kFE** y tarda **20 segundos**. Pulsá **Soltar** y esperá otros **10 segundos** para que se desplieguen los paneles. La salida cuesta **12 kFE**. Comprobá en la primera línea la matrícula, el servicio y el contador de vuelos. **Historial** muestra los servicios de las últimas cuatro salidas del muelle.

Con la cámara en línea y señal, abrí **Proyectos → Mapa térmico**. Pulsá **Relevar** de día y de noche en el mismo sector lunar y elegí **Contraste**. Cada barrido desde la ISS cuesta **4 kFE**. Para interpretar la diferencia, enviar el RV-01 o despachar una caja desde **Muelle de carga**, seguí con [El primer amanecer](#el-primer-amanecer).

**Para repetir un montaje**, el astillero conserva la última plantilla. Si tenés un Robit propio a cuatro bloques o menos, con al menos 2 kJ, la opción **Robit** monta ese instrumento y suelta el satélite automáticamente. Cargá las mismas piezas y reservá **36 kFE** para el montaje y la salida.

**Desde la cúpula**, hacé clic derecho con la **Guía de Mekanism Orbital** en la **Carta orbital** para cambiar de satélite. Agachate y repetí el clic para reservar el brazo. Si acabás de conectar el sensor exterior, el primer clic sin agacharte lo calibra.

### Trabajar desde la Tierra

En **Control de misión → Plan → Ampliar la ISS**, esperá a tener enlace. Ya podés hacer tareas mientras llegan las primeras cargas.

- **Núcleo central.** Llevá un mapa vacío y dejá un hueco libre en el inventario. **Imprimir imagen** te da una foto de la zona de lanzamiento. Cada encuadre nuevo usa 2 kFE y registra solo el terreno cargado. Las copias conservan esa toma.
- **Energía.** Usá **Orientar** para alternar entre el centro y los cuatro puntos cardinales. Cada giro cuesta 200 FE.
- **Reciclaje.** Pulsá **Probar presión** para comprobar el sellado por 400 FE. Si la ISS está descargada, revisá la antigüedad de la última lectura.
- **Antes de enviar un Hábitat**, usá **Elegir muebles** para dejar la distribución estándar o sumar un barril o una mesa de trabajo. La elección se aplica a la próxima entrega.

### Construir un anexo a mano

En una ISS modular completa, abrí **Proyectos → Ampliar la ISS** a bordo. El puerto **A** queda al sur del hábitat oeste. El **B** queda al oeste del laboratorio y requiere haber enviado ese módulo. Las estaciones antiguas sin puertos compatibles conservan su distribución.

1. Cargá **1 ISS · Nodo** y **1 Puerta** en la terminal. Dejá libre la obra y pulsá **Montar bastidor** en el puerto elegido. Cuesta **24 kFE**. Conservá intacta la pared del módulo de origen.
2. Salí en EVA con **60 bloques enteros**. Cerrá los cuatro huecos de 5 × 3, tres en las paredes y uno en el techo. Dejá libre el paso a la compuerta. Si querés un mirador, usá al menos cinco bloques de vidrio en las paredes laterales para habilitar las vistas diagonales de la Tierra.
3. Cerrá la compuerta y ejecutá **Ensayo de humo** por **400 FE**. Si hay una fuga, seguí las coordenadas y el humo durante los primeros 20 segundos. Tapala y repetí hasta obtener **Ensayo estanco**.
4. Con filtro operativo, **400 de O₂** y **600 FE** disponibles, pulsá **Presurizar**. Esperá tres segundos y comprobá que figure **Presurizado** antes de entrar sin el traje.

Para armar un taller, poné una máquina de Orbital de tu equipo sobre la marca del piso. Habilitá la entrada de energía inferior y pulsá **Dar energía**. La toma entrega hasta **200 FE/t** y protege una reserva de **120 kFE**. Para habilitar el trabajo óptico en el anexo, instalá un soporte para pociones en su interior.

### Terminar una lente en microgravedad

Traé una **Preforma de vidrio lunar** desde la [colonia](#el-primer-amanecer). Podés volver a la Tierra en Starship y llevarla en tu inventario a la ISS en Dragon. Necesitás un laboratorio presurizado o el anexo científico.

1. Cargá la preforma en la terminal y elegí **Proyectos → Óptica → Suspender gota**.
2. Ajustá los tres emisores hasta **A = 0, B = 0, C = 0**. La primera vez pulsá **A −** dos veces, **B +** una vez y **C −** una vez. Al completar la lente se guarda la calibración.
3. El enfriamiento tarda **30 segundos** a **100 FE/t**. Necesitás 60 kFE por lote además de la reserva de 120 kFE. Si querés atender un atraque, pulsá **Priorizar muelle** y después **Reanudar**.
4. Pasá la **Lente de microgravedad** de la salida a la entrada de la terminal. Con el repetidor lunar L-01 desplegado y señal, pulsá **Alinear con L-01**. Repetí el barrido térmico para acotar la zona de búsqueda.

### Armar el telescopio por etapas

Elegí **Telescopio** como carga de Falcon 9 en cada vuelo. El primero pone en órbita un satélite independiente. El segundo y el tercero entregan tres sectores de espejo cada uno. El cuarto lleva la ampliación de doce facetas.

1. Tras la segunda entrega, cargá **1 Viga y 2 Radiadores** en la terminal de una ISS modular completa. Con al menos **24 kFE** en la red, elegí **Proyectos → Telescopio → Montar viga**. Se consumen 12 kFE y se reservan otros 12 kFE.
2. Salí con el EVA cargado hacia el hábitat este. Usá las coordenadas del panel y las luces bajo el espejo. Hacé clic derecho con la mano vacía en las rótulas disponibles. Cuando completes las seis, accioná las dos bisagras de los radiadores en la viga. Cada operación cuesta **1 kFE**.
3. Desde la terminal, ajustá **Horizontal** y **Vertical** hasta **0 / 0**. Pulsá **Fijar foco** para alinear el espejo con Vega por **1 kFE**.
4. Elegí **Cambiar zona → Exponer 16 s**. Podés explorar el centro y ocho sectores vecinos de 128 × 128 bloques. El barrido consume 80 FE/t y se pausa si falta energía por encima de la reserva. Con enlace, también podés iniciarlo desde **Control de misión → Plan → Telescopio**.
5. Para distinguir una **Señal doble**, esperá a que termine el barrido. Con la cuarta entrega recibida, accioná de nuevo las seis rótulas en EVA y fijá otra vez el foco. Repetí la toma del mismo sector. Las 18 facetas reducen el margen de búsqueda de **±16 a ±4 bloques**.

El telescopio estima dónde se formaron las menas según el relieve original. Una veta ya extraída puede seguir apareciendo en el informe.

## Alcance de esta versión

La demo es creativa, con hora y clima fijos. Además de las tres rutas de muestreo, el RV-01 puede investigar indicios del mapa térmico. La vista cenital es un mapa de bloques en el chat. La navegación entre dimensiones es automática y Dragon admite alineación asistida al llegar a la ISS. A 20 ticks por segundo, la ida y vuelta tripulada entre la Tierra y la Luna suma **5 minutos y 30 segundos**, incluida la cuenta, sin contar la estadía ni las esperas por obstáculos. Los destinos tripulados son la ISS y la Luna. Marte todavía no está implementado.
