# Recetario industrial · 1.0

Cada encabezado agrupa operaciones de juego propuestas. Los identificadores de las piezas nuevas llevan el prefijo mekorbital. Las filas de obra y montaje son listas de materiales. Cero ticks indica que se colocan en el mundo o que el tiempo ya está incluido en el ciclo superior. Los tiempos de horno son ticks de la receta de horno convencional. En máquina eléctrica rigen sus propios ajustes. Gas en unidades de Mekanism y agua en mB.

Los procesos de esta tabla solo producen la salida indicada. Los coproductos, reactivos nativos y conversiones se detallan en [Integración](03-Integracion.md). Las compras se resuelven con los identificadores al pie. Para fabricar una pieza en el banco se necesita el útil de su familia, reutilizable.

[Volver al plan](README.md) · [Costes por misión](02-Costes.md)

## Arranque y útiles

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 laminador | 4 acero · 2 avanzado · 1 carcasa · 2 piston | mesa | 0 | 0 | Manual | taller |
| 1 banco | 2 basico · 1 carcasa · 4 infundida · 1 mesa_de_trabajo · 1 tolva | mesa | 0 | 0 | Manual | taller, taller_lunar |
| 1 matriz | 2 acero · 1 basico | mesa | 0 | 0 | Manual | taller |
| 1 util_juntas | 2 acero · 1 hdpe | mesa | 0 | 0 | Manual | taller |
| 1 util_electronica | 1 basico · 2 cobre | mesa | 0 | 0 | Manual | taller |
| 1 util_estructuras | 2 acero · 1 piston | mesa | 0 | 0 | Manual | taller |
| 1 util_trajes | 1 hdpe · 2 hilo | mesa | 0 | 0 | Manual | taller |
| 1 soporte | 1 acero · 1 chapa | banco | 40 | 30 | Red de objetos | taller |
| 1 cuna | 2 actuador · 4 larguero | banco | 180 | 100 | Red de objetos | taller, grua, mesa_giratoria, captura, carro, linea_ligera, etapa_a, etapa_b, muelle, descensor, cisterna, palet |
| 1 taller | 1 banco · 1 cuna · 1 laminador · 1 matriz · 7 soporte · 1 util_electronica · 1 util_estructuras · 1 util_juntas · 1 util_trajes | obra | 0 | 0 | Formación física | Instalación o misión |

## Metal y servicio

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 2 chapa | 4 acero | laminador | 100 | 80 | Red de objetos | soporte, larguero, panel, celda, revestimiento, estante, pavimento, pasarela, parabolica, frente_blanco, superficie, adaptador, puerta, envase, botas |
| 1 panel | 3 chapa · 1 infundida | curvado | 900 | 120 | Red de objetos | mamparo, anillo, nariz, curso, dragon, tanque_aux, capsula |
| 4 aporte | 1 acero · 1 osmio | alambre | 900 | 60 | Red de objetos | anillo, curso, rueda |
| 2 larguero | 2 chapa · 1 infundida | perfil | 900 | 100 | Red de objetos | cuna, mamparo, estructura, riel, estante, brazo_torre, pasarela, adaptador_ligero, carro, anillo, adaptador, nariz, orejetas, pata, bus, cuaderna, brazo, viga, litera, percha, curso, rv01, rampa, tronco, capsula, palet, m01, r01, bandera, bastidor_lunar, bogie |
| 4 sello | 1 hdpe · 1 slime | banco | 80 | 40 | Red de objetos | mamparo, arnes, celda, filtro, anillo, puerta, reserva, orejetas, ventana, asiento, paso, puerto, armario, envase, casco_cabina, pecho, pantalon, botas, traje_eva, curso, cofia, toma, dragon, tanque_aux, capsula, m01, acople |
| 2 actuador | 1 avanzado · 2 piston · 2 reforzada | banco | 160 | 120 | Red de objetos | cuna, cabezal, mesa_giratoria, revision, apoyo, brazo_torre, pasarela, parabolica, carro, superficie, puerta, bancada, retorno, pata, bus, telescopio, espia, l01, puerto, brazo, ala, radiador, ventilador, plato, ancla_eva, maniobra, iss_cupula, cofia, sonda, rv01, descensor, rampa, tanque_aux, capsula, palet, m01, r01, bastidor_lunar, bogie, garaje, tractor, camion |
| 1 caja | 2 basico · 1 carcasa · 1 elite · 1 vidrio | banco | 200 | 160 | Red de objetos | controlador, revision, parabolica, etapa_a, etapa_b, guia, retorno, bus, espia, l01, brazo, casco, muelle, primera, segunda, rv01, descensor, dragon, tanque_aux, capsula, m01, garaje, tractor, fundidor_hielo, planta |
| 1 mamparo | 2 larguero · 4 panel · 4 sello | bastidor | 300 | 200 | Cuna y manifiesto | etapa_a, etapa_b, reserva, primera, segunda, dragon, tanque_aux |
| 1 motor | 1 avanzado · 1 carcasa · 2 osmio · 4 reforzada | bastidor | 400 | 240 | Cuna y manifiesto | etapa_a, etapa_b, cambio, primera, segunda, capsula |
| 1 manta | 1 cobre · 2 hdpe · 2 lana | banco | 120 | 60 | Red de objetos | colector, almohadilla, reserva, desechable, telescopio, l01, cubierta, iss_esclusa, traje_eva, forro, tanque_aux, cisterna |
| 1 preforma | 2 cuarzo · 4 ladrillo_negro · 1 polvo_obsidiana | banco | 100 | 80 | Red de objetos | loseta |
| 1 loseta | 1 preforma | horno | 200 | nativo | Tolva o red de objetos | b_recuperable, quinta_b, dragon |
| 1 arnes | 2 basico · 4 cobre · 2 sello | banco | 100 | 80 | Red de objetos | banco_12, revision, umbilical, etapa_a, etapa_b, bancada, reserva, bus, puerto, casco, viga, ala, radiador, rack, pantalla, iss_nodo, pecho, dragon, tronco, tanque_aux, cisterna, capsula, palet, r01, bastidor_lunar, garaje, tractor |
| 1 antena | 1 basico · 2 cobre · 1 hdpe | banco | 80 | 50 | Red de objetos | etapa_a, etapa_b, bus, repetidor, casco, plato, iss_centro, primera, segunda, rv01, dragon, capsula, m01, r01, tractor |
| 1 celda | 1 chapa · 1 sello · 1 tableta | banco | 100 | 80 | Red de objetos | bateria, bateria_extra |
| 1 bateria | 5 celda | banco | 120 | 90 | Red de objetos | banco_12, torre, bus, pulso_ficticio, iss_radio, rv01, descensor, dragon, tronco, capsula, r01, nodo_lunar, radio_lunar, tractor |
| 1 banco_12 | 2 arnes · 12 bateria | bastidor | 300 | 150 | Cuna y manifiesto | iss_centro, iss_energia, m01, red_lunar |
| 1 filtro | 1 carbon_enriquecido · 1 sello · 2 sustrato | banco | 80 | 40 | Red de objetos | iss_reciclaje, pecho, dragon, revuelo_dragon, capsula, m01, nodo_lunar |

