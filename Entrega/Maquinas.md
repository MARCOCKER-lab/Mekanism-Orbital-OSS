# Starship, Super Heavy y Falcon 9 en supervivencia

Mekanism Orbital · 0.1.4

Para armar **Starship** usás tres equipos de Orbital. La **Conformadora de casco** curva el acero, el **Banco de integración** arma los conjuntos y el **Control de lanzamiento** coordina las dos bahías del pórtico. Al principio recuperás Starship. Después del primer alunizaje tripulado podés mejorar la torre para recuperar también Super Heavy.

Para acortar los ciclos de taller, abrí la pestaña **Mejoras** de la máquina. Los tiempos y costos de las tablas siguientes corresponden a máquinas sin mejoras. El panel calcula los valores del próximo ciclo con el multiplicador de tu instalación de Mekanism.

| Qué vas a hacer | Qué necesitás además |
|---|---|
| Fabricar la nave | Laminadora CNC de More Machine, mesa de trabajo, horno e insumos de Mekanism |
| Levantar la instalación | Estampadora CNC, plataforma, red local, pórtico y torre de captura |
| Producir propelentes | Separador electrolítico, Oxidador químico, Reactor de metanación y Condensador giratorio |
| Viajar a la Luna | Starship con Super Heavy, control, escritorio y parabólica con energía, traje EVA cargado, filtro y base móvil M-01 para el primer alunizaje |
| Enviar satélites, el RV-01 o módulos de la ISS | Línea Falcon, Falcon 9 de carga y la carga de cada misión |
| Viajar a la ISS | ISS operativa con seis módulos y alas solares, más Falcon 9 con Dragon |

## 1 · De los lingotes a los paneles

Usá una mesa de trabajo y poné una **carcasa de acero** de Mekanism en el centro de cada receta. El acero, el osmio y el cobre se cuentan en lingotes.

| Equipo | Fila superior | Fila central | Fila inferior |
|---|---|---|---|
| Laminadora CNC | Redstone · circuito básico · redstone | Acero · carcasa · acero | Igual a la superior |
| Estampadora CNC | Redstone · circuito básico · redstone | Pistón · carcasa · pistón | Igual a la superior |
| Conformadora de casco | Acero · circuito avanzado · acero | Pistón · carcasa · pistón | Igual a la superior |
| Banco de integración | Aleación infusionada · mesa de trabajo · aleación infusionada | Circuito básico · carcasa · circuito básico | Aleación infusionada · tolva · aleación infusionada |

En la **Laminadora CNC** poné 2 lingotes de acero por chapa. Usá la **Estampadora CNC** solo para el revestimiento. Con 2 chapas y una carcasa de acero como molde obtenés 1 revestimiento y conservás el molde. El **Torno CNC** convierte 1 lingote de osmio en 2 separadores para el escudo de la ISS. Podés dejarlo para más adelante.

![Conformadora de casco](Pruebas/09-conformadora.png)

**Elegí el frente antes de colocar la máquina.** Las máquinas y los equipos de Orbital admiten cuatro orientaciones. Parate donde querés trabajar y mirá hacia el lugar de instalación. El frente queda hacia vos. Para montar un pasamanos o un anclaje, apuntá al lateral de una pared sólida.

Dejá libre un espacio de **3 × 3 y 2 bloques de alto**. Colocá la conformadora en el centro de la capa inferior. Conectá energía con cable universal. La **entrada de arriba** recibe el primer ingrediente de la tabla y la **de abajo** el segundo. La conformadora empieza sola cuando tiene energía, los materiales y espacio en la salida. También podés descargar una batería en la casilla verde. El botón rojo alterna entre ignorar la señal, trabajar con señal alta y trabajar con señal baja. Si se interrumpe la señal requerida, conserva el progreso.

![Conformadora en funcionamiento](Pruebas/19-conformadora.png)

La pestaña del transportador activa la expulsión automática a un inventario adyacente. En **Configuración lateral**, permití la salida de objetos en la cara que da al inventario. La pestaña del candado restringe el acceso.

Cada operación de la conformadora dura **45 s** sin mejoras a 20 ticks por segundo. El tiempo corresponde al lote completo.

| Entradas de la conformadora | Salida por operación | Potencia | Energía por lote |
|---|---|---|---|
| 3 chapas + 1 aleación infusionada | 1 panel curvo | 120 FE/t | 108.000 FE |
| 1 aleación infusionada + 2 chapas | 2 largueros de acero | 100 FE/t | 90.000 FE |
| 1 lingote de acero + 1 de osmio | 4 aportes de soldadura | 60 FE/t | 54.000 FE |
| 3 lingotes de aluminio + 1 de cobre | 2 piezas «Ligera» | 100 FE/t | 90.000 FE |
| 1 hoja de HDPE + 2 hilos | 4 tejidos | 70 FE/t | 63.000 FE |

## 2 · Armá el bastidor del banco

![Banco de integración](Pruebas/10-banco.png)

Conectá energía al banco. Con el banco solo podés fabricar **7 soportes** con 1 chapa y 1 lingote de acero por soporte. Hacé **2 actuadores** con 2 pistones, 2 aleaciones reforzadas y 1 circuito avanzado. Uní los 2 actuadores con 4 largueros para obtener **1 cuna estructural**.

Pasá los soportes y la cuna a tu inventario. Elegí **Obra → Bastidor → Construir**. El plano ocupa una capa de 3 × 3, con el banco en medio de la fila frontal. Dejá dos filas libres detrás del banco. En este ejemplo te parás al sur y mirás al norte. Si cambiás el frente, gira todo el bastidor.

