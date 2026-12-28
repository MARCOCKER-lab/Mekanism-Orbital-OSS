# Presupuestos por misión

[Plan](README.md) · [Recetas](01-Recetas.md) · [Datos de cálculo](modelo/presupuestos.json)

Cada fila se calcula por separado desde el almacén de piezas nativas. Se redondea una sola vez por receta dentro de cada pedido. El desglose inferior incluye materiales, sobrantes, fluidos y operaciones nativas. Los subtotales y sus componentes se solapan.

**Lectura.** FE y tiempo suman trabajo de máquinas de Orbital en serie, incluido el montaje cuando figura en el pedido. En paralelo baja el tiempo de pared. Quedan fuera la red y máquinas de Mekanism, carga inicial de baterías, llenado de gas respirable, operación continua, esperas, cableado del terreno y abastecimiento. La metanación se cuantifica aparte a 80.000 FE por lote. Los depósitos y baterías fabricados salen vacíos.

Una fila de carga independiente presupone un lanzador disponible, con ambas recuperaciones. Solo se imputan carga y lotes de vuelo desde Tierra. Para repetir con las mismas etapas, sumá revisiones y reapilado. La columna de acero cuenta lingotes directos, sin desarmar carcasas ni máquinas compradas. La marcha ISS ↔ Luna usa lo entregado en órbita.

| Pedido | Bodega | Acero | Trabajo (ticks) | FE de taller | Lotes pesados | Lotes Falcon |
|---|---:|---:|---:|---:|---:|---:|
| Taller básico | — | 41 | 3.020 | 273.600 | 0 | 0 |
| Línea ligera y plataforma común | — | 2.346 | 263.390 | 23.151.600 | 0 | 0 |
| Ampliación pesada recuperable | — | 4.628 | 610.450 | 55.066.400 | 0 | 0 |
| Infraestructura terrestre completa | — | 7.007 | 875.640 | 78.376.000 | 0 | 0 |
| Doce anillos | — | 348 | 74.160 | 7.622.400 | 0 | 0 |
| Pesada nueva desechable | — | 616 | 175.900 | 38.306.000 | 0 | 0 |
| Pesada nueva recuperable | — | 680 | 194.000 | 40.436.400 | 0 | 0 |
| Primer despegue con radio y vehículo nuevo | 2 | 708 | 198.520 | 40.877.400 | 23 | 0 |
| Segundo despegue con otra radio | 2 | 28 | 11.800 | 3.564.200 | 23 | 0 |
| Solo vuelve A, rehacer B | — | 350 | 96.780 | 20.566.400 | 0 | 0 |
| Solo vuelve B, rehacer A | — | 330 | 104.420 | 22.990.000 | 0 | 0 |
| Quinto regreso de ambas sin motor | — | 8 | 15.640 | 1.538.400 | 0 | 0 |
| Quinto regreso de ambas con un cambio | — | 8 | 17.840 | 1.814.400 | 0 | 0 |
| Quinto regreso de ambas con dos cambios | — | 8 | 20.040 | 2.090.400 | 0 | 0 |
| Quinto del propulsor Falcon | — | 16 | 10.800 | 1.078.400 | 0 | 0 |
| RV-01 solo | — | 19 | 12.540 | 1.270.800 | 0 | 0 |
| Baliza y descenso | — | 20 | 8.300 | 971.200 | 0 | 0 |
| Falcon de reconocimiento nuevo por destino | — | 266 | 81.880 | 10.847.200 | 0 | 12 |
| Falcon con Dragon y dos trajes de cabina | — | 327 | 96.060 | 13.944.800 | 0 | 10 |
| Segundo viaje con Dragon y trajes conservados | — | 101 | 35.920 | 5.486.000 | 0 | 10 |
| Dos trajes EVA y sus accesorios | — | 14 | 5.360 | 479.200 | 0 | 0 |
| Radio | 2 | 28 | 4.600 | 444.200 | 23 | 0 |
| Telescopio | 4 | 16 | 3.740 | 392.800 | 23 | 0 |
| Espía | 3 | 16 | 3.600 | 396.400 | 23 | 0 |
| Pulso ficticio | 6 | 36 | 5.400 | 537.600 | 24 | 0 |
| 02 · Núcleo | 12 | 148 | 53.460 | 5.285.200 | 25 | 0 |
| 03 · Nodo frontal | 10 | 44 | 51.800 | 5.339.400 | 25 | 0 |
| 04 · Potencia | 12 | 152 | 58.500 | 6.049.000 | 25 | 0 |
| 05 · Reciclaje | 14 | 24 | 34.440 | 3.535.000 | 26 | 0 |
| 06 · Hábitat H-01 | 12 | 36 | 40.480 | 4.032.000 | 25 | 0 |
| 07 · Hábitat H-02 | 12 | 36 | 40.480 | 4.032.000 | 25 | 0 |
| 08 · Esclusa y refugio | 16 | 56 | 42.260 | 4.228.200 | 26 | 0 |
| 10 · Nodo de servicio | 10 | 44 | 51.800 | 5.339.400 | 25 | 0 |
| 11 · Radio | 12 | 52 | 38.810 | 3.884.600 | 25 | 0 |
| 12 · Potencia extra | 12 | 152 | 58.500 | 6.049.000 | 25 | 0 |
| 13 · Laboratorio | 14 | 38 | 38.420 | 3.903.600 | 26 | 0 |
| 14 · Cúpula | 10 | 24 | 39.380 | 3.967.800 | 25 | 0 |
| 15 · Muelle lunar | 16 | 68 | 27.720 | 2.987.800 | 26 | 0 |
| ISS ampliada y muelle · 13 vuelos | — | 874 | 574.010 | 58.443.400 | 329 | 0 |
| Tanque externo vacío | 16 | 148 | 45.460 | 6.771.600 | 26 | 0 |
| Cápsula y plataforma exterior | 16 | 72 | 30.620 | 4.115.200 | 26 | 0 |
| Primera carga de superficie | 16 | 209 | 78.010 | 7.731.400 | 26 | 0 |
| Primera salida sin auto · espacio libre para suministros | 14 | 195 | 67.810 | 6.788.800 | 26 | 0 |
| Bastidor cisterna reutilizable | — | 8 | 4.200 | 537.200 | 0 | 0 |
| Seis viajes de abastecimiento · equipo disponible | — | 8 | 57.120 | 20.059.200 | 252 | 0 |
| L-01 | — | 28 | 5.280 | 526.600 | 0 | 0 |
| M-01 | — | 163 | 60.690 | 6.128.200 | 0 | 0 |
| Auto R-01 | — | 18 | 10.300 | 950.600 | 0 | 0 |
| Cimientos en superficie | — | 16 | 9.920 | 966.400 | 0 | 0 |
| Ocho lechos de cultivo en superficie | — | 0 | 680 | 35.200 | 0 | 0 |
| Red eléctrica | 16 | 1.248 | 165.140 | 14.423.600 | 26 | 0 |
| Nodo permanente | 16 | 132 | 95.040 | 9.701.800 | 26 | 0 |
| Invernadero | 12 | 112 | 70.020 | 7.059.600 | 25 | 0 |
| Módulo de radio | 12 | 98 | 65.720 | 6.717.600 | 25 | 0 |
| Garaje por tramo | 16 | 76 | 32.500 | 3.387.800 | 26 | 0 |
| Tractor | 12 | 56 | 24.760 | 2.467.400 | 25 | 0 |
| Excavadora | 16 | 68 | 31.100 | 3.454.600 | 26 | 0 |
| Camión | 16 | 96 | 32.660 | 3.421.800 | 26 | 0 |
| Prospector | 12 | 42 | 19.920 | 2.066.200 | 25 | 0 |
| Planta de tratamiento | 12 | 84 | 30.220 | 3.141.800 | 25 | 0 |
| Taller de campaña | 14 | 84 | 65.340 | 6.726.000 | 26 | 0 |
| Hábitat adicional | 12 | 92 | 69.840 | 7.094.200 | 25 | 0 |
| Laboratorio lunar | 14 | 90 | 66.930 | 6.876.400 | 26 | 0 |
| Remolque y cuatro cuadernas para cimientos | 4 | 46 | 21.160 | 2.070.400 | 23 | 0 |

