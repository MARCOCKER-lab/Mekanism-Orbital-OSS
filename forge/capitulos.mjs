// Node 24. Montaje local de las capturas de Studio a 1280 × 720.
// node capitulos.mjs falcon falcon-film.mp4 "Falcon 9.mp4"
// También admite iss, dragon y luna. Para material muestreado cada 12 cuadros,
// agregá --previa. Para un corte a 24 fps, agregá --desde=segundos-del-original.
// El reloj de cada guion es el del MP4 terminado. Studio ya resume los procesos
// del juego. Sólo se corrige la velocidad de las previas, nunca la del rodaje final.
import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs';
import { basename, dirname, join, resolve } from 'node:path';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';

const [nombre, bruto, final, prueba, extra] = process.argv.slice(2);
const previa = prueba === '--previa', corte = /^--desde=\d+(\.\d+)?$/.test(prueba);
if (!['falcon','iss','dragon','luna'].includes(nombre) || !bruto || !final || extra
    || (prueba && !previa && !corte))
    throw Error('Uso: node capitulos.mjs falcon|iss|dragon|luna crudo.mp4 final.mp4 [--previa | --desde=segundos]');
const entrada = resolve(bruto), salida = resolve(final);
if (entrada.toLowerCase() === salida.toLowerCase()) throw Error('Elegí una salida distinta del crudo.');
const fps = previa ? 2 : 24, hz = 48000;
const desde = corte ? Math.round(Number(prueba.split('=')[1])*fps)/fps : 0;
const streamer = 'C:\\Program Files\\Virtual Desktop Streamer\\ffmpeg.exe';
const ffmpeg = process.env.FFMPEG || (existsSync(streamer) ? streamer : 'ffmpeg');
const ffprobe = process.env.FFPROBE || ffmpeg.replace(/ffmpeg(\.exe)?$/i,'ffprobe$1');
const recursos = fileURLToPath(new URL('./src/main/resources/',import.meta.url));

// Misma tabla que usa el controlador. Los tiempos de receta suponen 20 ticks/s.
function receta(id) {
    const fila = readFileSync(join(recursos,'orbital','taller.txt'),'utf8')
        .split(/\r?\n/).find(s=>s.startsWith(id+'|'));
    if (!fila) throw Error('Falta la receta de '+id);
    const [, , ticks, consumo, piezas] = fila.split('|');
    const datos = { minutos:Number(ticks)/1200, consumo:Number(consumo) };
    for (const pieza of piezas.split(' ')) {
        const [tipo,n=1] = pieza.split('*');
        datos[tipo] = Number(n);
    }
    return datos;
}