```text
               Norte ↑
  Soporte    Soporte    Soporte
  Soporte    Cuna       Soporte
  Soporte    Banco      Soporte
               Sur ↓
```

En **Elegir plano** buscá la pieza por nombre o recorré la grilla de íconos. Pulsá **Cargar** y **Confirmar** para pasar los insumos desde tu inventario. También podés colocarlos en las entradas rojas. **Iniciar** comienza el trabajo y **Sacar** retira los productos de la fila azul.

![Vista previa de los insumos del inventario que pasarán al depósito del banco](Pruebas/44-inventario.png)

El origen es tu inventario, incluida la barra rápida. Los cofres cercanos y la armadura equipada quedan intactos. **Confirmar** pasa las cantidades indicadas a las entradas del depósito. **Volver** o Esc cancela. Cuando esté todo, pulsá **Iniciar** y, al finalizar, **Retirar**. Para mover pilas a mano, abrí **Depósito**. Tenés 27 espacios de entrada a la izquierda y 9 de salida a la derecha.

## 3 · Levantá la plataforma

Fabricá un **Control de lanzamiento** en el banco con 1 caja de control y 2 aleaciones reforzadas. Colocalo en la Tierra, con dos capas libres debajo. El eje de la nave queda **7 bloques al norte del puesto inicial**, cualquiera sea la orientación del panel. Reservá espacio desde el eje hasta 13 bloques al oeste, 24 al este, 9 al norte y 9 al sur. Dejá 65 bloques de altura libres para la grúa y cielo abierto sobre el eje de lanzamiento.

Usá **Obra → Construir** para cada grupo. Cada pulsación coloca hasta 32 piezas de tu inventario. Si el panel indica una coordenada, llevá la pieza indicada o despejá el lugar.

Para encontrar un faltante, abrí **Obra → Plano por capas** y cambiá de altura con la rueda o las flechas. Hacé clic en una celda o pulsá **Siguiente**. Elegí **Marcar en el mundo** y cerrá la interfaz. El contorno y las coordenadas duran hasta 60 segundos o hasta que corrijas la pieza. En **Aportar del inventario → Por máquina** podés consultar los lotes pendientes después de descontar lo que tenés en el inventario y el depósito.

| Grupo | Bloques instalados | Piezas que quedan en la obra |
|---|---|---|
| Plataforma | 515 | 258 estructuras, 163 bloques de hormigón gris claro, 81 refractarios, 8 apoyos, 4 balizas y el control ya colocado |
| Red local | 11 | 9 carcasas de acero, 1 Control de misión y 1 parabólica motorizada |
| Pórtico | 417 | 244 estructuras, 154 rieles, 12 estantes de piezas, 2 mesas giratorias, 2 cabezales de soldadura, 1 cuna, 1 escáner y 1 grúa |
| Torre | 538 | 412 estructuras, 116 rieles, 2 brazos de torre, 2 almohadillas, 2 umbilicales, 1 grúa, 1 cuna, 1 revisión y 1 pasarela |

Para la plataforma reuní **244 bloques de hormigón gris claro** de Minecraft (`minecraft:light_gray_concrete`). Reservá 163 para el piso. En la mesa de trabajo, combiná los otros 81 con 81 ladrillos del Nether para fabricar 81 refractarios, uno por operación.

Las cuatro obras de Starship suman **1.481 bloques**, incluido el control inicial. En la mesa de trabajo, 1 revestimiento y 1 larguero dan 1 estructura. Para obtener 4 rieles usá 2 largueros y 1 aleación infusionada.

**Para Falcon 9**, compartís la plataforma y la red local. Reservá espacio hasta **44 bloques al sur del eje** y elegí **Obra → Línea Falcon**. Son **77 piezas** entre 70 rieles, 2 cunas, 2 cabezales de soldadura, 1 erector, 1 adaptador ligero y 1 carro. Verificá el plano con `/mek orbital receta linea`. El pórtico y la torre de captura son para Starship.

| Pieza | Qué hace durante el montaje |
|---|---|
| Apoyos de plataforma | Sostienen la nave en el eje de lanzamiento. Las dos cunas de la línea sostienen los tramos de Falcon en horizontal. |
| Rieles y carro | Las dos vías paralelas de 35 bloques guían el traslado de la segunda etapa y la carga hasta la primera. |
| Cabezales de soldadura | Unen los tramos del casco mientras el cohete sigue acostado. |
| Erector y adaptador ligero | El erector levanta el Falcon ya ensamblado y lo alinea sobre la plataforma. El adaptador centra la base del cohete. |
| Control de lanzamiento | Desde **Taller** iniciás el montaje completo. Desde **Misión** elegís la carga, revisás los depósitos y lanzás. Las piezas de la vía trabajan juntas y se accionan desde este panel. |

**Si actualizás una instalación**, podés retirar las 14 estructuras laterales de la antigua línea Falcon. Los rieles anteriores conservan la orientación de piso y la obra sigue reconociéndolos. Para corregir los tramos verticales del pórtico o la torre, esperá a que la instalación quede en reposo, retiralos y volvé a colocarlos con **Obra → Construir** en el grupo correspondiente. Si colocás un riel a mano, apuntá al piso para una vía horizontal o a la cara lateral de una columna para una guía vertical.

### Conexiones del controlador

![Control de lanzamiento en el borde sur de la plataforma](Pruebas/11-puertos.png)