## Cómo combinar presupuestos

El vuelo 1 del plan de estación pone en servicio el repetidor. Los siete envíos 2 a 8 habilitan la visita. El 9 lleva a la tripulación en Dragon. Los seis cargamentos 10 a 15 amplían la estación. Los trece viajes de módulos consumen 329 lotes, aparte del repetidor y Dragon. El reconocimiento corre en paralelo con su propio Falcon. El ejemplo de segundo lanzamiento con otra radio es una comparación económica independiente.

La campaña de seis cisternas arranca con etapas listas y cero ciclos. Incluye las revisiones de los regresos 1 a 5, dos almohadillas tras diez capturas y seis apilados. El sexto regreso queda pendiente para el vuelo siguiente. Se presupuestan cero motores sorteados. Por cada resultado positivo sumá una orden cambio. El bastidor de cisterna vuelve vacío y se cobra una sola vez.

La primera carga lunar incluye siete filtros extra, además del instalado en M-01. Los envíos posteriores incluyen una nueva plataforma separable. Cada expedición normal tras la primera repone 84 lotes en cinco entregas de 16 y una de 4. Los vuelos de carga, tripulación y cisternas se cuentan por separado.

## Desglose por pedido

### Taller básico

- Pedido de taller · 1 taller
- Retirar · 41 acero · 3 avanzado · 4 basico · 2 carcasa · 2 cobre · 2 hdpe · 2 hilo · 6 infundida · 1 mesa_de_trabajo · 5 piston · 2 reforzada · 1 tolva
- Guardar sobrantes · 1 chapa
- Operaciones con coste energético nativo · 0

### Línea ligera y plataforma común

- Pedido de taller · 32 bus_datos · 1 colector · 1 escritorio · 1 linea_ligera · 1 parabolica · 1 plataforma · 1 revision
- Retirar · 2.346 acero · 2 atomica · 19 avanzado · 28 basico · 2 blanco · 2 cable · 6 carcasa · 22 cobre · 1 comparador · 9 elite · 7 hdpe · 189 infundida · 81 ladrillo_nether · 4 lampara · 4 lana · 2 osmio · 34 piston · 8 redstone · 52 reforzada · 1 slime · 2 tanque_fluido · 2 tubo_gas · 5 tubo_liquido · 6 vidrio
- Guardar sobrantes · 1 larguero · 2 riel
- Operaciones con coste energético nativo · 0

### Ampliación pesada recuperable

- Pedido de taller · 1 captura · 1 portico · 1 reactor · 1 torre
- Retirar · 4.628 acero · 9 atomica · 28 avanzado · 26 basico · 2 cable · 6 carcasa · 12 cobre · 1 comparador · 1 conductor · 8 elite · 11 hdpe · 509 infundida · 8 lana · 7 osmio · 42 piston · 56 reforzada · 3 slime · 5 tableta · 12 transportador · 5 tubo_gas · 3 tubo_liquido · 6 vidrio
- Guardar sobrantes · 1 chapa · 2 riel · 3 sello
- Operaciones con coste energético nativo · 0

### Infraestructura terrestre completa