## Instalaciones

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 revestimiento | 2 chapa | banco | 50 | 40 | Red de objetos | estructura, puerto_fe, puerto_fluido, puerto_gas, puerto_calor, puerto_datos, reactor, rack, bandeja, fundidor_hielo |
| 1 estructura | 1 larguero · 1 revestimiento | banco | 60 | 60 | Red de objetos | reactor, mesa_giratoria, portico, apoyo, plataforma, torre, parabolica |
| 1 controlador | 1 caja · 2 reforzada | banco | 120 | 100 | Red de objetos | reactor, colector, grua, portico, plataforma, captura, erector |
| 1 puerto_fe | 1 basico · 1 cable · 1 revestimiento | banco | 60 | 60 | Red de objetos | reactor, colector, portico, plataforma |
| 1 puerto_fluido | 1 basico · 1 revestimiento · 1 tubo_liquido | banco | 60 | 60 | Red de objetos | reactor, colector, plataforma, umbilical |
| 1 puerto_gas | 1 basico · 1 revestimiento · 1 tubo_gas | banco | 60 | 60 | Red de objetos | reactor, colector, plataforma, umbilical |
| 1 puerto_calor | 1 basico · 1 conductor · 1 revestimiento | banco | 60 | 60 | Red de objetos | reactor |
| 1 puerto_datos | 1 basico · 1 comparador · 1 revestimiento | banco | 60 | 60 | Red de objetos | portico, plataforma |
| 1 nucleo | 2 atomica · 1 carcasa · 2 elite | bastidor | 300 | 220 | Cuna y manifiesto | reactor |
| 1 reactor | 1 controlador · 8 estructura · 1 nucleo · 1 puerto_calor · 1 puerto_fe · 1 puerto_fluido · 3 puerto_gas · 11 revestimiento | obra | 0 | 0 | Formación física | Instalación o misión |
| 1 colector | 1 controlador · 2 manta · 1 puerto_fe · 2 puerto_fluido · 1 puerto_gas · 2 tanque_fluido | bastidor | 240 | 160 | Cuna y manifiesto | muelle |
| 4 riel | 1 infundida · 2 larguero | banco | 120 | 80 | Red de objetos | portico, torre, linea_ligera |
| 1 cabezal | 1 actuador · 1 atomica · 1 avanzado · 1 osmio | banco | 180 | 120 | Red de objetos | grua, escaner, portico, linea_ligera, excavadora |
| 1 grua | 2 cabezal · 1 controlador · 1 cuna | bastidor | 300 | 180 | Cuna y manifiesto | portico, torre |
| 1 estante | 2 chapa · 2 larguero · 1 transportador | banco | 80 | 60 | Red de objetos | portico, garaje, excavadora, camion, planta |
| 1 mesa_giratoria | 2 actuador · 1 cuna · 4 estructura | bastidor | 260 | 140 | Cuna y manifiesto | portico, captura |
| 1 escaner | 1 cabezal · 1 elite · 1 vidrio | banco | 180 | 140 | Red de objetos | portico, analizador, prospector |
| 1 portico | 2 cabezal · 1 controlador · 1 escaner · 12 estante · 244 estructura · 1 grua · 2 mesa_giratoria · 1 puerto_datos · 1 puerto_fe · 154 riel | obra | 0 | 0 | Formación física | Instalación o misión |
| 1 revision | 2 actuador · 2 arnes · 1 caja | bastidor | 240 | 120 | Cuna y manifiesto | taller_lunar |
| 1 pavimento | 1 chapa | banco | 20 | 20 | Red de objetos | refractario, plataforma |
| 1 refractario | 1 ladrillo_nether · 1 pavimento | banco | 40 | 40 | Red de objetos | plataforma |
| 1 apoyo | 1 actuador · 1 estructura · 1 reforzada | banco | 100 | 100 | Red de objetos | plataforma, adaptador_ligero |
| 1 baliza | 1 basico · 1 lampara | banco | 40 | 40 | Red de objetos | plataforma |
| 1 plataforma | 8 apoyo · 4 baliza · 1 controlador · 258 estructura · 157 pavimento · 1 puerto_datos · 1 puerto_fe · 3 puerto_fluido · 1 puerto_gas · 81 refractario | obra | 0 | 0 | Formación física | Instalación o misión |
| 1 brazo_torre | 4 actuador · 4 larguero | bastidor | 260 | 150 | Cuna y manifiesto | umbilical, captura, erector |
| 1 almohadilla | 2 manta · 2 reforzada | banco | 100 | 60 | Red de objetos | captura |
| 1 umbilical | 1 arnes · 1 brazo_torre · 1 puerto_fluido · 1 puerto_gas | bastidor | 220 | 140 | Cuna y manifiesto | torre |
| 1 torre | 1 bateria · 412 estructura · 1 grua · 1 pasarela · 116 riel · 2 umbilical | obra | 0 | 0 | Formación física | Instalación o misión |
| 1 pasarela | 1 actuador · 4 chapa · 6 larguero | bastidor | 120 | 80 | Cuna y manifiesto | torre |
| 1 captura | 2 almohadilla · 2 brazo_torre · 1 controlador · 1 cuna · 1 mesa_giratoria | obra | 0 | 0 | Formación física | Instalación o misión |
| 1 receptor | 2 cobre · 1 elite | banco | 100 | 70 | Red de objetos | parabolica, escritorio, plato, sensores |
| 1 parabolica | 2 actuador · 1 caja · 12 chapa · 9 estructura · 1 receptor | obra | 0 | 0 | Formación física | Instalación o misión |
| 1 frente_blanco | 1 blanco · 1 chapa · 1 hdpe | banco | 100 | 60 | Red de objetos | escritorio |
| 4 bus_datos | 1 cobre · 1 redstone | mesa | 0 | 0 | Manual | Instalación o misión |
| 1 escritorio | 2 acero · 1 carcasa · 2 elite · 2 frente_blanco · 1 receptor · 1 vidrio | mesa | 0 | 0 | Manual | iss_radio, iss_lab, radio_lunar, lab_lunar |
| 1 linea_ligera | 1 adaptador_ligero · 2 cabezal · 1 carro · 2 cuna · 1 erector · 70 riel | obra | 0 | 0 | Formación física | Instalación o misión |
| 1 adaptador_ligero | 4 apoyo · 4 larguero | bastidor | 200 | 150 | Cuna y manifiesto | linea_ligera |
| 1 erector | 2 brazo_torre · 1 controlador | bastidor | 260 | 160 | Cuna y manifiesto | linea_ligera |
| 1 carro | 2 actuador · 1 cuna · 2 larguero | bastidor | 220 | 160 | Cuna y manifiesto | linea_ligera |