Conectá el **Control de lanzamiento** directamente. El cable universal suministra energía, las tuberías mecánicas llevan agua y propelentes líquidos, el tubo presurizado lleva oxígeno gaseoso y el transportador logístico mueve objetos. Para una carga manual podés cambiar de tubería entre líquidos.

Si querés varias conexiones simultáneas, podés sustituir bloques de hormigón por **puertos opcionales** en el borde sur. Mirando al norte desde la pista, los tres lugares a la izquierda del control admiten puertos de líquidos, en cualquier orden. A la derecha, desde el control hacia afuera, quedan energía, gas y el antiguo puerto de objetos. Cada puerto comparte los depósitos del controlador. El de objetos figura en partidas anteriores como «Puerto de datos» y sirve para transportadores. En partidas nuevas conectá los objetos directamente al control.

### Configuración lateral

1. Dejá libre el cursor y abrí la pestaña del **engranaje**. En pantallas angostas, el botón aparece dentro de la interfaz. Cada máquina muestra los canales que admite entre **Ítems**, **Líquidos**, **Gases** y **Energía**.
2. Elegí un canal. En la cruz, el centro corresponde al frente y la esquina inferior izquierda a la cara trasera. La tabla muestra el rumbo de cada cara. Pasá el cursor por una cara para identificar el bloque vecino.
3. Con clic izquierdo avanzás al modo siguiente y con clic derecho volvés al anterior. **Mayús + clic izquierdo** aísla el canal en esa cara. **Restablecer** restaura todos los canales de las seis caras.
4. Para automatizar el banco, probá **Ítems** con **Entrada** arriba y **Salida** abajo. Conectá los transportadores y configurá el de abajo para extraer. En **Energía** dejá una entrada lateral para el cable universal.

El controlador admite entrada de líquidos. En el reactor entran H₂ y CO₂, sale metano por un puerto de gas y sale agua por el puerto inferior. Al cambiar un modo, revisá también el sentido de extracción del tubo de Mekanism.

### Sincronización por frecuencia

![Parabólica motorizada de la red local](Pruebas/12-parabola.png)

En el banco, la **parabólica** lleva 9 estructuras, 2 actuadores, 1 caja de control, 12 chapas y 1 receptor. Hacé cada receptor con 1 circuito de élite y 2 lingotes de cobre. Cada frente cerámico lleva 1 hoja de HDPE, 1 chapa y 1 tinte blanco.

Para el **Control de misión** combiná en la mesa 2 frentes cerámicos, 1 vidrio, 2 circuitos de élite, 1 carcasa de acero, 2 lingotes de acero y 1 receptor.

1. En multijugador, formá el equipo de Minecraft antes de colocar las máquinas. Colocá la parabólica en el centro de un pedestal de **3 × 3 carcasas de acero**, con cielo abierto. Conectá un cable universal al costado del pie, justo encima de la carcasa central. Alimentá también el escritorio y el controlador.
2. Abrí **Frecuencia** en la cabecera del controlador o del escritorio. Elegí un número entre **1 y 9999**. Si tenés varias plataformas, elegí uno distinto para cada una.
3. Pulsá **Sincronizar** para vincular el controlador, el escritorio y la parabólica de tu equipo. Si movés el escritorio o la parabólica, mantenelos a **160 bloques o menos del controlador** y volvé a sincronizar con toda la zona cargada.
4. Hacé clic derecho en la parabólica para consultar frecuencia, energía y seguimiento. Durante la cuenta, el vuelo o mientras haya repetidores en órbita, consume **40 FE/t** (800 FE por segundo a 20 TPS). En reposo el seguimiento no consume energía.

![Frecuencia compartida por el controlador, el escritorio y la antena](Pruebas/43-frecuencia.png)

**Respaldo de radio.** El seguimiento usa primero la energía del plato. Cuando hay repetidores activos, el escritorio guarda el excedente por encima de **800 FE** en una reserva de hasta **2.880.000 FE**. Alcanza para una hora de seguimiento a 20 TPS si se agota el plato o te alejás de la instalación. Consultá los segundos restantes con `/mek orbital radio`.

El enlace inalámbrico transporta órdenes y lecturas. La energía, el agua, los gases y las piezas siguen entrando por sus conexiones físicas. Podés retirar el cable de datos de una base anterior. La demo y las plataformas compactas de los comandos ya tienen el enlace preparado.

### Cómo reubicar el Control de lanzamiento

Solo el propietario puede trasladar el controlador en la Tierra. Se conservan el inventario, las cargas y los enlaces. La nave y el eje de lanzamiento quedan en su sitio. El control interno del reactor queda fijo.

1. Esperá a que terminen el montaje, la cuenta, el vuelo o la revisión. Cerrá los paneles abiertos del controlador.
2. Elegí un punto a **6–32 bloques horizontales del eje** y hasta **12 bloques por encima o por debajo** de la pista. Dejá libres la plataforma, el pórtico, la torre y la línea Falcon. Si ya vinculaste el escritorio y la parabólica, mantené ambos cargados y a **160 bloques o menos** del nuevo puesto.
3. Con el **paxel de acero** de Mekanism Tools en la mano principal, hacé **Mayús + clic derecho** en el controlador. Para cancelar, repetí el gesto sobre el mismo bloque.
4. Dentro de los **60 segundos**, repetí el gesto sobre la cara superior de un bloque sólido y seco, sin máquina y con aire encima.
5. Conectá las redes directamente a las caras del controlador trasladado. Los puertos opcionales y las tuberías se quedan en la plataforma. Los puertos requieren el control en su posición original. Podés dejar libre el hueco o cubrirlo con hormigón gris claro. Para regresar el control a su lugar, despejá el hueco antes de repetir el traslado.