- Pedido de taller · 32 bus_datos · 1 captura · 1 colector · 1 escritorio · 1 linea_ligera · 1 parabolica · 1 plataforma · 1 portico · 1 reactor · 1 revision · 1 taller · 1 torre
- Retirar · 7.007 acero · 11 atomica · 50 avanzado · 58 basico · 2 blanco · 4 cable · 14 carcasa · 36 cobre · 2 comparador · 1 conductor · 17 elite · 20 hdpe · 2 hilo · 702 infundida · 81 ladrillo_nether · 4 lampara · 12 lana · 1 mesa_de_trabajo · 9 osmio · 81 piston · 8 redstone · 110 reforzada · 4 slime · 5 tableta · 2 tanque_fluido · 1 tolva · 12 transportador · 7 tubo_gas · 8 tubo_liquido · 12 vidrio
- Guardar sobrantes · 1 larguero · 3 sello
- Operaciones con coste energético nativo · 0

### Doce anillos

- Pedido de taller · 12 anillo
- Retirar · 348 acero · 12 hdpe · 60 infundida · 12 osmio · 12 slime
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 0

### Pesada nueva desechable

- Pedido de taller · 1 desechable
- Retirar · 616 acero · 43 avanzado · 14 basico · 38 carcasa · 32 cobre · 2 elite · 47 hdpe · 101 infundida · 24 lana · 84 osmio · 14 piston · 158 reforzada · 21 slime · 2 vidrio
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 0

### Pesada nueva recuperable

- Pedido de taller · 1 pesada
- Retirar · 680 acero · 10 atomica · 50 avanzado · 32 basico · 42 carcasa · 44 cobre · 24 cuarzo · 2 definitivo · 9 elite · 39 hdpe · 113 infundida · 48 ladrillo_negro · 8 lana · 84 osmio · 28 piston · 12 polvo_obsidiana · 184 reforzada · 29 slime · 6 vidrio
- Guardar sobrantes · 2 sello
- Operaciones con coste energético nativo · 12

### Primer despegue con radio y vehículo nuevo

- Pedido de taller · 1 pesada · 1 repetidor
- Retirar · 708 acero · 10 atomica · 51 avanzado · 39 basico · 43 carcasa · 54 cobre · 24 cuarzo · 2 definitivo · 11 elite · 45 hdpe · 114 infundida · 48 ladrillo_negro · 8 lana · 84 osmio · 30 piston · 12 polvo_obsidiana · 186 reforzada · 32 slime · 2 solar · 11 tableta · 7 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 1 sello
- Operaciones con coste energético nativo · 12
- Abastecimiento · 46.000 mB de agua bruta para propelentes, 11.500 mB de retorno, 23 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 1.840.000 FE.

### Segundo despegue con otra radio

- Pedido de taller · 1 reapilar · 1 repetidor · 2 rev_corta
- Retirar · 28 acero · 1 avanzado · 7 basico · 1 carcasa · 10 cobre · 2 elite · 7 hdpe · 1 infundida · 2 piston · 2 reforzada · 4 slime · 2 solar · 11 tableta · 1 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 0
- Abastecimiento · 46.000 mB de agua bruta para propelentes, 11.500 mB de retorno, 23 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 1.840.000 FE.

### Solo vuelve A, rehacer B

- Pedido de taller · 1 reposicion_b · 1 rev_corta
- Retirar · 350 acero · 4 atomica · 10 avanzado · 15 basico · 6 carcasa · 20 cobre · 24 cuarzo · 1 definitivo · 4 elite · 20 hdpe · 58 infundida · 48 ladrillo_negro · 4 lana · 12 osmio · 14 piston · 12 polvo_obsidiana · 38 reforzada · 15 slime · 3 vidrio
- Guardar sobrantes · 2 sello
- Operaciones con coste energético nativo · 12

### Solo vuelve B, rehacer A

- Pedido de taller · 1 reposicion_a · 1 rev_corta
- Retirar · 330 acero · 6 atomica · 40 avanzado · 17 basico · 36 carcasa · 24 cobre · 1 definitivo · 5 elite · 19 hdpe · 55 infundida · 4 lana · 72 osmio · 14 piston · 146 reforzada · 14 slime · 3 vidrio
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 0

### Quinto regreso de ambas sin motor

- Pedido de taller · 1 quinta_a · 1 quinta_b
- Retirar · 8 acero · 4 atomica · 24 cuarzo · 1 hdpe · 2 infundida · 48 ladrillo_negro · 12 polvo_obsidiana · 1 slime
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 12

### Quinto regreso de ambas con un cambio

- Pedido de taller · 1 cambio · 1 quinta_a · 1 quinta_b
- Retirar · 8 acero · 4 atomica · 1 avanzado · 1 carcasa · 24 cuarzo · 1 hdpe · 2 infundida · 48 ladrillo_negro · 2 osmio · 12 polvo_obsidiana · 4 reforzada · 1 slime
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 12

### Quinto regreso de ambas con dos cambios

- Pedido de taller · 2 cambio · 1 quinta_a · 1 quinta_b
- Retirar · 8 acero · 4 atomica · 2 avanzado · 2 carcasa · 24 cuarzo · 1 hdpe · 2 infundida · 48 ladrillo_negro · 4 osmio · 12 polvo_obsidiana · 8 reforzada · 1 slime
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 12

### Quinto del propulsor Falcon

- Pedido de taller · 1 quinta_f
- Retirar · 16 acero · 2 avanzado · 4 infundida · 4 piston · 4 reforzada
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 0

### RV-01 solo

- Pedido de taller · 1 rv01
- Retirar · 19 acero · 600 agua_mb · 24 arcilla · 3 avanzado · 3 basico · 1 carcasa · 1 catalejo · 8 cobre · 1 elite · 600 h2 · 3 hdpe · 1 infundida · 4 osmio · 4 piston · 4 reforzada · 2 slime · 4 solar · 5 tableta · 4 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 18