// Las divisiones también son puntos de navegación en el contenedor MP4.
// Los zócalos respetan las zonas reservadas a los menús y al visor de cada toma.
const episodios = {
    falcon: {
        titulo:'Falcon 9', bajada:'De la línea de montaje a la órbita', duracion:76,
        nota:'Montaje acelerado. La cuenta dura 30 segundos en el juego. El despliegue orbital es una visualización con modelos del mod.',
        puntos:[[0,'Línea Falcon y cofia'],[8,'Control de lanzamiento'],[12,'Primera etapa y soldadura'],
            [23,'Segunda etapa y carga'],[30,'Traslado e izado'],[39,'Cuenta regresiva'],
            [45,'Encendido y ascenso'],[56,'Separación y apertura de la cofia'],[66,'Despliegue del satélite']],
        rotular({placa, aviso, cuenta}) {
            const cofia = receta('cofia'), falcon = receta('falcon_carga');
            placa(4,8,'Cofia  /  Banco con bastidor',cofia.ligera+' placas ligeras, '+cofia.sello+' juntas y '+cofia.actuador+' actuadores.');
            placa(8,12,'Control de lanzamiento','Revisá las piezas de Falcon 9 y pulsá «Iniciar».',
                falcon.minutos+' MIN  /  '+falcon.consumo+' FE/t');
            aviso(4,39,'MONTAJE ACELERADO');
            placa(12,17,'Primera etapa','El carro alinea los cuatro tramos sobre los rieles.');
            placa(17,22.65,'Soldadura circular','El cabezal recorre cada junta hasta cerrar la vuelta.');
            placa(23,26,'Segunda etapa','Se acopla a la primera etapa.');
            placa(26,30,'Carga útil','La cofia se cierra alrededor del satélite.');
            placa(30,33,'Traslado','El carro avanza hacia la plataforma.');
            placa(33,38.8,'Izado','El erector levanta el conjunto hasta dejarlo vertical.');
            placa(39,45,'Misión sin piloto','Alejate más de 21 bloques del eje antes del encendido.','CUENTA RESUMIDA  /  30 s');
            cuenta(45);
            // Despegue completo sin gráficos. La vista orbital es una puesta en escena.
            aviso(56,75.45,'VISUALIZACIÓN ORBITAL');
            placa(56,61,'Separación','La primera etapa inicia su regreso a la Tierra.');
            placa(61,66,'Apertura de la cofia','Las dos mitades se apartan de la carga.');
            placa(66,71,'Liberación','El satélite se aleja de la segunda etapa.');
            placa(71,75.54,'Satélite de pulso de luz','Los paneles solares terminan de desplegarse.');
        },
        mezclar:falcon
    },
    iss: {
        titulo:'ISS', bajada:'Una estación, módulo por módulo', duracion:92,
        nota:'Construcción resumida por etapas. Cada módulo requiere un vuelo de carga de Falcon 9 en supervivencia.',
        puntos:[[0,'Núcleo y terminal'],[12,'Nodo y energía'],[23,'Soporte vital y dormitorios'],
            [31,'Ampliaciones'],[45,'Compuerta del nodo'],[52,'Reciclaje, laboratorio y radio'],
            [67,'Literas'],[73,'Esclusa y salida al exterior'],[84,'La Tierra desde la cúpula']],
        rotular({placa, aviso}) {
            placa(6,12,'Visita de prueba','El núcleo todavía no tiene soporte vital.');
            aviso(12,39,'CONSTRUCCIÓN RESUMIDA');
            placa(12,17,'Nodo sur','Cada vuelo de Falcon 9 trae un módulo de la estación.');
            placa(17,23,'Energía','Las alas solares y los radiadores se extienden sobre la viga.');
            placa(23,29,'Soporte vital','Primero llega Reciclaje. Después, los dos dormitorios.');
            placa(29,33,'Esclusa y radio','La esclusa completa los siete módulos básicos.');
            placa(33,39,'Ampliaciones','A la radio se suman el laboratorio, la cúpula y el muelle.');
            placa(39,44.7,'Estado de la estación','/mek orbital estacion');
            placa(45,51.75,'Paso entre módulos','Hacé clic derecho en el mando del marco para abrir.');
            placa(52,57,'Reciclador','Elegí «Revisar circuito» para ver las reservas.');
            placa(57,62,'Laboratorio','El laboratorio queda al oeste de Reciclaje.');
            placa(62,67,'Telecomunicaciones','El puesto de radio está al norte de Reciclaje.');
            placa(67,73,'Dormitorios  /  Recarga de O₂','Con las manos vacías, usá Mayús + clic derecho en la litera.','4 LITERAS POR MÓDULO');
            placa(73,78,'Esclusa','Elegí «Comprobar traje» antes de salir al vacío.');
            placa(78,80.98,'Exterior','Clic derecho en el pasamanos.');
            // 81–84 s deja a la vista el HUD EVA y el cable de anclaje.
            placa(84,88.89,'Cúpula','Desde el nodo, seguí hacia el sur para ver la Tierra.');
        },
        mezclar:iss
    },
    dragon: {
        titulo:'Dragon', bajada:'Viaje a la ISS y regreso a la Tierra', duracion:84,
        nota:'Viaje tripulado resumido. El embarque, la aproximación a la ISS y el regreso están acelerados.',
        puntos:[[0,'Plataforma y embarque'],[11,'Pasarela y cabina'],[19,'Repliegue y despegue'],
            [31,'Separación y cono de proa'],[37,'Aproximación y acople a la ISS'],[48,'Estación y embarque de vuelta'],
            [56,'Desacople y separación del tronco'],[64,'Frenado y reentrada'],[71,'Paracaídas'],[78,'Amerizaje']],
        rotular({placa, aviso}) {
            aviso(.45,21.88,'VIAJE ACELERADO');
            placa(4,11,'Embarque','La torre te lleva a Dragon durante la cuenta regresiva.','CUENTA TOTAL  /  30 s');
            placa(11,15,'Pasarela','Cruzás el brazo de acceso hacia la cápsula.');
            placa(15,19,'Cabina','La escotilla se sella antes del despegue.');
            placa(19,22,'Repliegue del brazo','La pasarela se aparta de Dragon.');
            placa(31,36.83,'Dragon en órbita','La cápsula se separa y abre el cono del puerto de acople.');
            placa(37,43.95,'Aproximación','Dragon reduce la velocidad al acercarse al puerto norte.');
            placa(44,48,'Acople','Tras el contacto, se cierran los seguros.');
            placa(48,50.5,'Terminal del núcleo','Elegí «Volver a Tierra» para abrir la escotilla.');
            placa(50.5,53.5,'Escotilla norte','Hacé clic derecho en la escotilla para subir.');
            placa(53.5,56,'A bordo','Tenés 15 s para cancelar con la tecla de agacharte.','TIEMPO ACELERADO  ×6');
            aviso(56,79.85,'REGRESO ACELERADO');
            placa(56,60,'Desacople','La cápsula se aleja de la estación.');
            placa(60,64,'Separación del tronco','El escudo térmico queda al descubierto.');
            placa(64,70.85,'Frenado y reentrada','Tras el frenado, Dragon cierra el cono y entra en la atmósfera.');
            placa(71,74,'Paracaídas auxiliares','Dos paracaídas estabilizan la cápsula.');
            placa(74,78,'Paracaídas principales','Los cuatro principales frenan el descenso.');
            placa(80.4,83.52,'Amerizaje','Al bajar a la orilla, Dragon queda a flote.');
        },
        mezclar:dragon
    },
    luna: {
        titulo:'Starship', bajada:'De la Tierra a la Luna y de vuelta', duracion:136,
        nota:'Vuelo resumido. La M-01 y el R-01 opcional viajan juntos. Las ampliaciones, el RV-01 y la flota industrial llegan en otros vuelos.',
        puntos:[[0,'Despegue y cabina'],[13,'Órbita y separación de Super Heavy'],[26,'Frenado lunar y patas'],
            [40,'Aproximación y alunizaje'],[52,'Despliegue de la M-01'],[62,'Esclusa'],
            [72,'Base y ampliaciones'],[83,'RV-01 y R-01'],[97,'Flota de trabajo'],
            [106,'Regreso desde la Luna'],[118,'Frenado en la Tierra'],[123,'Captura y apoyo en la plataforma']],
        rotular({placa, aviso}) {
            // La cabina queda libre de rótulos. La separación dura 40 ticks reales.
            aviso(10,18.2,'VIAJE ACELERADO');
            placa(10,13,'Primera expedición','Filtro, base M-01 y un R-01 opcional.');
            placa(13,18.25,'Órbita terrestre','Starship llega a órbita con Super Heavy acoplado.');
            placa(18.25,20.25,'Separación de etapas','Super Heavy se desprende.');
            placa(20.25,26,'Encendido de Starship','Los motores de la nave la impulsan hacia la Luna.');
            aviso(21.5,39.8,'VIAJE ACELERADO');
            placa(26,33,'Frenado lunar','Los motores reducen la velocidad de descenso.');
            placa(33,36.7,'Válvulas de maniobra','Las válvulas del casco liberan pulsos de gas caliente.');
            placa(36.7,39.85,'Aproximación','Las patas se despliegan antes del descenso vertical.');
            placa(53,57,'Alunizaje','Buscá la consola de vuelo al pie de la rampa.');
            placa(57,62,'Base móvil','Desplegá M-01. Buscá la baliza y entrá por la esclusa sur.');
            placa(62,66,'Esclusa','Hacé clic derecho y avanzá al centro.');
            placa(66,72,'Ajuste de presión','Esperá a que se abra la segunda puerta.','LIMPIEZA  2 s  /  PRESIÓN  3 s');
            placa(72,77,'Control de colonia','El teclado frente a la entrada abre los proyectos de M-01.');
            placa(77,83,'Ampliaciones','Cada ampliación llega en otro vuelo de carga.');
            aviso(83,89.8,'MISIÓN FALCON 9');
            aviso(97,105.8,'OTRAS MISIONES');
            placa(83,90,'RV-01  /  Rover científico','El rover viaja en Falcon 9 y recoge muestras a distancia.');
            placa(90,97,'R-01  /  Auto biplaza','Si lo cargaste con la M-01, sale de su plaza al este.');
            placa(97,104.8,'Flota de trabajo','La excavadora y el camión llegan en vuelos separados.');
            placa(106,112.92,'Regreso','En la consola de la rampa elegí «Volver en Starship».');
            aviso(106,135.45,'REGRESO ACELERADO');
            placa(113,118,'Ascenso lunar','Starship vuelve a la Tierra sin Super Heavy.');
            placa(118,123,'Plataforma de origen','Los motores frenan la nave antes de la captura.');
            // Dejar despejado el contacto de los pernos con los brazos a los 127,33 s.
            placa(130,135.5,'Recuperación','Los brazos apoyan la nave y se pliegan sobre las columnas.');
        },
        mezclar:luna
    }
};