**Para despegar desde la Tierra en Starship o Dragon**, iniciá el embarque a pie a 6 bloques o menos del controlador o a 12 bloques o menos del eje. Durante la cuenta la torre te lleva automáticamente hasta la cabina.

## 4 · Manifiesto de Starship

Para el primer vuelo, cargá la columna **Total** en el Control de lanzamiento. Verificá la lista con `/mek orbital receta pesada`. Cada receta produce una unidad salvo donde se indica el rendimiento.

| Pieza | Super Heavy | Starship | Total | Equipo y receta |
|---|---|---|---|---|
| Panel curvo | 24 | 24 | **48** | Conformadora · 3 chapas + 1 aleación infusionada |
| Larguero de acero | 12 | 12 | **24** | Conformadora · 1 aleación infusionada + 2 chapas → 2 |
| Aporte de soldadura | 24 | 24 | **48** | Conformadora · 1 acero + 1 osmio → 4 |
| Junta de sellado | 24 | 24 | **48** | Banco · 1 hoja de HDPE + 1 bola de slime → 4 |
| Mamparo | 3 | 3 | **6** | Bastidor · 4 paneles + 2 largueros + 4 juntas |
| Cuna estructural | 1 | 1 | **2** | Banco · 4 largueros + 2 actuadores |
| Unidad motriz | 33 | 3 | **36** | Bastidor · 1 carcasa + 4 aleaciones reforzadas + 2 lingotes de osmio + 1 circuito avanzado |
| Superficie | 4 | 4 | **8** | Banco · 2 chapas + 1 actuador |
| Arnés | 2 | 2 | **4** | Banco · 4 lingotes de cobre + 2 circuitos básicos + 2 juntas |
| Caja de control | 2 | 2 | **4** | Banco · 1 carcasa + 1 circuito de élite + 2 básicos + 1 vidrio |
| Antena de a bordo | 1 | 1 | **2** | Banco · 2 lingotes de cobre + 1 circuito básico + 1 hoja de HDPE |
| Adaptador | 1 | 0 | **1** | Bastidor · 4 largueros + 4 chapas |
| Bancada | 2 | 1 | **3** | Bastidor · 2 actuadores + 2 aleaciones atómicas + 1 circuito de élite + 1 arnés |
| Actuador | 4 | 4 | **8** | Banco · 2 pistones + 2 aleaciones reforzadas + 1 circuito avanzado → 2 |
| Reserva | 1 | 1 | **2** | Bastidor · 1 mamparo + 2 mantas + 4 juntas + 1 arnés |
| Orejetas | 1 | 1 | **2** | Bastidor · 2 largueros + 2 aleaciones atómicas + 2 juntas |
| Guía | 1 | 1 | **2** | Banco · 1 circuito de control último + 1 caja de control |
| Puerta | 0 | 1 | **1** | Bastidor · 4 chapas + 2 actuadores + 4 juntas |
| Nariz | 0 | 1 | **1** | Bastidor · 4 paneles + 2 largueros |
| Loseta | 0 | 12 | **12** | Horno · 1 preforma |
| Aleación reforzada | 0 | 12 | **12** | Mekanism · directa al pórtico |
| **21 tipos de piezas** | **140** | **134** | **274** | **12 anillos en total** |

Cada anillo se forma en el pórtico con 4 paneles, 2 largueros, 4 aportes y 4 juntas. El manifiesto ya cuenta esos insumos. En el banco hacé cada manta con 2 hojas de HDPE, 2 lanas blancas y 1 lingote de cobre. Cada preforma usa 4 bloques de ladrillos de piedra negra pulida, 2 cuarzos y 1 polvo de obsidiana refinado.

### Si arrancás sin piezas fabricadas

Para las dos etapas, contando los componentes que entran en otras piezas, fabricá **334 chapas, 84 paneles, 58 largueros y 8 mamparos**. Se usan 114 juntas y salen 116 en 29 lotes. Esta lista de compras ya incluye esos insumos y excluye la obra, el taller, el traje, la carga y el combustible. Si recuperaste Starship, usá solo la columna de reposición.

| Familia | Primer montaje de las dos etapas | Reposición de Super Heavy |
|---|---|---|
| Metales y carcasas | 680 lingotes de acero, 84 de osmio, 44 de cobre y 42 carcasas de acero | 330 lingotes de acero, 72 de osmio, 24 de cobre y 36 carcasas de acero |
| Aleaciones | 113 infusionadas, 184 reforzadas y 10 atómicas | 55 infusionadas, 146 reforzadas y 6 atómicas |
| Circuitos de control | 32 básicos, 50 avanzados, 9 de élite y 2 últimos («definitivos» en español de España) | 17 básicos, 40 avanzados, 5 de élite y 1 último |
| Mecanismos y sellado | 28 pistones, 39 hojas de HDPE, 29 bolas de slime, 8 lanas blancas y 6 vidrios | 14 pistones, 19 hojas de HDPE, 14 bolas de slime, 4 lanas blancas y 3 vidrios |
| Protección térmica | 48 bloques de ladrillos de piedra negra pulida, 24 cuarzos y 12 polvos de obsidiana refinados | Ninguna |
| Energía de Orbital con montaje incluido | 39.100.400 FE | 22.222.000 FE |

**Para los motores**, separá de esa compra los siguientes insumos. Elegí una sola fila según lo que vayas a montar. El banco con bastidor tarda 20 s por unidad motriz a 240 FE/t sin mejoras y a 20 ticks por segundo.