### Baliza y descenso

- Pedido de taller · 1 descensor
- Retirar · 20 acero · 200 agua_mb · 8 arcilla · 6 avanzado · 4 basico · 1 cable · 1 carcasa · 9 cobre · 1 conductor · 3 elite · 200 h2 · 3 hdpe · 2 infundida · 1 osmio · 10 piston · 10 reforzada · 2 slime · 4 solar · 5 tableta · 4 vidrio
- Guardar sobrantes · 1 actuador · 1 alumina · 1 chapa · 2 sello
- Operaciones con coste energético nativo · 5

### Falcon de reconocimiento nuevo por destino

- Pedido de taller · 1 falcon_carga
- Retirar · 266 acero · 1.200 agua_mb · 48 arcilla · 16 avanzado · 13 basico · 1 cable · 7 carcasa · 1 catalejo · 24 cobre · 1 conductor · 6 elite · 1.200 h2 · 15 hdpe · 42 infundida · 14 osmio · 22 piston · 34 reforzada · 11 slime · 8 solar · 10 tableta · 10 vidrio
- Guardar sobrantes · 1 sello
- Operaciones con coste energético nativo · 36
- Abastecimiento · 25.200 mB de agua bruta para propelentes, 0 mB de retorno, 0 carbonos enriquecidos, 48 trigos y 120 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 0 FE.

### Falcon con Dragon y dos trajes de cabina

- Pedido de taller · 1 falcon_dragon · 2 traje
- Retirar · 327 acero · 1.100 agua_mb · 44 arcilla · 9 avanzado · 23 basico · 4 carbon_enriquecido · 6 carcasa · 45 cobre · 4 conductor · 8 cuarzo · 3 elite · 1.100 h2 · 40 hdpe · 14 hilo · 50 infundida · 16 ladrillo_negro · 26 lana · 9 osmio · 12 piston · 4 polvo_obsidiana · 25 reforzada · 2 scuba · 26 slime · 2 solar · 8 sustrato · 12 tableta · 1 tanque_gas · 9 vidrio
- Guardar sobrantes · 1 actuador · 1 alumina
- Operaciones con coste energético nativo · 36
- Abastecimiento · 21.000 mB de agua bruta para propelentes, 0 mB de retorno, 0 carbonos enriquecidos, 40 trigos y 100 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 0 FE.

### Segundo viaje con Dragon y trajes conservados

- Pedido de taller · 2 rev_corta · 1 revuelo_dragon
- Retirar · 101 acero · 600 agua_mb · 24 arcilla · 2 avanzado · 7 basico · 2 carbon_enriquecido · 2 carcasa · 22 cobre · 4 conductor · 1 elite · 600 h2 · 7 hdpe · 16 infundida · 3 osmio · 2 piston · 6 reforzada · 6 slime · 2 solar · 4 sustrato · 5 tableta · 1 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 1 sello
- Operaciones con coste energético nativo · 18
- Abastecimiento · 21.000 mB de agua bruta para propelentes, 0 mB de retorno, 0 carbonos enriquecidos, 40 trigos y 100 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 0 FE.

### Dos trajes EVA y sus accesorios

- Pedido de taller · 2 ancla_eva · 2 maniobra · 2 traje_eva
- Retirar · 14 acero · 6 avanzado · 6 basico · 2 carbon_enriquecido · 16 cobre · 35 hdpe · 6 hilo · 2 infundida · 24 lana · 2 oro · 8 piston · 8 reforzada · 2 scuba · 9 slime · 4 sustrato · 4 tableta · 2 tanque_gas · 8 vidrio
- Guardar sobrantes · 2 sello
- Operaciones con coste energético nativo · 0

### Radio

- Pedido de taller · 1 repetidor
- Retirar · 28 acero · 1 avanzado · 7 basico · 1 carcasa · 10 cobre · 2 elite · 7 hdpe · 1 infundida · 2 piston · 2 reforzada · 4 slime · 2 solar · 11 tableta · 1 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 0
- Abastecimiento · 46.000 mB de agua bruta para propelentes, 11.500 mB de retorno, 23 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 1.840.000 FE.

### Telescopio

- Pedido de taller · 1 telescopio
- Retirar · 16 acero · 2 avanzado · 5 basico · 1 carcasa · 2 catalejo · 8 cobre · 2 elite · 7 hdpe · 1 infundida · 4 lana · 4 piston · 4 reforzada · 2 slime · 2 solar · 5 tableta · 5 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 1 sello
- Operaciones con coste energético nativo · 0
- Abastecimiento · 46.000 mB de agua bruta para propelentes, 11.500 mB de retorno, 23 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 1.840.000 FE.

### Espía

- Pedido de taller · 1 espia
- Retirar · 16 acero · 2 avanzado · 7 basico · 2 carcasa · 1 catalejo · 6 cobre · 2 elite · 3 hdpe · 1 infundida · 4 piston · 4 reforzada · 2 slime · 2 solar · 5 tableta · 4 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 1 sello
- Operaciones con coste energético nativo · 0
- Abastecimiento · 46.000 mB de agua bruta para propelentes, 11.500 mB de retorno, 23 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 1.840.000 FE.

### Pulso ficticio

- Pedido de taller · 1 pulso_ficticio
- Retirar · 36 acero · 1 avanzado · 5 basico · 1 carcasa · 6 cobre · 4 cristal_amatista · 2 definitivo · 1 elite · 6 hdpe · 1 infundida · 2 piston · 2 reforzada · 5 slime · 2 solar · 15 tableta · 1 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 0
- Abastecimiento · 48.000 mB de agua bruta para propelentes, 12.000 mB de retorno, 24 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 1.920.000 FE.