## Etapas pesadas y revisiones

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 anillo | 4 aporte · 2 larguero · 4 panel · 4 sello | en_portico | 0 | 0 | Dentro del montaje | etapa_a, etapa_b |
| 1 superficie | 1 actuador · 2 chapa | banco | 100 | 90 | Red de objetos | etapa_a, etapa_b, primera |
| 1 adaptador | 4 chapa · 4 larguero | bastidor | 160 | 140 | Cuna y manifiesto | etapa_a |
| 1 puerta | 2 actuador · 4 chapa · 4 sello | bastidor | 180 | 120 | Cuna y manifiesto | etapa_b, iss_esclusa, nodo_lunar, garaje, camion |
| 1 nariz | 2 larguero · 4 panel | bastidor | 200 | 160 | Cuna y manifiesto | etapa_b |
| 1 etapa_a | 1 adaptador · 6 anillo · 1 antena · 2 arnes · 1 caja · 1 cuna · 3 mamparo · 33 motor · 4 superficie | en_portico | 0 | 0 | Dentro del montaje | a_recuperable, desechable |
| 1 etapa_b | 6 anillo · 1 antena · 2 arnes · 1 caja · 1 cuna · 3 mamparo · 3 motor · 1 nariz · 1 puerta · 4 superficie | en_portico | 0 | 0 | Dentro del montaje | b_recuperable, desechable |
| 1 bancada | 2 actuador · 1 arnes · 2 atomica · 1 elite | bastidor | 240 | 200 | Cuna y manifiesto | a_recuperable, b_recuperable |
| 1 reserva | 1 arnes · 1 mamparo · 2 manta · 4 sello | bastidor | 200 | 150 | Cuna y manifiesto | retorno |
| 1 orejetas | 2 atomica · 2 larguero · 2 sello | bastidor | 180 | 120 | Cuna y manifiesto | retorno, quinta_a, quinta_b |
| 1 guia | 1 caja · 1 definitivo | banco | 160 | 140 | Red de objetos | retorno |
| 1 retorno | 4 actuador · 1 caja · 1 guia · 1 orejetas · 1 reserva | obra | 0 | 0 | Formación física | a_recuperable, b_recuperable |
| 1 a_recuperable | 2 bancada · 1 etapa_a · 1 retorno | obra | 0 | 0 | Formación física | pesada, reposicion_a |
| 1 b_recuperable | 1 bancada · 1 etapa_b · 12 loseta · 12 reforzada · 1 retorno | obra | 0 | 0 | Formación física | pesada, reposicion_b |
| 1 pesada | 1 a_recuperable · 1 b_recuperable | portico | 36.000 | 600 | Manifiesto | Instalación o misión |
| 1 desechable | 1 etapa_a · 1 etapa_b · 12 manta | portico | 36.000 | 600 | Manifiesto | Instalación o misión |
| 1 reposicion_b | 1 b_recuperable | portico | 20.400 | 600 | Manifiesto | Instalación o misión |
| 1 reposicion_a | 1 a_recuperable | portico | 20.400 | 600 | Manifiesto | Instalación o misión |
| 1 reapilar | — | portico | 4.800 | 600 | Manifiesto | Instalación o misión |
| 1 rev_corta | — | revision | 1.200 | 100 | Orden por serie | Instalación o misión |
| 1 rev_larga | — | revision | 1.800 | 100 | Orden por serie | Instalación o misión |
| 1 quinta_a | 1 orejetas | revision | 6.000 | 100 | Orden por serie | Instalación o misión |
| 1 quinta_b | 12 loseta · 1 orejetas | revision | 6.000 | 100 | Orden por serie | Instalación o misión |
| 1 quinta_f | 4 pata | revision | 6.000 | 100 | Orden por serie | Instalación o misión |
| 1 cambio | 1 motor | revision | 1.800 | 100 | Orden por serie | Instalación o misión |