// Cada llamada usa el reloj de la toma, no el de la cámara ni el de la máquina.
// fx(segundo, OGG, dB, paneo, tono, límite en s, salida en s, entrada en s).
function falcon({fx, ambiente, encender, pulsos}) {
    ambiente(0,45,-15);
    fx(.16,'motor',2,.2,.83);
    fx(2.32,'scan',4,-.1);
    fx(4,'cycle',6,-.2);
    fx(6.62,'motor',2,.16,1.36);
    fx(7.78,'lock',6,.18);
    fx(8.1,'click',4);
    fx(10.5,'click',6);
    fx(10.66,'motor',3,-.2,1.15);
    fx(12,'winch',5,.23,.92);
    fx(14.47,'motor',5,-.23,.9);
    fx(16.92,'lock',5,-.25);
    for (const i of [0,1,2]) fx(17+2*i,'weld',7,(i-1)*.24,.96+.02*i);
    fx(22.83,'winch',3,.24,1.28);
    fx(23.98,'motor',3,-.28,1.12);
    fx(25.67,'lock',6,.12,.86);
    fx(26,'motor',5,.21,1.12);
    fx(27.8,'winch',3,-.12,1.55,2,.12);
    fx(29.8,'lock',6,.06,1.12);
    fx(30,'winch',4,.17,1.19);
    fx(31.37,'motor',2,-.1,1.38);
    fx(32.85,'lock',5,.08,.92);
    fx(33,'winch',5,-.24,.64);
    fx(36.41,'motor',3,.2,.87);
    fx(38,'lock',6,-.13,.82);
    fx(39,'countdown',4);
    fx(39.09,'motor',2,-.24,.93);
    fx(39+23/9,'vent',0,.24,.86,3.44,.28);
    pulsos(45);
    encender(45,true,56);
    // El despliegue se oye a través de telemetría. No prolongar el rugido en el vacío.
    ambiente(55.3,76,-24);
    fx(57.5,'lock',.5,-.21,.85);
    fx(57.58,'vent',-12,.2,1.32);
    fx(59.3,'thrust',-18,.07,1.09,6.6,.39,.29);
    fx(62,'open',-.5,.19,.81);
    fx(62.07,'open',-4,-.24,.92);
    fx(67,'lock',2,-.11,1.12);
    fx(67.18,'radio',2,.13,.91);
    fx(72.5,'scan',4,.21);
}

