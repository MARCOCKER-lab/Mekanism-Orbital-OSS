## El primer amanecer

Entrá por la esclusa sur de M-01. En los campamentos nuevos, el **Control de colonia** está de frente, contra la pared del fondo. Abrí **Proyectos → Noche lunar → Reservas**. Antes de salir a explorar, fijate si la marca roja del primer faltante aparece antes que la blanca de la primera luz en un puesto.

### Cuánto aguanta la base

En **Tripulación**, elegí cuántas personas van a pasar la noche adentro. La proyección incluye a quienes ya están en la Luna. Muestra el **mínimo de energía** previsto durante la noche y cuánto oxígeno, filtrado y agua quedaría al amanecer. Hacé la cuenta antes de confiar en una entrega pendiente o en el ahorro automático de emergencia.

| Situación al anochecer | Consumo nocturno | Energía para 40 min | Energía para 14 días de Minecraft |
|---|---:|---:|---:|
| M-01 sola | 80 FE/t | 3,84 MFE | 26,88 MFE |
| Colonia permanente | 120 FE/t | 5,76 MFE | 40,32 MFE |
| Colonia permanente con huerta encendida | 200 FE/t | 9,60 MFE | 67,20 MFE |

Estos valores suponen que no entra energía ni hay otros consumos. La noche predeterminada dura 40 minutos. Con `longNight = true` en la sección `[moon]` de `serverconfig/mekorbital-server.toml` del mundo, dura 4 h 40 min a 20 ticks por segundo. Dormir en la Tierra deja intacto el reloj lunar.

- **M-01 sola y llena** alcanza para 12 min 30 s de consumo normal. Podés alimentar el control con FE y oxígeno gaseoso de Mekanism. Poné filtros en **Depósito**. Cada uno suma 1.800 segundos de filtrado para una persona o 900 para dos. Para una noche larga, con las reservas iniciales y una persona sin reciclaje, necesitás 4.800 mB adicionales de O₂ y dos filtros de repuesto, además de la energía.
- **Refugio → Reservar** separa del suministro común hasta 240.000 FE, 300 mB de O₂ y 300 segundos de filtro. Volvé al núcleo si aparece la alarma. Con el casco sellado, la reserva llena da 5 minutos para una persona o 2 min 30 s para dos. Revisá el pronóstico después de apartarla.
- En **Reservas → Reposo**, elegí **sin gente** para hibernar al irse de la Luna el último integrante, o **sin conexión** para mantener la colonia activa hasta que se desconecte todo el equipo. La hibernación conserva los suministros y detiene el cultivo.

### Llevar luz desde el este

1. Colocá un **Banco de energía** de tu equipo a 6 bloques o menos del centro de M-01. Podés ponerlo afuera, sin perforar la pared. En el banco de integración, convertí un **Ala** en cuatro **Alas solares**.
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