## Satélites

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 bus | 1 actuador · 1 antena · 1 arnes · 1 bateria · 1 caja · 2 larguero · 2 solar | bastidor | 400 | 180 | Cuna y manifiesto | repetidor, telescopio, espia, pulso_ficticio |
| 1 bateria_extra | 6 celda | banco | 140 | 90 | Red de objetos | repetidor |
| 1 repetidor | 2 antena · 1 bateria_extra · 1 bus · 1 elite | bastidor | 220 | 140 | Cuna y manifiesto | l01 |
| 1 telescopio | 2 actuador · 1 bus · 2 catalejo · 1 elite · 2 manta · 4 vidrio | bastidor | 320 | 140 | Cuna y manifiesto | Instalación o misión |
| 1 espia | 2 actuador · 1 bus · 1 caja · 1 catalejo · 2 vidrio | bastidor | 220 | 140 | Cuna y manifiesto | Instalación o misión |
| 1 pulso_ficticio | 2 bateria · 1 bus · 4 cristal_amatista · 2 definitivo | bastidor | 400 | 180 | Cuna y manifiesto | Instalación o misión |
| 1 l01 | 1 actuador · 1 caja · 2 manta · 1 repetidor | bastidor | 240 | 150 | Cuna y manifiesto | Instalación o misión |