function iss({fx, ambiente}) {
    ambiente(0,92,-21);
    ambiente(5.57,12.3,-9);
    fx(.48,'radio',1,.12,.96);
    fx(8.52,'scan',3,-.24);
    fx(13,'lock',1,.13,.83);
    fx(18,'winch',-6,-.24,.87);
    fx(18.41,'motor',-3,.26,.76);
    // Marcas discretas de acople. El nivel y la posición siguen cada lado del nodo.
    for (const [t,pan,pitch] of [[23,-.32,.87],[25,-.22,1.04],[27,.22,1.04],[29,.32,.87],
        [31,-.18,1.1],[33,-.35,.86],[35,.03,1.05],[37,.31,.82]])
        fx(t,'lock',.5,pan,pitch);
    fx(31.25,'radio',1,-.18);
    fx(39.12,'scan',3,.17);
    ambiente(44.55,78.39,-8);
    fx(47,'click',6,-.13);
    fx(47,'open',6,.09,1.36,.78);
    fx(47.75,'lock',5,.12);
    fx(52,'motor',-4,-.34,.77);
    fx(54,'click',6);
    fx(54.26,'scan',3);
    fx(58.8,'scan',2,.15,.82);
    fx(62.33,'radio',5,-.12);
    fx(65.48,'radio',1,.2,.88);
    fx(68,'cabin',-13,-.36,1.16,5,.81,.8);
    fx(69,'click',5);
    fx(69.1,'vent',-3,-.2,1.36,1.83,.37);
    fx(75,'click',6);
    fx(75.21,'scan',3);
    fx(78,'vent',0,.23,1.23,1.54,.36);
    fx(79.5,'click',6,.17);
    fx(79.59,'lock',3,.25,1.15);
    fx(83.9,'vent',-2,-.25,1.17,2.46,.57);
    ambiente(84,89.42,-10);
    fx(89.21,'radio',.5,.09);
}

function dragon({fx, ambiente, encender}) {
    ambiente(0,22,-15);
    fx(.41,'scan',3,-.17);
    fx(1.89,'vent',-3,.24,.93);
    fx(4,'click',6,0,1.06);
    fx(4.1,'countdown',3);
    fx(7,'lock',5,-.2);
    fx(7.2,'vent',1,.21);
    fx(7.27,'thrust',-12,0,1.30,3.69,.24,.25);
    fx(11,'lock',6,-.08);
    ambiente(14.6,22.2,-6);
    fx(19,'lock',5,-.15);
    fx(19.1,'vent',1,.23);
    fx(19.33,'winch',-2,-.2,1.32);
    // DragonFilm acorta la cuenta en el segundo 22. El brazo se repliega
    // entre los ticks -205 y -120. La toma salta de T−6 al encendido.
    for (const n of [10,9,8,7]) fx(19+(205-20*n)*3/85,'count_tick',.5);
    fx(22,'lock',.5,-.17);
    encender(22,true,31.5);
    ambiente(30.84,67.42,-20);
    fx(32,'lock',1,.19,.82);
    fx(34,'motor',2,-.16,.76);
    fx(36.8,'lock',3,-.12);
    ambiente(39.53,48.15,-7);
    fx(40.6,'thrust',-10,0,1.23,2.1,.43,.22);
    fx(44.05,'thrust',-11,0,1.23,1.91,.53,.23);
    fx(46.5,'lock',5,-.19);
    fx(47.4,'lock',6,.19);
    ambiente(47.93,56.31,-7);
    fx(50.41,'click',5,-.15);
    fx(50.52,'lock',4,-.18);
    fx(50.75,'vent',1,.15,1,1.33,.33);
    fx(52.5,'click',5,.08);
    fx(53.5,'lock',3,-.14);
    fx(55.6,'lock',5,-.12);
    fx(56,'open',3,.2,.88);
    fx(56.4,'vent',-4,-.23,1.45);
    fx(59,'vent',-5,.19,1.45);
    fx(61,'lock',3,-.15,.72);
    fx(64,'vent',-4,.2,.64,2.68,.4);
    fx(64,'thrust',-4,.04,1.12,1.45,.29,.19);
    fx(65.5,'motor',1,-.21,.96,.57,.1);
    fx(66,'lock',4,-.2,.92);
    fx(66.4,'thrust',-3,.08,1.44,5.27,.76,1.25);
    ambiente(66.74,84,-10);
    // Apertura de las velas y contacto con el agua, con efectos del addon.
    for (const [t,tono] of [[71,.91],[74,.72]]) {
        fx(t,'lock',4,-.19,tono);
        fx(t+.17,'open',4,.18,tono);
        fx(t+.27,'vent',0,-.16,1.12,2.75,.68);
    }
    fx(77.03,'vent',-9,.18,.93);
    fx(80,'settle',4,0,.82);
    fx(80.02,'vent',2,-.27,1.2,1.75,.66);
    fx(80.08,'vent',1,.27,1.09,1.87,.65);
    fx(81.08,'radio',5);
    fx(81.8,'open',4,-.16,1.23);
}