| Montaje | Motores | Carcasas de acero | Aleaciones reforzadas | Lingotes de osmio | Circuitos avanzados | Tiempo y energía del banco |
|---|---|---|---|---|---|---|
| Solo Super Heavy | 33 | 33 | 132 | 66 | 33 | 11 min · 3.168.000 FE |
| Super Heavy y Starship | 33 + 3 | 36 | 144 | 72 | 36 | 12 min · 3.456.000 FE |

Los dos motores del kit de retorno de la Torre Mk2 se fabrican aparte. Los totales de energía de la lista de compras incluyen los motores y el pórtico sin mejoras. Sumá por separado el consumo de la CNC, el horno y las máquinas de Mekanism.

En el Control de lanzamiento elegí **Taller → Starship**. Si faltan piezas, usá **Aportar del inventario → Confirmar**. Al pulsar **Iniciar montaje**, el pórtico toma las **274 unidades** del depósito. Necesita **36.000 ticks útiles a 600 FE/t**, o **21.600.000 FE** solo para el montaje. A 20 TPS son 30 minutos. Si falta energía, hay señal de redstone o alguien ocupa el eje de lanzamiento, el trabajo se pausa.

| Minutos | Etapa | Operaciones |
|---|---|---|
| 0–13 | Super Heavy | Base 2 min · 6 anillos 6 min · 33 motores y rejillas 3 min · adaptador 2 min |
| 13–26 | Starship | 6 anillos 6 min · bodega y nariz 3 min · escudo 4 min |
| 26–30 | Conjunto | Apilado 2 min · inspección 2 min |

## 5 · Abastecé la Starship para el viaje a la Luna

El primer viaje tripulado requiere **96.000 mB de metano líquido, 96.000 mB de LOX, 6.000 mB de O₂ gaseoso, 4.000 mB de agua y 60.000 FE** en el controlador. La reserva del traje se carga aparte. Si ya instalaste el kit de retorno de Super Heavy, sumá la reserva de la sección 6.

1. **Separador electrolítico.** Procesá 204.000 mB de agua por tandas para obtener 204.000 mB de H₂ y 102.000 mB de O₂. Reservá 6.000 mB de O₂ gaseoso para la cabina. Para producir el metano usás 192.000 mB de H₂. Guardá los 12.000 mB restantes para el combustible de aviación.
2. **Oxidador químico.** Usá 96 unidades de carbono enriquecido para producir 96.000 mB de CO₂.
3. **Reactor de metanación.** Fabricá el núcleo en el bastidor con 1 carcasa de acero, 2 aleaciones atómicas y 2 circuitos de élite. Colocalo en el centro de la cara frontal y dejá dos bloques de fondo detrás. Desde **Obra → Reactor → Construir** completá el cubo de 3 × 3 × 3 con 8 estructuras, 11 revestimientos, 1 Control de lanzamiento, 3 puertos de gas, 1 de líquidos, 1 de energía y 1 térmico. Conectá energía arriba e inyectá H₂ y CO₂ por dos tubos independientes. Extraé metano por el tercer tubo y agua por abajo. Cada ciclo de 200 ticks a 400 FE/t usa 2.000 mB de H₂ y 1.000 mB de CO₂. En **96 ciclos** obtenés 96.000 mB de metano y 48.000 mB de agua. Reservá 4.000 mB de esa agua para el lanzamiento.
4. **Condensador giratorio.** Licuá por separado los 96.000 mB de metano y los 96.000 mB de O₂ restantes. Llevá los líquidos al controlador por tuberías mecánicas y el O₂ gaseoso por un tubo presurizado.
5. **Banco y bastidor.** Hacé un filtro con 2 sustratos, 1 carbono enriquecido y 1 junta. Antes de desplegar el campamento también necesitás **M-01 · base móvil**. Consultá los materiales con `/mek orbital receta m01` y fabricá la base en el banco con bastidor. El filtro de la misión va aparte del que entra en la receta de M-01.
6. **Control de lanzamiento.** Elegí **Misión → Tierra → Luna → Revisar carga**. Pasá el filtro y, si corresponde, M-01 a las entradas. Volvé al panel y revisá la energía del controlador, los **800 FE** mínimos del escritorio y el seguimiento de la parabólica en **Frecuencia**. Equipate el EVA cargado y pulsá **Volar a la Luna · 30 s**. Los espectadores deben alejarse más de 21 bloques del eje antes del encendido.

**Para llevar el auto biplaza R-01**, fabricá uno en el banco con bastidor. Usá 4 ruedas, 2 largueros, 2 actuadores, 2 asientos, 1 circuito avanzado, 1 antena de a bordo, 1 batería de 100 kFE y 1 arnés. Consultá `/mek orbital receta r01`. Dejalo junto a M-01 en las entradas del controlador antes de partir. Se carga automáticamente si está disponible. El RV-01 de exploración remota viaja por separado en Falcon 9.

A 20 ticks por segundo, contá **30 s** de cuenta y embarque, **90 s** de vuelo y **60 s** de descenso. En la consola al pie de la rampa, elegí **Desplegar M-01** para instalar el campamento. Para regresar, seleccioná **Luna → Tierra** y confirmá con **Volver en Starship**. La vuelta tarda otros **90 s de vuelo y 60 s de llegada**, si la plataforma está disponible.

## 6 · Reutilización y otras misiones

### Regreso de Starship

De la Luna vuelve **solo Starship**. Cuando la nave queda sobre los apoyos, las horquillas sueltan los pernos y se pliegan. Los dos brazos quedan a la vista sobre los rieles de la torre industrial o sobre las columnas telescópicas de la plataforma compacta de `/mek orbital starship`. Con la Torre Mk2 equipada, Super Heavy vuelve por su cuenta mucho antes, mientras Starship sigue rumbo a la Luna.