## Material de estación

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 2 alumina | 100 agua_mb · 4 arcilla · 100 h2 | prc | 120 | nativo | Ítems, gas y líquido | aluminio |
| 1 aluminio | 1 alumina | horno | 200 | nativo | Tolva o red de objetos | ligera |
| 2 ligera | 3 aluminio · 1 cobre | laminador | 900 | 100 | Red de objetos | cuaderna, escudo, panel_blanco, hoja_solar, hoja_radiador, ventana, asiento, paso, casco, rack, cofia, rueda, rampa, m01, compactador, acople, bandera, garaje |
| 1 cuaderna | 2 larguero · 2 ligera · 1 reforzada | banco | 180 | 120 | Red de objetos | paso, casco, viga, tanque_aux, m01, cimiento, bastidor_lunar |
| 4 tejido | 1 hdpe · 2 hilo | laminador | 900 | 70 | Red de objetos | cubierta, pelicula, escudo, panel_blanco, asiento, litera, acople, bandera, bandeja |
| 1 cubierta | 1 cuarzo · 1 manta · 2 tejido | banco | 100 | 70 | Red de objetos | casco, m01 |
| 2 pelicula | 1 hdpe · 2 pepita · 2 tejido | banco | 80 | 60 | Red de objetos | Instalación o misión |
| 2 separador | 1 osmio | laminador | 100 | 80 | Red de objetos | escudo |
| 1 escudo | 1 ligera · 2 separador · 1 tejido | banco | 120 | 80 | Red de objetos | casco |
| 2 panel_blanco | 1 hdpe · 1 ligera · 2 tejido | banco | 100 | 80 | Red de objetos | casco |
| 1 hoja_solar | 1 cobre · 1 ligera · 2 solar · 1 vidrio | banco | 180 | 120 | Red de objetos | ala, iss_centro, rv01, descensor, m01 |
| 1 hoja_radiador | 2 cobre · 1 conductor · 2 ligera | banco | 140 | 100 | Red de objetos | radiador |
| 1 ventana | 1 hdpe · 1 ligera · 2 sello · 3 vidrio | banco | 120 | 90 | Red de objetos | iss_habitat, iss_lab, iss_cupula, capsula, m01, habitat_lunar, lab_lunar |
| 1 asiento | 1 ligera · 1 sello · 2 tejido | banco | 100 | 60 | Red de objetos | dragon, capsula, r01, tractor |
| 1 paso | 1 cuaderna · 2 ligera · 4 sello | bastidor | 220 | 130 | Cuna y manifiesto | puerto, casco, m01 |
| 1 puerto | 2 actuador · 1 arnes · 1 paso · 4 sello | bastidor | 240 | 150 | Cuna y manifiesto | casco, iss_nodo, muelle, dragon, capsula, acople |
| 1 brazo | 4 actuador · 1 caja · 2 larguero | bastidor | 320 | 180 | Cuna y manifiesto | iss_centro, iss_nodo, muelle, excavadora |
| 1 casco | 1 antena · 2 arnes · 1 caja · 2 cuaderna · 6 cubierta · 4 escudo · 8 ligera · 4 panel_blanco · 2 paso · 2 puerto | bastidor | 1.200 | 250 | Cuna y manifiesto | iss_centro, iss_nodo, iss_reciclaje, iss_habitat, iss_esclusa, iss_radio, iss_lab, iss_cupula, modulo |
| 1 viga | 2 arnes · 4 cuaderna · 8 larguero | bastidor | 400 | 180 | Cuna y manifiesto | iss_energia, muelle |
| 1 ala | 2 actuador · 1 arnes · 1 avanzado · 8 hoja_solar | bastidor | 460 | 200 | Cuna y manifiesto | iss_energia, red_lunar |
| 1 radiador | 1 actuador · 1 arnes · 4 hoja_radiador | bastidor | 260 | 140 | Cuna y manifiesto | iss_energia, tronco, nodo_lunar |
| 1 ventilador | 1 actuador · 1 basico · 1 cobre | banco | 80 | 70 | Red de objetos | litera, iss_habitat, nodo_lunar, huerta, habitat_lunar |
| 1 litera | 2 lana · 2 larguero · 4 tejido · 1 ventilador | banco | 160 | 80 | Red de objetos | iss_habitat, m01, nodo_lunar, habitat_lunar |
| 1 armario | 1 rack · 2 sello | banco | 100 | 60 | Red de objetos | iss_habitat, habitat_lunar |
| 1 percha | 1 basico · 1 cable · 2 larguero · 1 tubo_gas | banco | 120 | 100 | Red de objetos | iss_esclusa, m01, taller_lunar |
| 1 rack | 1 arnes · 2 ligera · 1 revestimiento | banco | 180 | 130 | Red de objetos | armario, analizador, iss_radio, iss_lab |
| 1 analizador | 1 escaner · 1 rack | banco | 240 | 130 | Red de objetos | m01, lab_lunar |
| 1 pantalla | 1 arnes · 1 basico · 3 vidrio | banco | 180 | 90 | Red de objetos | iss_radio |
| 1 memoria | 2 cuarzo · 1 elite | banco | 120 | 80 | Red de objetos | radio_lunar |
| 1 plato | 2 actuador · 1 antena · 1 receptor | banco | 240 | 120 | Red de objetos | iss_radio, descensor, radio_lunar |
| 4 pasamanos | 2 acero · 1 infundida | banco | 100 | 60 | Red de objetos | Instalación o misión |
| 1 ancla_eva | 1 acero · 1 actuador · 3 hilo · 1 infundida | banco | 100 | 70 | Red de objetos | Instalación o misión |
| 1 maniobra | 1 actuador · 1 avanzado · 1 envase | banco | 140 | 90 | Red de objetos | Instalación o misión |