function luna({fx, ambiente, encender}) {
    // Encendido original de Starship. No alterar el tono ni la separación de 3,2 s.
    // Super Heavy corta en el tick 1090. El desacople ocurre en 1140 y el encendido en 1180.
    encender(0,false,17.375);
    ambiente(6.84,10.18,-7);
    fx(6.85,'thrust',-5,0,.96,3.58,.47,.34);
    ambiente(9.81,50.47,-22);
    fx(18.25,'lock',2,-.21,.78);
    fx(18.35,'vent',-9,.22,1.14);
    fx(20.25,'thrust',-5,.11,1.07,5.56,.29,1.15);
    fx(22.12,'radio',2,.11,.96);
    fx(26,'thrust',-9,.09,1.02,7.6,1.33,1.15);
    fx(33.19,'motor',-4,-.21,.77);
    fx(33.41,'motor',-4,.21,.82);
    fx(36.18,'lock',.7,-.19,.89);
    fx(36.26,'lock',.7,.19,.89);
    ambiente(39.66,45.53,-8);
    fx(39.74,'thrust',-5,.08,.85,5.65,.57,.58);
    fx(44.8,'thrust',-8,-.08,1.09,5.2,.46,.29);
    fx(50,'settle',4,0,.82);
    fx(50.77,'motor',.5,-.2,.96);
    ambiente(50,64.8,-19);
    fx(52.95,'lock',2,-.2,.9);
    fx(57.88,'click',5);
    fx(58,'settle',2,.14,.89);
    fx(58.98,'scan',1,.2);
    // Esclusa de la M-01. Mismos tonos y lapsos que Airlock.enter al ingresar.
    fx(63,'open',5,-.16,1.06);
    fx(64,'lock',4,-.12,.95);
    fx(64,'cycle',6,.13,1.35);
    fx(66,'vent',3,.21,1.12);
    fx(69,'open',5,-.16,1.06);
    fx(71,'lock',5,.16,.95);
    ambiente(65.96,77.5,-8);
    fx(73.77,'scan',2,.13);
    ambiente(76.73,118.32,-21);
    fx(78.53,'radio',2,-.17);
    fx(84.29,'motor',-1,.24,.84);
    fx(86.94,'scan',3,-.1);
    fx(90.23,'motor',-1,-.19,.78);
    fx(92.82,'motor',-2,.13,1.05);
    fx(94.84,'motor',-1,.28,.87);
    fx(98.1,'winch',-2,-.21,.82);
    fx(102.12,'motor',-1,.2,.71);
    fx(106.33,'winch',1,-.13,1.6,1.5,.08,.22);
    fx(108,'lock',2,.11,.93);
    fx(108.2,'motor',3,-.13);
    fx(108.46,'thrust',-6,.05,.88,7.9,.84,.8);
    fx(109.33,'motor',.8,.16,.79);
    fx(114.6,'radio',2,.17,.94);
    // El reloj de recuperación pasa por 1800, 2070, 2340 y 2540 en los
    // segundos 118, 123, 132 y 136. Ajustar los tornos y el frenado a los cortes.
    const reloj = t => t<2070 ? 118+(t-1800)/54 : t<2340 ? 123+(t-2070)/30 : 132+(t-2340)/60;
    const torno = (a,b) => fx(reloj(a),'winch',4,-.23,3.5/(reloj(b)-reloj(a)));
    ambiente(117.78,136,-16);
    fx(reloj(1920),'descent',1,0,14/(reloj(2200)-reloj(1920)));
    torno(1930,2060);
    fx(reloj(2060),'lock',5,-.23,.87);
    torno(2110,2190);
    fx(reloj(2190),'lock',5,-.23,1.08);
    fx(reloj(2200),'capture',3);
    fx(reloj(2212),'lock',3,-.23,.78);
    torno(2250,2320);
    fx(reloj(2320),'settle',4,0,.88);
    fx(reloj(2352),'open',3,-.23,1.45);
    fx(reloj(2372),'winch',2,-.23,1.84,1,.2);
    fx(reloj(2422),'lock',4,-.23,1.12);
    torno(2422,2520);
    fx(reloj(2520),'lock',-2,-.23,.9);
}