**Revisión de Starship.** Mantené **100 FE/t** y dejá los repuestos en **Depósito**. En cada serie de cinco regresos, los dos primeros requieren 60 s cada uno y los dos siguientes, 90 s. El quinto tarda 5 min y pide 1 juego de orejetas y 12 losetas. Hay un 25 % de probabilidad de que pida además 1 unidad motriz y 90 s extra.

**Si recuperaste solo Starship**, esperá a que termine la revisión. Prepará la columna **Super Heavy** del manifiesto, **140 piezas con los 33 motores incluidos**, y elegí **Taller → Reponer Super Heavy**. Podés consultar la lista con `/mek orbital receta reposicion_a`. Para pasar las piezas del inventario, usá **Aportar del inventario → Confirmar**. Pulsá **Iniciar montaje** una sola vez.

El pórtico fabrica Super Heavy en **13 minutos**, apila automáticamente la Starship recuperada durante **2 minutos** e inspecciona el conjunto durante **2 minutos** más. Son **17 minutos a 600 FE/t** (12.240.000 FE). El acople ya está incluido en la reposición. Cuando termine, cargá los líquidos y la nueva misión.

**Cómo instalar la Torre Mk2**

1. Completá un alunizaje tripulado con tu equipo. Un envío automático no desbloquea la mejora. De vuelta en la Tierra, esperá a que terminen el vuelo y la revisión. Necesitás la torre y el pórtico completos de una instalación industrial.
2. En **Depósito** del controlador, poné 4 actuadores, 2 almohadillas, 1 escáner, 2 arneses y 1 bancada. Abrí **Obra → Torre Mk2 → Mejorar a Torre Mk2**. Verificá la lista con `/mek orbital receta torre_mk2`.
3. Fabricá el **Kit de retorno de Super Heavy** en el banco con bastidor con 4 superficies, 2 unidades motrices, 1 guía, 1 reserva y 2 arneses. Lleva 48 s a 240 FE/t sin mejoras. Consultá `/mek orbital receta kit_retorno`.
4. Poné el kit en las entradas del controlador. En la misma fila de **Obra → Torre Mk2**, pulsá **Instalar kit de retorno**. El indicador debe quedar en **2/2**. Si ya perdiste el propulsor del primer viaje, todavía tenés que reponerlo. La mejora se aplica a los siguientes vuelos.

**Reserva para la captura.** Con la configuración inicial, la recuperación agrega **15 %** al metano y al LOX de cada vuelo de Starship. Para una misión tripulada son 96.000 + 14.400 = **110.400 mB de cada líquido**. Los 6.000 mB de oxígeno gaseoso y los 4.000 mB de agua se mantienen. Para prepararlo por lotes enteros, separá 234.000 mB de agua, fabricá 111.000 mB de CO₂ y hacé 111 ciclos de metanación. Después de separar el O₂ respirable y licuar el resto, sobran 600 mB de cada propelente.

Reservá **60.000 FE para despegar y otros 60.000 FE para la captura** en el controlador. Son 120.000 FE si no reponés energía entre ambas maniobras. El escritorio y la parabólica necesitan alimentación propia. En **Obra → Torre Mk2**, revisá la frecuencia, la matrícula del propulsor y su historial.

**Durante el vuelo**, a los 57 s del encendido se separan las etapas, a los 66 s empieza el descenso de Super Heavy y a los 86 s los brazos intentan la captura. Conservá la frecuencia sincronizada, el cielo libre sobre la parabólica y la plataforma intacta. Mantené a todos a más de **21 bloques del eje** hasta que termine la maniobra. Si falla la captura, perdés el propulsor y el kit. La mejora de la torre queda instalada. Corregí el motivo indicado, reponé Super Heavy e instalá otro kit.

**Si recuperaste ambas etapas**, al volver Starship se agrega una revisión automática de Super Heavy de **60 s a 100 FE/t** (120.000 FE). Cuando termine el mantenimiento, elegí **Taller → Reapilar etapas**. El controlador muestra las piezas de esa matrícula. Consultá los costos del mundo con `/mek orbital receta reapilar`.

| Ciclo de Super Heavy | Piezas para reapilar con los valores iniciales | Montaje y energía |
|---|---|---|
| Normal | 6 losetas, 5 juntas de sellado y 4 aportes de soldadura. Total de 15 piezas. | 4 min a 600 FE/t · 2.880.000 FE |
| Cada 5 capturas | Sumá 1 unidad motriz y 2 superficies al lote que corresponda. En la quinta, son 18 piezas. | Mismo tiempo y potencia del lote |
| Cada 10 capturas | En lugar del lote normal usá 12 losetas, 12 juntas, 12 aportes, 6 paneles, 2 arneses, 1 caja de control y 2 juegos de orejetas. Son 47 piezas más los 3 repuestos de la décima captura. | 8 min a 600 FE/t · 5.760.000 FE |

El reacondicionamiento reinicia el desgaste y conserva la matrícula y el contador de vuelos. Reapilar las dos etapas con el lote normal de 15 piezas ahorra **125 piezas y 13 minutos** de montaje frente a fabricar un propulsor nuevo. Los tiempos de revisión van aparte.

**Configuración por mundo.** Abrí el mundo una vez. Después cerralo o detené el servidor y editá `serverconfig/mekorbital-server.toml` dentro de la carpeta del mundo. Cambiá las claves en sus secciones existentes y volvé a abrirlo. Los montajes ya pagados conservan su costo y duración.