### 02 · Núcleo

- Pedido de taller · 1 iss_centro
- Retirar · 148 acero · 3.200 agua_mb · 128 arcilla · 4 avanzado · 18 basico · 2 carcasa · 63 cobre · 6 cuarzo · 2 elite · 3.200 h2 · 45 hdpe · 10 hilo · 7 infundida · 12 lana · 4 osmio · 8 piston · 14 reforzada · 24 slime · 16 solar · 60 tableta · 10 vidrio
- Guardar sobrantes · 1 alumina
- Operaciones con coste energético nativo · 95
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 03 · Nodo frontal

- Pedido de taller · 1 iss_nodo
- Retirar · 44 acero · 3.800 agua_mb · 152 arcilla · 8 avanzado · 25 basico · 2 carcasa · 73 cobre · 6 cuarzo · 3 elite · 3.800 h2 · 39 hdpe · 10 hilo · 11 infundida · 12 lana · 4 osmio · 16 piston · 26 reforzada · 19 slime · 2 vidrio
- Guardar sobrantes · 1 alumina
- Operaciones con coste energético nativo · 113
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 04 · Potencia

- Pedido de taller · 1 iss_energia
- Retirar · 152 acero · 4.200 agua_mb · 168 arcilla · 9 avanzado · 20 basico · 116 cobre · 8 conductor · 4.200 h2 · 20 hdpe · 8 infundida · 10 piston · 14 reforzada · 20 slime · 64 solar · 60 tableta · 32 vidrio
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 126
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 05 · Reciclaje

- Pedido de taller · 1 iss_reciclaje
- Retirar · 24 acero · 2.600 agua_mb · 104 arcilla · 2 avanzado · 11 basico · 2 bomba · 2 carbon_enriquecido · 1 carcasa · 41 cobre · 6 cuarzo · 1 electrolizador · 1 elite · 2.600 h2 · 29 hdpe · 10 hilo · 6 infundida · 12 lana · 4 osmio · 4 piston · 10 reforzada · 9 slime · 4 sustrato · 2 tanque_fluido · 2 tanque_gas · 1 vidrio
- Guardar sobrantes · 1 alumina · 2 sello
- Operaciones con coste energético nativo · 77
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### 06 · Hábitat H-01

- Pedido de taller · 1 iss_habitat
- Retirar · 36 acero · 3.000 agua_mb · 120 arcilla · 3 avanzado · 17 basico · 1 carcasa · 54 cobre · 6 cuarzo · 1 elite · 3.000 h2 · 33 hdpe · 12 hilo · 7 infundida · 14 lana · 4 osmio · 6 piston · 12 reforzada · 11 slime · 4 vidrio
- Guardar sobrantes · 1 ligera · 2 sello
- Operaciones con coste energético nativo · 90
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 07 · Hábitat H-02

- Pedido de taller · 1 iss_habitat
- Retirar · 36 acero · 3.000 agua_mb · 120 arcilla · 3 avanzado · 17 basico · 1 carcasa · 54 cobre · 6 cuarzo · 1 elite · 3.000 h2 · 33 hdpe · 12 hilo · 7 infundida · 14 lana · 4 osmio · 6 piston · 12 reforzada · 11 slime · 4 vidrio
- Guardar sobrantes · 1 ligera · 2 sello
- Operaciones con coste energético nativo · 90
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 08 · Esclusa y refugio

- Pedido de taller · 1 iss_esclusa
- Retirar · 56 acero · 2.600 agua_mb · 104 arcilla · 6 avanzado · 19 basico · 2 cable · 2 carbon_enriquecido · 1 carcasa · 61 cobre · 6 cuarzo · 1 elite · 2.600 h2 · 72 hdpe · 10 hilo · 8 infundida · 44 lana · 2 oro · 4 osmio · 12 piston · 18 reforzada · 2 scuba · 18 slime · 4 sustrato · 4 tableta · 3 tanque_gas · 2 tubo_gas · 9 vidrio
- Guardar sobrantes · 1 alumina · 2 sello
- Operaciones con coste energético nativo · 77
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### 10 · Nodo de servicio

- Pedido de taller · 1 iss_nodo
- Retirar · 44 acero · 3.800 agua_mb · 152 arcilla · 8 avanzado · 25 basico · 2 carcasa · 73 cobre · 6 cuarzo · 3 elite · 3.800 h2 · 39 hdpe · 10 hilo · 11 infundida · 12 lana · 4 osmio · 16 piston · 26 reforzada · 19 slime · 2 vidrio
- Guardar sobrantes · 1 alumina
- Operaciones con coste energético nativo · 113
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 11 · Radio

- Pedido de taller · 1 iss_radio
- Retirar · 52 acero · 2.700 agua_mb · 108 arcilla · 4 avanzado · 18 basico · 4 blanco · 3 carcasa · 62 cobre · 6 cuarzo · 1 definitivo · 9 elite · 2.700 h2 · 37 hdpe · 10 hilo · 6 infundida · 12 lana · 4 osmio · 8 piston · 14 reforzada · 11 slime · 5 tableta · 6 vidrio
- Guardar sobrantes · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 81
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 12 · Potencia extra

- Pedido de taller · 1 iss_energia
- Retirar · 152 acero · 4.200 agua_mb · 168 arcilla · 9 avanzado · 20 basico · 116 cobre · 8 conductor · 4.200 h2 · 20 hdpe · 8 infundida · 10 piston · 14 reforzada · 20 slime · 64 solar · 60 tableta · 32 vidrio
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 126
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 13 · Laboratorio