## ISS modular

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 iss_centro | 1 antena · 1 banco_12 · 1 brazo · 1 casco · 8 hoja_solar | bastidor | 800 | 260 | Cuna y manifiesto | Instalación o misión |
| 1 iss_nodo | 2 arnes · 1 brazo · 1 casco · 1 elite · 4 puerto | bastidor | 600 | 240 | Cuna y manifiesto | Instalación o misión |
| 1 iss_energia | 4 ala · 1 banco_12 · 2 radiador · 1 viga | bastidor | 800 | 260 | Cuna y manifiesto | Instalación o misión |
| 1 iss_reciclaje | 2 bomba · 1 casco · 1 electrolizador · 2 filtro · 2 tanque_fluido · 2 tanque_gas | bastidor | 720 | 240 | Cuna y manifiesto | Instalación o misión |
| 1 iss_habitat | 2 armario · 1 casco · 1 litera · 1 ventana · 1 ventilador | bastidor | 500 | 180 | Cuna y manifiesto | Instalación o misión |
| 1 iss_esclusa | 1 casco · 4 manta · 2 percha · 2 puerta · 1 tanque_gas · 2 traje_eva | bastidor | 600 | 210 | Cuna y manifiesto | Instalación o misión |
| 1 iss_radio | 1 bateria · 1 casco · 1 definitivo · 2 escritorio · 1 pantalla · 2 plato · 1 rack | bastidor | 600 | 200 | Cuna y manifiesto | Instalación o misión |
| 1 iss_lab | 1 casco · 1 elite · 1 escritorio · 2 rack · 1 ventana | bastidor | 700 | 220 | Cuna y manifiesto | Instalación o misión |
| 1 iss_cupula | 7 actuador · 1 casco · 7 ventana | bastidor | 500 | 180 | Cuna y manifiesto | Instalación o misión |
| 1 muelle | 1 brazo · 1 caja · 1 colector · 1 cuna · 2 puerto · 1 viga | bastidor | 900 | 250 | Cuna y manifiesto | Instalación o misión |

## Vehículos ligeros

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 curso | 2 aporte · 1 larguero · 2 panel · 2 sello | en_linea | 0 | 0 | Dentro del montaje | primera, segunda |
| 1 pata | 1 actuador · 2 larguero | banco | 120 | 100 | Red de objetos | quinta_f, primera |
| 1 primera | 1 antena · 1 caja · 4 curso · 2 mamparo · 2 motor · 4 pata · 4 superficie | en_linea | 0 | 0 | Dentro del montaje | falcon_carga, falcon_dragon |
| 1 segunda | 1 antena · 1 caja · 2 curso · 2 mamparo · 1 motor | en_linea | 0 | 0 | Dentro del montaje | falcon_carga, falcon_dragon, revuelo_dragon |
| 1 cofia | 2 actuador · 6 ligera · 4 sello | bastidor | 300 | 160 | Cuna y manifiesto | falcon_carga |
| 1 sonda | 1 actuador · 1 avanzado · 1 osmio · 1 vidrio | banco | 200 | 100 | Red de objetos | sensores, rv01 |
| 1 sensores | 1 conductor · 1 receptor · 1 sonda | banco | 160 | 100 | Red de objetos | descensor |
| 1 rv01 | 2 actuador · 1 antena · 1 bateria · 1 caja · 1 catalejo · 2 hoja_solar · 2 larguero · 6 rueda · 1 sonda | bastidor | 2.400 | 160 | Cuna y manifiesto | falcon_carga |
| 1 descensor | 4 actuador · 1 bateria · 1 caja · 1 cuna · 2 hoja_solar · 1 plato · 1 sensores · 1 toma | bastidor | 1.800 | 180 | Cuna y manifiesto | falcon_carga |
| 1 rampa | 1 actuador · 2 larguero · 3 ligera | banco | 120 | 90 | Red de objetos | Instalación o misión |
| 1 falcon_carga | 1 cofia · 1 descensor · 1 primera · 1 rv01 · 1 segunda | linea | 9.600 | 300 | Manifiesto | Instalación o misión |
| 1 paracaidas | 2 hilo · 3 lana | banco | 100 | 60 | Red de objetos | dragon |
| 1 dragon | 1 antena · 1 arnes · 2 asiento · 1 bateria · 1 caja · 2 filtro · 4 loseta · 1 mamparo · 4 panel · 6 paracaidas · 1 puerto · 8 sello · 1 tanque_gas · 2 vidrio | en_linea | 0 | 0 | Dentro del montaje | falcon_dragon |
| 1 tronco | 1 arnes · 1 bateria · 2 larguero · 1 radiador · 2 solar | en_linea | 0 | 0 | Dentro del montaje | falcon_dragon, revuelo_dragon |
| 1 envase | 1 chapa · 2 sello | banco | 80 | 60 | Red de objetos | maniobra, falcon_dragon |
| 1 falcon_dragon | 1 dragon · 4 envase · 1 primera · 1 segunda · 1 tronco | linea | 19.200 | 300 | Manifiesto | Instalación o misión |
| 1 revuelo_dragon | 2 filtro · 1 segunda · 1 tronco | linea | 8.400 | 300 | Manifiesto | Instalación o misión |

## Trajes y consumibles

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 casco_cabina | 1 basico · 1 hdpe · 2 sello · 2 vidrio | banco | 180 | 100 | Red de objetos | traje |
| 1 pecho | 1 arnes · 1 filtro · 2 hdpe · 1 scuba · 4 sello · 1 tableta | banco | 180 | 100 | Red de objetos | traje |
| 1 pantalon | 2 hdpe · 2 lana · 2 sello | banco | 150 | 80 | Red de objetos | traje |
| 1 botas | 2 chapa · 2 lana · 2 sello | banco | 120 | 80 | Red de objetos | traje |
| 1 traje | 1 botas · 1 casco_cabina · 1 pantalon · 1 pecho | obra | 0 | 0 | Formación física | traje_eva |
| 1 traje_eva | 1 avanzado · 4 manta · 1 oro · 2 piston · 2 reforzada · 2 sello · 1 tableta · 1 tanque_gas · 1 traje · 2 vidrio | bastidor | 400 | 180 | Cuna y manifiesto | iss_esclusa |
| 1 forro | 4 hdpe · 2 manta | banco | 180 | 90 | Red de objetos | Instalación o misión |