| Sección | Valores iniciales |
|---|---|
| `[superHeavy]` · combustible y captura | `fuelPercent = 15` (de 0 a 33), `clearance = 21`, `captureFE = 60000` |
| `[superHeavy]` · tiempos en segundos y potencia en FE/t | `reviewSeconds = 60`, `reviewFE = 100`, `repairSeconds = 240`, `overhaulSeconds = 480`, `repairFE = 600` |
| `[superHeavy]` · desgaste | `life = 10`, `sparesEvery = 5`, `sparesMotors = 1`, `sparesFins = 2` |
| `[superHeavy.repairParts]` | `loseta = 6`, `sello = 5`, `aporte = 4` |
| `[superHeavy.overhaulParts]` | `loseta = 12`, `sello = 12`, `aporte = 12`, `panel = 6`, `arnes = 2`, `caja = 1`, `orejetas = 2` |
| `[moon]` | `longNight = false` da 40 min de noche. Con `true` dura 4 h 40 min a 20 TPS. El día dura lo mismo que la noche. |

### Carga de superficie con Starship

Al desplegar M-01 se habilitan las entregas automáticas. En **Misión** elegí la ampliación, poné **1 unidad y 1 palet** en las entradas y pulsá **Lanzar**. Alejate más de 21 bloques del eje. Cada vuelo exige 4.000 mB de agua y 60.000 FE, además de los líquidos de la tabla. Con la recuperación activada, reservá otros 60.000 FE para la captura.

| Ampliación | Metano y LOX por separado, sin retorno del propulsor | Cada líquido con la reserva del 15 % |
|---|---|---|
| Red lunar, Nodo lunar, Garaje, Excavadora o Camión | 26.000 mB | 29.900 mB |
| Demás cargas de superficie | 25.000 mB | 28.750 mB |

La nave vuelve sola. Para la primera entrega, hacé el siguiente viaje **tripulado** y elegí **Descargar carga** al aterrizar. Después podés montar la grúa en **Control de colonia → Proyectos → Muelle de carga** para automatizar la recepción. La bodega manual admite una entrega pendiente.

### Falcon 9 de carga y Dragon

El Falcon 9 usa **combustible de aviación**. En el infusor químico combiná cantidades iguales de etileno e hidrógeno. En el condensador giratorio, cada mB de precursor produce 1 mB de combustible líquido. Los vuelos de carga requieren **12.000 mB de combustible y 12.000 mB de LOX**. Los de Dragon usan **10.000 mB de cada líquido y 6.000 mB de O₂ gaseoso**. En ambos casos sumá **4.000 mB de agua y 60.000 FE**.

| En Taller | Cuándo elegirlo | Montaje a 300 FE/t |
|---|---|---|
| Falcon 9 · carga | Primer vuelo de carga. Consultá `/mek orbital receta falcon_carga`. | 8 min |
| Revuelo de carga | Con la primera etapa recuperada, prepará la segunda etapa y la cofia. | 6 min |
| Falcon 9 · Dragon | Tras completar las siete entregas básicas de la ISS, si armás el cohete completo. | 16 min |
| Integrar Dragon | Si recuperaste la primera etapa y vas a montar una cápsula nueva. | 12 min |
| Revuelo de Dragon | Con la primera etapa revisada y la cápsula recuperada, aportá 1 segunda etapa, 1 tronco nuevo y 2 filtros. | 7 min |

Para el **primer repetidor**, fabricá el satélite de comunicaciones en el bastidor con 1 bus, 2 antenas de a bordo, 1 circuito de élite y 1 batería de 120 kFE. El bus es el cuerpo del satélite. Usa 1 caja de control, 2 largueros, 1 arnés, 1 batería de 100 kFE, 2 paneles solares de Generators, 1 antena de a bordo y 1 actuador.

Al terminar el montaje del Falcon, elegí **Misión → Repetidor → Revisar carga**, depositá el satélite y lanzá. Para el **RV-01**, necesitás un repetidor operativo y cobertura. Fabricá el rover y el descensor por separado en el banco con bastidor. Elegí **Enviar RV-01** y cargá ambos en el controlador. Para recargar el rover en la Luna, conectá energía a la baliza del explorador y usá Mayús + clic derecho con la mano vacía. El alcance es de 32 m y la batería del rover admite 100.000 FE.

Para la ISS, elegí una carga por vuelo de Falcon 9. Reciclaje requiere además **12.000 mB de O₂ gaseoso**. Al preparar la misión tripulada, agregá 1 filtro si quedan menos de 1.800 s de filtrado en la ISS. Ese filtro es adicional a los del montaje.

**Para recuperar Dragon**, elegí **Regresar en Dragon → Volver a Tierra** en la terminal del núcleo y subí con clic derecho en la escotilla circular del norte. Al terminar el descenso, el equipo recupera la cápsula automáticamente. Queda a la vista en la Tierra y podés consultar su estado con clic derecho. Al iniciar **Taller → Revuelo de Dragon**, la línea retira la cápsula del lugar de llegada y la incorpora al montaje. Si cancelás la cuenta de lanzamiento, sigue montada.

Si la ISS tiene una viga transversal, antes de ampliar las alas solares revisá los dos apoyos sobre el techo del núcleo y las uniones de chasis en los extremos de la viga. Si se detiene la instalación, buscá las coordenadas del aviso y reponé el soporte faltante o despejá el obstáculo.

## 7 · Dormitorios y equipo de la ISS