const episodio = episodios[nombre];
const segundos = episodio.duracion;
const muestras = t => Math.round(hz*t);

function ejecutar(programa,args,opciones={}) {
    const res = spawnSync(programa,args,{windowsHide:true,maxBuffer:16*1024*1024,...opciones});
    if (res.error) throw res.error;
    if (res.status!==0) throw Error(basename(programa)+' '+(res.stderr || res.signal || res.status));
    return res.stdout;
}

function mezclar(hasta) {
    const pcm = new Float32Array((muestras(hasta)-muestras(desde))*2);
    const clips = new Map();
    function obtener(id) {
        if (!clips.has(id)) {
            const archivo = join(recursos,'assets','mekorbital','sounds',id+'.ogg');
            const data = ejecutar(ffmpeg,['-nostdin','-v','error','-threads','1','-i',archivo,
                '-ar',String(hz),'-ac','1','-f','f32le','pipe:1']);
            clips.set(id,new Float32Array(data.buffer,data.byteOffset,data.byteLength/4));
        }
        return clips.get(id);
    }
    function fx(t,id,db=4,pan=0,tono=1,limite=Infinity,bajada=.03,subida=0,bucle=false) {
        if (t>=hasta || t+limite<=desde) return;
        const clip = obtener(id), offset = muestras(t)-muestras(desde);
        const n = bucle ? muestras(limite) : Math.min(muestras(limite),Math.floor((clip.length-1)/tono));
        const fin = Math.min(n,pcm.length/2-offset);
        const izq = 10**(db/20)*Math.sqrt(1-pan), der = 10**(db/20)*Math.sqrt(1+pan);
        const entrada = Math.max(1,muestras(subida)), salida = Math.max(1,muestras(bajada));
        for (let i=Math.max(0,-offset); i<fin; i++) {
            const fase = bucle ? (i*tono)%clip.length : i*tono;
            const k = Math.floor(fase), sig = k+1===clip.length ? 0 : k+1;
            const envolvente = Math.min(1,(i+1)/entrada,(n-i)/salida);
            const valor = (clip[k]+(clip[sig]-clip[k])*(fase-k))*envolvente;
            pcm[2*(i+offset)] += valor*izq;
            pcm[2*(i+offset)+1] += valor*der;
        }
    }
    // Los dos ventiladores son el bucle de cabina del juego a velocidades distintas.
    // Sus fundidos unen planos sin trasladar el ruido de la plataforma al exterior.
    function ambiente(a,b,db) {
        fx(a,'cabin',db-2,-.52,.94,b-a,.55,.53,true);
        fx(a+.1,'cabin',db-5,.58,1.04,b-a-.1,.53,.66,true);
    }
    function pulsos(t) {
        for (let i=0;i<3;i++) fx(t-3+i,'count_final',6,0,2**(i/12));
    }
    function encender(t,ligero,fin) {
        fx(t,'start',1.5,0,ligero?1.12:1);
        fx(t+3.2,'engine',2,0,ligero?1.14:1,fin-t-3.2,1.3);
    }
    episodio.mezclar({fx,ambiente,pulsos,encender});
    // En la estación sólo hay controles y ventilación. Darles margen para
    // oírse al mismo volumen de reproducción que en los episodios con despegue.
    const nivel = nombre==='iss' ? 1.94 : 1.3;
    let pico = 0, energia = 0;
    for (let i=0; i<pcm.length; i+=2) {
        const t = desde+i/(2*hz);
        // El primer cuadro lunar ya es el encendido. Conservar íntegro el ataque.
        const rampa = Math.min(1,nombre==='luna'?1:t/.28,(segundos-t)/.89);
        for (let j=i; j<=i+1; j++) {
            pcm[j] = .92*Math.tanh(pcm[j]*nivel*rampa/.92);
            energia += pcm[j]*pcm[j];
            pico = Math.max(pico,Math.abs(pcm[j]));
        }
    }
    if (!(energia>0)) throw Error('Falló la mezcla de audio.');
    console.log('Pico '+(20*Math.log10(pico)).toFixed(1)+' dBFS · RMS '+
        (10*Math.log10(energia/pcm.length)).toFixed(1)+' dBFS');
    return Buffer.from(pcm.buffer);
}

const num = n => String(n).padStart(2,'0');
function marca(t) {
    const cs = Math.round(100*t);
    return `0:${num(Math.floor(cs/6000))}:${num(Math.floor(cs/100)%60)}.${num(cs%100)}`;
}