## Expedición lunar

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 tanque_aux | 2 actuador · 2 arnes · 1 caja · 4 cuaderna · 3 mamparo · 12 manta · 8 panel · 16 sello · 2 valvula | bastidor | 9.600 | 300 | Cuna y manifiesto | Instalación o misión |
| 1 cisterna | 1 arnes · 1 cuna · 4 manta · 2 tanque_fluido · 2 valvula | bastidor | 1.200 | 220 | Cuna y manifiesto | Instalación o misión |
| 1 capsula | 4 actuador · 1 antena · 2 arnes · 2 asiento · 1 bateria · 1 caja · 2 filtro · 4 larguero · 1 motor · 4 panel · 1 puerto · 8 sello · 1 tanque_gas · 2 ventana | bastidor | 7.200 | 240 | Cuna y manifiesto | Instalación o misión |
| 1 palet | 2 actuador · 1 arnes · 2 cuna · 4 larguero | bastidor | 360 | 150 | Cuna y manifiesto | Instalación o misión |
| 1 rueda | 2 aporte · 1 ligera | banco | 100 | 80 | Red de objetos | rv01, m01, r01, bogie |
| 1 toma | 1 basico · 1 cable · 1 sello | banco | 100 | 80 | Red de objetos | descensor, m01, garaje |
| 1 m01 | 1 acople · 3 actuador · 1 analizador · 1 antena · 1 banco_12 · 1 caja · 1 compactador · 4 cuaderna · 4 cubierta · 1 filtro · 8 hoja_solar · 2 larguero · 6 ligera · 1 litera · 1 paso · 1 percha · 6 rueda · 8 sello · 1 tanque_gas · 1 toma · 2 ventana | bastidor | 4.800 | 210 | Cuna y manifiesto | Instalación o misión |
| 1 r01 | 2 actuador · 1 antena · 1 arnes · 2 asiento · 1 avanzado · 1 bateria · 2 larguero · 4 rueda | bastidor | 1.800 | 140 | Cuna y manifiesto | prospector |
| 1 bandera | 2 celeste · 1 larguero · 1 ligera · 1 pepita · 3 tejido | banco | 120 | 60 | Red de objetos | Instalación o misión |
| 1 compactador | 1 avanzado · 1 carcasa · 2 ligera · 2 piston | banco | 200 | 100 | Red de objetos | m01, planta |
| 1 placa | 4 regolito | compactador | 100 | 80 | Red de objetos | cimiento |
| 1 cimiento | 1 cuaderna · 4 placa | obra | 0 | 0 | Formación física | Instalación o misión |

## Colonia y flota