Para completar la estación básica fabricá dos hábitats y mandalos en vuelos separados. Los dos suman **ocho plazas** y agregan **40 FE/t** a la demanda de la estación, 20 FE/t por módulo. Los dormitorios construidos en versiones anteriores conservan su distribución.

1. En el banco, combiná **4 tejidos, 2 bloques de lana blanca, 2 largueros y 1 ventilador** por cada **Litera de pared**. Cada cama ocupa dos bloques al desplegarse.
2. En el banco con bastidor, elegí **ISS · Hábitat**. Por módulo necesitás **1 casco orbital, 4 literas, 2 armarios, 1 ventana y 1 ventilador**. El módulo trae un anclaje interior y paneles de luz blancos de Mekanism Additions en el techo.

Para equipar una estación anterior, elegí **Anclaje de pared** o **Pasamanos orbital** en el banco. Cada receta usa **2 lingotes de acero y 1 aleación infusionada** y entrega 4 unidades del modelo elegido. Colocalas sobre el lateral de un bloque sólido.

| Dónde | Qué usar | Cómo funciona |
|---|---|---|
| Dentro de la ISS | Anclaje de pared | Hacé clic derecho en el aro para asegurarte contra la succión de una fuga. Podés recorrer toda la sala. El anclaje se suelta al pulsar Mayús, volver a hacer clic o salir del módulo. |
| Fuera de la ISS | Pasamanos orbital | Hacé clic derecho para agarrarte, pulsá Espacio para impulsarte o Mayús para soltar la barra. |
| Fuera de la ISS | Cable de anclaje | Fabricá uno en la mesa de trabajo con 1 lingote de acero, 1 aleación infusionada, 3 hilos y 1 actuador. Con el traje EVA completo y el cable en el inventario, al agarrarte a una barra quedás conectado a ella hasta **12 m**. Otro clic en esa barra o entrar a la estación desconecta el cable. |

## 8 · Materiales para la colonia

Seguí la [secuencia de vuelos de la guía](LEEME.md). Antes del primer viaje tripulado separá **4 cuadernas extra** en tu inventario. Las que usaste para fabricar M-01 ya forman parte del vehículo.

| Equipo | Receta | Cuánto preparar |
|---|---|---|
| Cámara de reacción presurizada de Mekanism | 4 bolas de arcilla + 100 mB de agua + 100 mB de H₂ → 2 alúminas | 6 ciclos para las 4 cuadernas |
| Horno y conformadora | 1 alúmina → 1 aluminio. En la conformadora, 3 de aluminio + 1 de cobre → 2 piezas «Ligera» | 12 de aluminio y 4 lingotes de cobre para 8 piezas |
| Banco de integración | 2 largueros + 2 piezas «Ligera» + 1 aleación reforzada → 1 cuaderna | 4 cuadernas |
| Compactador de M-01 | 4 regolitos lunares → 1 placa. Después, 4 placas + 1 cuaderna → 1 cimiento | 64 regolitos para 16 placas y 4 cimientos. El análisis usa otro regolito, 1 brecha de impacto y 1 megarregolito |
| Banco con bastidor | 2 cunas + 4 largueros + 2 actuadores + 1 arnés → 1 palet | 1 por ampliación de superficie enviada sin piloto |

**Primero mandá la Red lunar.** La reserva de M-01 llega a 1,2 MFE y el ensayo exige 7,2 MFE. La red lleva 1 bastidor lunar, 4 alas, 10 bancos de doce baterías y 16 cables universales básicos. Cada banco lleva 12 baterías de 100 kFE y 2 arneses. Para las 120 baterías hacé 600 celdas, cada una con 1 tablet de energía, 1 chapa y 1 junta.

En el siguiente descenso llevá el **Nodo lunar**. En el bastidor combiná 1 módulo, 4 acoples, 1 batería de 100 kFE, 2 literas, 1 ventilador, 2 tanques químicos avanzados, 2 filtros, 1 radiador y 2 puertas. Para certificar la colonia necesitás el nodo instalado, el ensayo aprobado y señal terrestre.

**Cómo aprovechar las menas de impacto**

Buscá en la ladera interior de cráteres medianos y grandes, en terreno lunar nuevo. Las vetas son escasas y algunos cráteres están vacíos. La tabla indica lo que entrega cada bloque al picarlo sin encantamientos.

| Mena lunar | Pico mínimo | Material por bloque | Uso en el taller |
|---|---|---|---|
| Cobre | Piedra | 2–5 de cobre en bruto | En la conformadora, 1 lingote de cobre y 3 de aluminio dan 2 piezas «Ligera» para las cuadernas. |
| Estaño | Piedra | 1 de estaño en bruto | En el infusor metalúrgico de Mekanism, usá 1 polvo de estaño como infusión y 3 lingotes de cobre como entrada para obtener 4 lingotes de bronce. |
| Oro | Hierro | 1 de oro en bruto | Reservá 1 lingote para convertir el traje de cabina en traje EVA en el banco con bastidor. |

Fundí el metal en bruto en un horno o alto horno. Si usaste **Toque de seda**, cada bloque de estas tres menas da **2 polvos** del metal en la cámara de enriquecimiento de Mekanism. Para el cobre suele convenir extraer el metal en bruto, sobre todo con **Fortuna**.

Más cerca del centro podés encontrar vetas profundas. La **ilmenita** da hierro, la **bauxita** da alúmina para fabricar aluminio y la **mena lunar de osmio** da osmio en bruto. La excavadora de la colonia recoge regolito y regolito con hielo. Llevá un pico para extraer las menas.