- Pedido de taller · 1 iss_lab
- Retirar · 38 acero · 3.000 agua_mb · 120 arcilla · 2 avanzado · 15 basico · 2 blanco · 2 carcasa · 54 cobre · 6 cuarzo · 5 elite · 3.000 h2 · 33 hdpe · 10 hilo · 6 infundida · 12 lana · 4 osmio · 4 piston · 10 reforzada · 10 slime · 5 vidrio
- Guardar sobrantes · 1 ligera · 2 sello
- Operaciones con coste energético nativo · 90
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### 14 · Cúpula

- Pedido de taller · 1 iss_cupula
- Retirar · 24 acero · 3.200 agua_mb · 128 arcilla · 6 avanzado · 11 basico · 1 carcasa · 45 cobre · 6 cuarzo · 1 elite · 3.200 h2 · 39 hdpe · 10 hilo · 6 infundida · 12 lana · 4 osmio · 12 piston · 18 reforzada · 12 slime · 22 vidrio
- Guardar sobrantes · 1 actuador · 1 alumina · 1 ligera · 2 sello
- Operaciones con coste energético nativo · 95
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### 15 · Muelle lunar

- Pedido de taller · 1 muelle
- Retirar · 68 acero · 1.200 agua_mb · 48 arcilla · 5 avanzado · 18 basico · 1 cable · 3 carcasa · 26 cobre · 3 elite · 1.200 h2 · 10 hdpe · 13 infundida · 4 lana · 10 piston · 18 reforzada · 6 slime · 2 tanque_fluido · 1 tubo_gas · 2 tubo_liquido · 3 vidrio
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 36
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### ISS ampliada y muelle · 13 vuelos

- Pedido de taller · 1 iss_centro · 1 iss_cupula · 2 iss_energia · 1 iss_esclusa · 2 iss_habitat · 1 iss_lab · 2 iss_nodo · 1 iss_radio · 1 iss_reciclaje · 1 muelle
- Retirar · 874 acero · 39.900 agua_mb · 1.596 arcilla · 69 avanzado · 234 basico · 6 blanco · 2 bomba · 3 cable · 4 carbon_enriquecido · 19 carcasa · 836 cobre · 16 conductor · 60 cuarzo · 1 definitivo · 1 electrolizador · 30 elite · 39.900 h2 · 446 hdpe · 104 hilo · 104 infundida · 160 lana · 2 oro · 40 osmio · 122 piston · 206 reforzada · 2 scuba · 187 slime · 144 solar · 8 sustrato · 189 tableta · 4 tanque_fluido · 5 tanque_gas · 3 tubo_gas · 2 tubo_liquido · 132 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 1.197
- Abastecimiento · 658.000 mB de agua bruta para propelentes, 164.500 mB de retorno, 329 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 52.000 mB de agua de plataforma. Metanación adicional de 26.320.000 FE.

### Tanque externo vacío

- Pedido de taller · 1 tanque_aux
- Retirar · 148 acero · 600 agua_mb · 24 arcilla · 1 avanzado · 6 basico · 1 carcasa · 24 cobre · 1 elite · 600 h2 · 32 hdpe · 27 infundida · 24 lana · 2 piston · 6 reforzada · 8 slime · 2 valvula · 1 vidrio
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 18
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Cápsula y plataforma exterior

- Pedido de taller · 1 capsula · 1 palet
- Retirar · 72 acero · 600 agua_mb · 24 arcilla · 7 avanzado · 11 basico · 2 carbon_enriquecido · 2 carcasa · 22 cobre · 1 elite · 600 h2 · 14 hdpe · 2 hilo · 13 infundida · 2 osmio · 12 piston · 17 reforzada · 10 slime · 4 sustrato · 5 tableta · 1 tanque_gas · 7 vidrio
- Guardar sobrantes · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 18
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Primera carga de superficie

- Pedido de taller · 2 baliza · 1 bandera · 7 filtro · 1 l01 · 1 m01 · 1 r01
- Retirar · 209 acero · 3.800 agua_mb · 152 arcilla · 1 atomica · 9 avanzado · 28 basico · 2 cable · 8 carbon_enriquecido · 4 carcasa · 2 celeste · 74 cobre · 4 cuarzo · 5 elite · 3.800 h2 · 56 hdpe · 10 hilo · 12 infundida · 2 lampara · 14 lana · 6 osmio · 1 pepita · 14 piston · 18 reforzada · 32 slime · 18 solar · 16 sustrato · 76 tableta · 1 tanque_gas · 1 tubo_gas · 18 vidrio
- Guardar sobrantes · 1 actuador · 1 alumina · 1 larguero · 3 sello
- Operaciones con coste energético nativo · 113
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Primera salida sin auto · espacio libre para suministros

- Pedido de taller · 2 baliza · 1 bandera · 7 filtro · 1 l01 · 1 m01
- Retirar · 195 acero · 3.300 agua_mb · 132 arcilla · 1 atomica · 7 avanzado · 25 basico · 2 cable · 8 carbon_enriquecido · 4 carcasa · 2 celeste · 65 cobre · 4 cuarzo · 5 elite · 3.300 h2 · 51 hdpe · 8 hilo · 11 infundida · 2 lampara · 14 lana · 4 osmio · 1 pepita · 12 piston · 16 reforzada · 29 slime · 18 solar · 16 sustrato · 71 tableta · 1 tanque_gas · 1 tubo_gas · 18 vidrio
- Guardar sobrantes · 1 actuador · 1 chapa · 1 larguero
- Operaciones con coste energético nativo · 99
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Bastidor cisterna reutilizable

- Pedido de taller · 1 cisterna
- Retirar · 8 acero · 1 avanzado · 2 basico · 8 cobre · 9 hdpe · 2 infundida · 8 lana · 2 piston · 2 reforzada · 1 slime · 2 tanque_fluido · 2 valvula
- Guardar sobrantes · 2 sello
- Operaciones con coste energético nativo · 0