// La paleta, el emblema y el área de seguridad corresponden a video/rotulos.mjs.
function rotulos() {
    const guion = [`[Script Info]
ScriptType: v4.00+
PlayResX: 1280
PlayResY: 720
WrapStyle: 2
ScaledBorderAndShadow: yes
YCbCr Matrix: TV.709

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Texto,Segoe UI,32,&H00FFFFFF,&H00FFFFFF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text`];
    const r = String.raw;
    const tinta='&H221708&', menta='&HCDF478&', blanco='&HFFFAF6&', gris='&HDED1B9&', ambar='&H8AD6FF&';
    const rect = (w,h) => `m 0 0 l ${w} 0 ${w} ${h} 0 ${h} 0 0`;
    const fondo = (w,h,d=16) => `m 0 0 l ${w-d} 0 ${w} ${d} ${w} ${h} 0 ${h} 0 0`;
    function capa(a,b,n,estilo,cuerpo,fade=true) {
        if (!(a>=0 && a<b && b<=segundos)) throw Error('Intervalo incorrecto en '+cuerpo);
        const fundido = fade ? r`\fad(100,90)` : '';
        guion.push(`Dialogue: ${n},${marca(a)},${marca(b)},Texto,,0,0,0,,{${fundido}${estilo}}${cuerpo}`);
    }
    function forma(a,b,x,y,camino,color,alpha='00',extra='') {
        capa(a,b,color===tinta?1:2,r`\an7\pos(${x},${y})\1c${color}\1a&H${alpha}&${extra}\p1`,camino);
    }
    function texto(a,b,x,y,cadena,tam,color=blanco,peso=600,fuente='Segoe UI',ancla=4,extra='') {
        capa(a,b,3,r`\an${ancla}\pos(${x},${y})\1c${color}\fs${tam}\fn${fuente}\b${peso}${extra}`,cadena);
    }
    function placa(a,b,titulo,cuerpo,dato='') {
        const cap = 1+episodio.puntos.findLastIndex(([t])=>t<=a);
        // El borde superior de la franja queda por debajo de los menús (y ≤ 600).
        forma(a,b,42,605,fondo(1196,87),tinta,'10');
        forma(a,b,42,605,rect(5,87),menta);
        texto(a,b,69,648,num(cap),49,menta,700,'Consolas');
        forma(a,b,141,622,rect(2,52),'&H6F6146&');
        texto(a,b,168,628,titulo.toUpperCase(),25,menta,700,'Segoe UI',4,r`\fsp1.1`);
        texto(a,b,168,663,cuerpo,36);
        if (dato) texto(a,b,1205,628,dato,23,gris,600,'Consolas',6);
    }
    function aviso(a,b,leyenda) {
        const w = 76+leyenda.length*11.4, x = Math.round(1238-w);
        forma(a,b,x,31,fondo(Math.ceil(w),44,11),tinta,'17');
        forma(a,b,x+17,45,'m 0 0 l 11 8 0 16 m 11 0 l 22 8 11 16',menta);
        texto(a,b,x+53,53,leyenda,22,blanco,700,'Consolas');
    }
    function cuenta(t) {
        // Cifras sin fundido, alineadas con los tres pulsos de la cuenta final.
        capa(t-3,t,1,r`\an7\pos(42,35)\1c${tinta}\1a&H12&\p1`,fondo(172,80),false);
        for (let i=3;i>0;i--)
            capa(t-i,t-i+1,3,r`\an4\pos(66,75)\fnConsolas\b700\fs63\1c${ambar}`,'T−0'+i,false);
    }
    // Apertura breve en la esquina inferior. Mantener libre el eje de la nave.
    const a=nombre==='luna'?3.06:.33, b=nombre==='iss'?5.46:nombre==='luna'?6.88:3.94;
    forma(a,b,42,496,fondo(519,192,27),tinta,'13');
    forma(a,b,42,496,rect(119,4),menta,'00',r`\fscx5\t(0,425,\fscx100)`);
    forma(a,b,68,513,'m 11 17 b 11 0 36 0 36 17 b 36 34 11 34 11 17',menta);
    forma(a,b,68,513,'m 0 29 b -4 22 35 -2 45 4 b 54 11 7 39 0 29 m 3 27 b 7 32 46 11 43 6 b 37 4 0 22 3 27',blanco);
    texto(a,b,130,530,'MEKANISM ORBITAL',24,menta,700,'Segoe UI',4,r`\fsp2.4`);
    capa(a+.09,b,3,r`\an4\move(66,610,66,594,0,270)\fnSegoe UI\b800\fs83\1c${blanco}`,episodio.titulo);
    texto(a+.29,b,69,652,episodio.bajada,32,blanco,500);
    episodio.rotular({placa,aviso,cuenta});
    return guion.join('\n')+'\n';
}