| Salida | Insumos | Proceso | Ticks | FE/t | Automatización | Se usa en |
|---|---|---|---:|---:|---|---|
| 1 bastidor_lunar | 4 actuador · 1 arnes · 4 cuaderna · 4 larguero | bastidor | 420 | 180 | Cuna y manifiesto | modulo, red_lunar, garaje, planta |
| 1 acople | 1 ligera · 1 puerto · 2 sello · 1 tejido | bastidor | 220 | 150 | Cuna y manifiesto | m01, modulo, nodo_lunar, garaje, planta |
| 1 bogie | 1 actuador · 2 larguero · 4 rueda | bastidor | 300 | 160 | Cuna y manifiesto | tractor |
| 1 modulo | 2 acople · 1 bastidor_lunar · 1 casco | bastidor | 600 | 200 | Cuna y manifiesto | nodo_lunar, radio_lunar, huerta, habitat_lunar, lab_lunar, taller_lunar |
| 1 nodo_lunar | 4 acople · 1 bateria · 2 filtro · 2 litera · 1 modulo · 2 puerta · 1 radiador · 2 tanque_gas · 1 ventilador | bastidor | 1.200 | 210 | Cuna y manifiesto | Instalación o misión |
| 1 red_lunar | 4 ala · 10 banco_12 · 1 bastidor_lunar · 16 cable | bastidor | 1.200 | 240 | Cuna y manifiesto | Instalación o misión |
| 1 radio_lunar | 1 bateria · 2 elite · 1 escritorio · 1 memoria · 1 modulo · 1 plato | bastidor | 800 | 180 | Cuna y manifiesto | Instalación o misión |
| 1 bandeja | 1 revestimiento · 2 tejido | banco | 100 | 70 | Red de objetos | huerta |
| 1 luz | 1 redstone · 1 vidrio | banco | 90 | 70 | Red de objetos | huerta |
| 1 nutrientes | 4 harina_hueso · 1 sustrato | banco | 80 | 60 | Red de objetos | huerta |
| 4 fibra | 2 regolito | compactador | 100 | 80 | Red de objetos | raices |
| 1 raices | 1 fibra · 1 sustrato | banco | 60 | 40 | Red de objetos | Instalación o misión |
| 1 huerta | 8 bandeja · 2 bomba · 1 elite · 4 luz · 1 modulo · 1 nutrientes · 8 semillas · 1 tanque_fluido · 2 tanque_gas · 1 ventilador | bastidor | 1.000 | 220 | Cuna y manifiesto | Instalación o misión |
| 1 garaje | 1 acople · 4 actuador · 2 arnes · 1 bastidor_lunar · 1 caja · 1 estante · 8 ligera · 2 puerta · 2 toma | bastidor | 900 | 220 | Cuna y manifiesto | Instalación o misión |
| 1 tractor | 2 actuador · 1 antena · 1 arnes · 1 asiento · 2 bateria · 2 bogie · 1 caja | bastidor | 2.200 | 180 | Cuna y manifiesto | excavadora, camion |
| 1 excavadora | 1 brazo · 2 cabezal · 1 estante · 1 tractor | bastidor | 2.800 | 210 | Cuna y manifiesto | Instalación o misión |
| 1 camion | 2 actuador · 4 estante · 1 puerta · 1 tractor | bastidor | 2.400 | 180 | Cuna y manifiesto | Instalación o misión |
| 1 prospector | 1 escaner · 1 r01 | bastidor | 1.800 | 170 | Cuna y manifiesto | Instalación o misión |
| 1 fundidor_hielo | 1 caja · 1 conductor · 4 revestimiento · 1 tanque_fluido | bastidor | 360 | 150 | Cuna y manifiesto | planta |
| 1 planta | 1 acople · 1 bastidor_lunar · 1 caja · 1 compactador · 2 estante · 1 fundidor_hielo | bastidor | 900 | 180 | Cuna y manifiesto | Instalación o misión |
| 1 habitat_lunar | 2 armario · 1 litera · 1 modulo · 1 ventana · 1 ventilador | bastidor | 600 | 180 | Cuna y manifiesto | Instalación o misión |
| 1 lab_lunar | 1 analizador · 1 escritorio · 1 modulo · 1 ventana | bastidor | 600 | 200 | Cuna y manifiesto | Instalación o misión |
| 1 taller_lunar | 1 banco · 1 modulo · 1 percha · 1 revision | bastidor | 600 | 200 | Cuna y manifiesto | Instalación o misión |
| 250 agua_lunar_mb | 1 hielo_lunar | fundidor | 100 | 80 | Red de objetos | Instalación o misión |

## Insumos de partida

| Clave | Identificador |
|---|---|
| acero | mekanism:ingot_steel |
| osmio | mekanism:ingot_osmium |
| basico | mekanism:basic_control_circuit |
| avanzado | mekanism:advanced_control_circuit |
| elite | mekanism:elite_control_circuit |
| definitivo | mekanism:ultimate_control_circuit |
| infundida | mekanism:alloy_infused |
| reforzada | mekanism:alloy_reinforced |
| atomica | mekanism:alloy_atomic |
| polvo_obsidiana | mekanism:dust_refined_obsidian |
| carcasa | mekanism:steel_casing |
| hdpe | mekanism:hdpe_sheet |
| tableta | mekanism:energy_tablet |
| sustrato | mekanism:substrate |
| carbon_enriquecido | mekanism:enriched_carbon |
| cable | mekanism:basic_universal_cable |
| tubo_liquido | mekanism:basic_mechanical_pipe |
| tubo_gas | mekanism:basic_pressurized_tube |
| transportador | mekanism:basic_logistical_transporter |
| conductor | mekanism:basic_thermodynamic_conductor |
| tanque_fluido | mekanism:elite_fluid_tank |
| tanque_gas | mekanism:advanced_chemical_tank |
| valvula | mekanism:dynamic_valve |
| electrolizador | mekanism:electrolytic_separator |
| bomba | mekanism:electric_pump |
| scuba | mekanism:scuba_tank |
| solar | mekanismgenerators:solar_panel |
| h2 | mekanism:hydrogen |
| agua_mb | minecraft:water |
| barrotes | minecraft:iron_bars |
| cobre | minecraft:copper_ingot |
| oro | minecraft:gold_ingot |
| pepita | minecraft:gold_nugget |
| piston | minecraft:piston |
| mesa_de_trabajo | minecraft:crafting_table |
| tolva | minecraft:hopper |
| lampara | minecraft:redstone_lamp |
| comparador | minecraft:comparator |
| slime | minecraft:slime_ball |
| vidrio | minecraft:glass |
| hilo | minecraft:string |
| lana | minecraft:white_wool |
| ladrillo_negro | minecraft:polished_blackstone_bricks |
| cuarzo | minecraft:quartz |
| ladrillo_nether | minecraft:nether_brick |
| catalejo | minecraft:spyglass |
| cristal_amatista | minecraft:amethyst_shard |
| arcilla | minecraft:clay_ball |
| celeste | minecraft:light_blue_dye |
| redstone | minecraft:redstone |
| harina_hueso | minecraft:bone_meal |
| semillas | minecraft:wheat_seeds |
| blanco | minecraft:white_dye |
| regolito | mekorbital:lunar_regolith |
| hielo_lunar | mekorbital:ice_rich_regolith |