### Seis viajes de abastecimiento · equipo disponible

- Pedido de taller · 2 almohadilla · 1 quinta_a · 1 quinta_b · 6 reapilar · 4 rev_corta · 4 rev_larga
- Retirar · 8 acero · 4 atomica · 4 cobre · 24 cuarzo · 9 hdpe · 2 infundida · 48 ladrillo_negro · 8 lana · 12 polvo_obsidiana · 4 reforzada · 1 slime
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 12
- Abastecimiento · 504.000 mB de agua bruta para propelentes, 126.000 mB de retorno, 252 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 24.000 mB de agua de plataforma. Metanación adicional de 20.160.000 FE.

### L-01

- Pedido de taller · 1 l01
- Retirar · 28 acero · 1 avanzado · 9 basico · 2 carcasa · 12 cobre · 3 elite · 11 hdpe · 1 infundida · 4 lana · 2 piston · 2 reforzada · 4 slime · 2 solar · 11 tableta · 2 vidrio
- Guardar sobrantes · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 0

### M-01

- Pedido de taller · 1 m01
- Retirar · 163 acero · 3.300 agua_mb · 132 arcilla · 1 atomica · 6 avanzado · 14 basico · 2 cable · 1 carbon_enriquecido · 2 carcasa · 53 cobre · 4 cuarzo · 2 elite · 3.300 h2 · 39 hdpe · 8 hilo · 9 infundida · 10 lana · 4 osmio · 10 piston · 14 reforzada · 24 slime · 16 solar · 2 sustrato · 60 tableta · 1 tanque_gas · 1 tubo_gas · 16 vidrio
- Guardar sobrantes · 1 actuador · 1 ligera · 3 tejido
- Operaciones con coste energético nativo · 99

### Auto R-01

- Pedido de taller · 1 r01
- Retirar · 18 acero · 500 agua_mb · 20 arcilla · 2 avanzado · 3 basico · 9 cobre · 500 h2 · 5 hdpe · 2 hilo · 1 infundida · 2 osmio · 2 piston · 2 reforzada · 3 slime · 5 tableta
- Guardar sobrantes · 1 alumina · 1 chapa · 3 sello
- Operaciones con coste energético nativo · 14

### Cimientos en superficie

- Pedido de taller · 4 cimiento
- Retirar · 16 acero · 600 agua_mb · 24 arcilla · 4 cobre · 600 h2 · 4 infundida · 4 reforzada · 64 regolito
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 18

### Ocho lechos de cultivo en superficie

- Pedido de taller · 8 raices
- Retirar · 4 regolito · 8 sustrato
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 0

### Red eléctrica

- Pedido de taller · 1 palet · 1 red_lunar
- Retirar · 1.248 acero · 3.000 agua_mb · 120 arcilla · 13 avanzado · 52 basico · 16 cable · 156 cobre · 3.000 h2 · 163 hdpe · 12 infundida · 18 piston · 22 reforzada · 163 slime · 64 solar · 600 tableta · 32 vidrio
- Guardar sobrantes · —
- Operaciones con coste energético nativo · 90
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Nodo permanente

- Pedido de taller · 1 nodo_lunar · 1 palet
- Retirar · 132 acero · 6.000 agua_mb · 240 arcilla · 17 avanzado · 32 basico · 2 carbon_enriquecido · 1 carcasa · 111 cobre · 4 conductor · 6 cuarzo · 1 elite · 6.000 h2 · 56 hdpe · 18 hilo · 26 infundida · 16 lana · 4 osmio · 34 piston · 50 reforzada · 32 slime · 4 sustrato · 5 tableta · 2 tanque_gas · 1 vidrio
- Guardar sobrantes · 1 chapa · 3 sello · 2 tejido
- Operaciones con coste energético nativo · 180
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Invernadero

- Pedido de taller · 1 huerta · 1 palet
- Retirar · 112 acero · 3.900 agua_mb · 156 arcilla · 10 avanzado · 20 basico · 2 bomba · 1 carcasa · 67 cobre · 6 cuarzo · 2 elite · 3.900 h2 · 4 harina_hueso · 40 hdpe · 20 hilo · 20 infundida · 12 lana · 4 osmio · 20 piston · 4 redstone · 32 reforzada · 8 semillas · 15 slime · 1 sustrato · 1 tanque_fluido · 2 tanque_gas · 5 vidrio
- Guardar sobrantes · 1 actuador · 2 tejido
- Operaciones con coste energético nativo · 117
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### Módulo de radio

- Pedido de taller · 1 palet · 1 radio_lunar
- Retirar · 98 acero · 3.900 agua_mb · 156 arcilla · 10 avanzado · 20 basico · 2 blanco · 2 carcasa · 72 cobre · 8 cuarzo · 8 elite · 3.900 h2 · 41 hdpe · 12 hilo · 20 infundida · 12 lana · 4 osmio · 20 piston · 32 reforzada · 17 slime · 5 tableta · 2 vidrio
- Guardar sobrantes · 1 chapa · 3 sello · 2 tejido
- Operaciones con coste energético nativo · 117
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### Garaje por tramo

- Pedido de taller · 1 garaje · 1 palet
- Retirar · 76 acero · 1.700 agua_mb · 68 arcilla · 10 avanzado · 14 basico · 2 cable · 1 carcasa · 31 cobre · 1 elite · 1.700 h2 · 9 hdpe · 2 hilo · 14 infundida · 20 piston · 25 reforzada · 8 slime · 1 transportador · 1 vidrio
- Guardar sobrantes · 1 alumina · 1 ligera · 2 sello · 3 tejido
- Operaciones con coste energético nativo · 50
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Tractor