function capitulos(hasta) {
    const lista = [];
    episodio.puntos.forEach(([t,titulo],i)=>{
        const a = Math.max(t,desde), b = Math.min(episodio.puntos[i+1]?.[0] ?? segundos,hasta);
        if (a<b) lista.push({ titulo, inicio:Math.round((a-desde)*1000), fin:Math.round((b-desde)*1000) });
    });
    return lista;
}
function metadatos(lista) {
    const lineas = [';FFMETADATA1','title='+episodio.titulo+' · '+episodio.bajada,
        'artist=Mekanism Orbital','comment='+episodio.nota];
    for (const {titulo,inicio,fin} of lista) lineas.push('[CHAPTER]','TIMEBASE=1/1000',
        'START='+inicio,'END='+fin,'title='+titulo);
    return lineas.join('\n')+'\n';
}
function inspeccionar(archivo) {
    const info = JSON.parse(ejecutar(ffprobe,['-v','error','-of','json','-show_streams','-show_chapters',archivo]));
    const video = info.streams.find(s=>s.codec_type==='video');
    const audio = info.streams.find(s=>s.codec_type==='audio');
    const tasa = Number(video?.avg_frame_rate?.split('/')[0]);
    const n = Number(video?.nb_frames);
    if (video?.width!==1280 || video.height!==720 || video.avg_frame_rate!==tasa+'/1' ||
        !Number.isInteger(n) || n<1 || !(tasa===24 || (previa && tasa===2)) ||
        (corte ? desde+n/fps>segundos+.001 : n!==segundos*fps))
        throw Error(`Se esperaba ${nombre} a 1280×720 y 24 fps (${corte?'corte de prueba':segundos*fps+' cuadros'}). Revisá ${archivo}.`);
    return {video,audio,tasa,n,indices:info.chapters};
}
function verificar(archivo,cuadros,lista) {
    const {n,tasa,video,audio,indices} = inspeccionar(archivo);
    const ok = indices.length===lista.length && lista.every(({titulo,inicio,fin},i)=>
        indices[i].tags?.title===titulo && Math.abs(Number(indices[i].start_time)*1000-inicio)<=1 &&
        Math.abs(Number(indices[i].end_time)*1000-fin)<=1);
    if (n!==cuadros || tasa!==fps || video.codec_name!=='h264' || audio?.codec_name!=='aac' ||
        audio.channels!==2 || Number(audio.sample_rate)!==hz || !ok ||
        Math.abs(Number(audio.start_time)-Number(video.start_time))>.01 ||
        !(Math.abs(Number(audio.duration)-cuadros/fps)<.03))
        throw Error('Revisá las pistas, la sincronización y los capítulos de '+archivo);
}

const { n, tasa } = inspeccionar(entrada);
const hasta = desde+n/fps;
const lista = capitulos(hasta);
const temporal = mkdtempSync(join(tmpdir(),'orbital-'+nombre+'-'));
const parcial = join(dirname(salida),'.'+basename(salida)+'.'+process.pid+'.mp4');
try {
    mkdirSync(dirname(salida),{recursive:true});
    writeFileSync(join(temporal,'texto.ass'),rotulos());
    writeFileSync(join(temporal,'capitulos.txt'),metadatos(lista));
    writeFileSync(join(temporal,'mezcla.f32'),mezclar(hasta));
    const filtros = [
        'setpts=(PTS-STARTPTS)*'+tasa/fps+'+'+desde+'/TB',
        'ass=texto.ass:shaping=complex',
        'fade=t=in:st=0:d=0.28',
        'fade=t=out:st='+(segundos-.65)+':d=0.61',
        'setpts=PTS-STARTPTS'
    ];
    // La captura ya está en BT.709 de rango limitado. Conservarlo al añadir los rótulos.
    ejecutar(ffmpeg,['-hide_banner','-nostdin','-loglevel','error','-stats','-xerror',
        '-filter_threads','1','-threads','2','-i',entrada,
        '-f','f32le','-ar',String(hz),'-ac','2','-i','mezcla.f32',
        '-f','ffmetadata','-i','capitulos.txt','-map','0:v:0','-map','1:a:0',
        '-map_metadata','2','-map_chapters','2','-metadata:s:v:0','language=spa','-metadata:s:a:0','language=spa',
        '-vf',filtros.join(','),'-r:v',String(fps),'-fps_mode:v','cfr','-pix_fmt','yuv420p',
        '-c:v','libopenh264','-threads:v','2','-profile:v','high','-coder','cabac',
        '-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709',
        '-rc_mode','quality','-b:v','9200k','-maxrate','14M','-g',String(2*fps),'-allow_skip_frames','0',
        '-c:a','aac','-b:a','192k','-movflags','+faststart',parcial],
        {cwd:temporal,stdio:['ignore','ignore','inherit']});
    verificar(parcial,n,lista);
    renameSync(parcial,salida);
    const total = lista.length===1 ? '1 capítulo' : lista.length+' capítulos';
    console.log(`${salida}\n${n} cuadros a ${fps} fps · ${n/fps} s · H.264 + AAC estéreo · ${total}`);
} finally {
    rmSync(parcial,{force:true});
    rmSync(temporal,{recursive:true,force:true});
}