- Pedido de taller · 1 palet · 1 tractor
- Retirar · 56 acero · 800 agua_mb · 32 arcilla · 5 avanzado · 7 basico · 1 carcasa · 15 cobre · 1 elite · 800 h2 · 6 hdpe · 2 hilo · 8 infundida · 4 osmio · 10 piston · 10 reforzada · 4 slime · 10 tableta · 1 vidrio
- Guardar sobrantes · 1 alumina · 1 ligera · 1 sello · 2 tejido
- Operaciones con coste energético nativo · 23
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### Excavadora

- Pedido de taller · 1 excavadora · 1 palet
- Retirar · 68 acero · 800 agua_mb · 32 arcilla · 2 atomica · 10 avanzado · 9 basico · 2 carcasa · 15 cobre · 2 elite · 800 h2 · 6 hdpe · 2 hilo · 10 infundida · 6 osmio · 16 piston · 16 reforzada · 4 slime · 10 tableta · 1 transportador · 2 vidrio
- Guardar sobrantes · 1 alumina · 1 ligera · 1 sello · 2 tejido
- Operaciones con coste energético nativo · 23
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Camión

- Pedido de taller · 1 camion · 1 palet
- Retirar · 96 acero · 800 agua_mb · 32 arcilla · 7 avanzado · 7 basico · 1 carcasa · 15 cobre · 1 elite · 800 h2 · 7 hdpe · 2 hilo · 12 infundida · 4 osmio · 14 piston · 14 reforzada · 5 slime · 10 tableta · 4 transportador · 1 vidrio
- Guardar sobrantes · 1 alumina · 1 ligera · 1 sello · 2 tejido
- Operaciones con coste energético nativo · 23
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Prospector

- Pedido de taller · 1 palet · 1 prospector
- Retirar · 42 acero · 500 agua_mb · 20 arcilla · 1 atomica · 7 avanzado · 5 basico · 13 cobre · 1 elite · 500 h2 · 5 hdpe · 2 hilo · 7 infundida · 3 osmio · 10 piston · 10 reforzada · 3 slime · 5 tableta · 1 vidrio
- Guardar sobrantes · 1 actuador · 1 alumina · 1 chapa · 1 sello
- Operaciones con coste energético nativo · 14
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### Planta de tratamiento

- Pedido de taller · 1 palet · 1 planta
- Retirar · 84 acero · 1.200 agua_mb · 48 arcilla · 7 avanzado · 10 basico · 3 carcasa · 20 cobre · 1 conductor · 2 elite · 1.200 h2 · 5 hdpe · 2 hilo · 15 infundida · 14 piston · 17 reforzada · 4 slime · 1 tanque_fluido · 2 transportador · 2 vidrio
- Guardar sobrantes · 1 ligera · 3 tejido
- Operaciones con coste energético nativo · 36
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### Taller de campaña

- Pedido de taller · 1 palet · 1 taller_lunar
- Retirar · 84 acero · 3.900 agua_mb · 156 arcilla · 10 avanzado · 28 basico · 1 cable · 3 carcasa · 74 cobre · 6 cuarzo · 2 elite · 3.900 h2 · 37 hdpe · 12 hilo · 25 infundida · 12 lana · 1 mesa_de_trabajo · 4 osmio · 20 piston · 32 reforzada · 16 slime · 1 tolva · 1 tubo_gas · 2 vidrio
- Guardar sobrantes · 2 tejido
- Operaciones con coste energético nativo · 117
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Hábitat adicional

- Pedido de taller · 1 habitat_lunar · 1 palet
- Retirar · 92 acero · 4.400 agua_mb · 176 arcilla · 10 avanzado · 25 basico · 1 carcasa · 79 cobre · 6 cuarzo · 1 elite · 4.400 h2 · 41 hdpe · 14 hilo · 21 infundida · 14 lana · 4 osmio · 20 piston · 32 reforzada · 18 slime · 4 vidrio
- Guardar sobrantes · 1 alumina · 1 ligera · 2 sello · 2 tejido
- Operaciones con coste energético nativo · 131
- Abastecimiento · 50.000 mB de agua bruta para propelentes, 12.500 mB de retorno, 25 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.000.000 FE.

### Laboratorio lunar

- Pedido de taller · 1 lab_lunar · 1 palet
- Retirar · 90 acero · 4.200 agua_mb · 168 arcilla · 1 atomica · 11 avanzado · 21 basico · 2 blanco · 2 carcasa · 74 cobre · 6 cuarzo · 5 elite · 4.200 h2 · 40 hdpe · 12 hilo · 20 infundida · 12 lana · 5 osmio · 20 piston · 32 reforzada · 16 slime · 6 vidrio
- Guardar sobrantes · 1 actuador · 1 ligera · 2 tejido
- Operaciones con coste energético nativo · 126
- Abastecimiento · 52.000 mB de agua bruta para propelentes, 13.000 mB de retorno, 26 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 2.080.000 FE.

### Remolque y cuatro cuadernas para cimientos

- Pedido de taller · 1 bogie · 4 cuaderna · 1 palet
- Retirar · 46 acero · 900 agua_mb · 36 arcilla · 4 avanzado · 2 basico · 10 cobre · 900 h2 · 1 hdpe · 11 infundida · 2 osmio · 8 piston · 12 reforzada · 1 slime
- Guardar sobrantes · 1 actuador · 2 sello
- Operaciones con coste energético nativo · 27
- Abastecimiento · 46.000 mB de agua bruta para propelentes, 11.500 mB de retorno, 23 carbonos enriquecidos, 0 trigos y 0 sustratos recuperados. Sumar 4.000 mB de agua de plataforma. Metanación adicional de 1.840.000 FE.
