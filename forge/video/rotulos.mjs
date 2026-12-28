// El montaje respeta los cortes de Film.java. Los tiempos se expresan en segundos del archivo crudo.
export const duracion = 108;
const cortes = [
    [0, 'Starship · Del taller al despegue'], [5, 'Mecanizado CNC'],
    [12, 'Conformadora de casco'], [22, 'Banco de integración y bastidor'],
    [32, 'Plataforma y control de lanzamiento'], [46, 'Montaje de Super Heavy'],
    [68, 'Montaje de Starship'], [83, 'Apilado e inspección'],
    [90, 'Tierra → Luna y cuenta regresiva'], [97, 'Encendido y despegue']
];

export function capitulos(desde, hasta) {
    const texto = [';FFMETADATA1', 'title=Starship · Del taller al despegue', 'artist=Mekanism Orbital',
        'comment=Fabricación y montaje en el mod de Minecraft Java 1.20.1. Secuencias aceleradas.'];
    cortes.forEach(([t,titulo], i) => {
        const a = Math.max(t, desde), b = Math.min(cortes[i+1]?.[0] ?? duracion, hasta);
        if (a < b) texto.push('[CHAPTER]', 'TIMEBASE=1/1000', 'START='+Math.round((a-desde)*1000),
            'END='+Math.round((b-desde)*1000), 'title='+titulo);
    });
    return texto.join('\n')+'\n';
}

const base = `[Script Info]
ScriptType: v4.00+
PlayResX: 1280
PlayResY: 720
WrapStyle: 2
ScaledBorderAndShadow: yes

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Texto,Segoe UI,32,&H00FFFFFF,&H00FFFFFF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text`;
const r = String.raw;
const noche = '081722', blanco = 'F6FAFF', menta = '78F4CD', hielo = 'B9D1DE', ambar = 'FFD68A';
const ui = 'Segoe UI', mono = 'Consolas';
const num = n => String(n).padStart(2,'0');
const color = c => '&H'+c.slice(4,6)+c.slice(2,4)+c.slice(0,2)+'&';
const tiempo = t => {
    const cs = Math.round(100*t);
    return `0:${num(Math.floor(cs/6000))}:${num(Math.floor(cs/100)%60)}.${num(cs%100)}`;
};

export function rotulos(lote) {
    const lineas = [base];
    function evento(a,b,capa,tags,contenido) {
        lineas.push(`Dialogue: ${capa},${tiempo(a)},${tiempo(b)},Texto,,0,0,0,,{${tags}}${contenido}`);
    }
    function texto(a,b,x,y,cadena,tam,tono=blanco,peso=600,fuente=ui,extra='',ancla=4) {
        evento(a,b,5,r`\an${ancla}\pos(${x},${y})\fn${fuente}\b${peso}\fs${tam}\1c${color(tono)}\fad(95,80)${extra}`,cadena);
    }
    function forma(a,b,x,y,camino,tono,alpha='00',capa=1,extra='') {
        evento(a,b,capa,r`\an7\pos(${x},${y})\bord0\shad0\1c${color(tono)}\1a&H${alpha}&\fad(95,80)${extra}\p1`,camino);
    }
    const rect = (w,h) => `m 0 0 l ${w} 0 ${w} ${h} 0 ${h} 0 0`;
    const fondo = (w,h,q=18) => `m 0 0 l ${w-q} 0 ${w} ${q} ${w} ${h} 0 ${h} 0 0`;
    const resaltar = str => r`{\1c${color(menta)}\b700}${str}{\1c${color(blanco)}\b600}`;
    const fase = t => cortes.findLastIndex(c => c[0] <= t);
    // La interfaz ocupa x=324…955 e y=136…583 a escala 2.
    function zocalo(a,b,titulo,cuerpo,dato='') {
        const cap = fase(a);
        const acento = cap === 8 ? ambar : menta;
        forma(a,b,42,598,fondo(1196,94),noche,'13');
        forma(a,b,42,598,rect(5,94),acento,'00',2);
        texto(a,b,69,645,num(cap),49,acento,700,mono);
        forma(a,b,141,619,rect(2,52),'46616F','00',2);
        texto(a,b,169,623,titulo.toUpperCase(),26,acento,700,ui,r`\fsp1.2`);
        texto(a,b,169,660,cuerpo,36);
        if (dato) texto(a,b,1206,623,dato,24,hielo,600,mono,'',6);
    }
    // Las coordenadas y dimensiones provienen de las vistas de PanelScreen, antes de escalar la GUI.
    function marcar(a,b,izquierda,arriba,anchoGui,altoGui) {
        const x = 324+2*izquierda, y = 136+2*arriba, w = 2*anchoGui, h = 2*altoGui;
        // Corchetes en dos tintas para que se vean sobre menús y sobre ítems.
        for (const [color, ancho, capa] of [[noche,6,6],[ambar,3,7]]) {
            const d = (6-ancho)/2;
            for (const i of [0,1]) for (const j of [0,1]) {
                const px = x+(i ? w : -6), py = y+(j ? h : -6);
                forma(a,b,px+(i?-8:0),py+d,rect(14,ancho),color,'00',capa);
                forma(a,b,px+d,py+(j?-8:0),rect(ancho,14),color,'00',capa);
            }
        }
    }
    // Apertura a la izquierda de la nave. El emblema se dibuja con dos órbitas y un punto de luz.
    const a = .33, b = 4.86;
    forma(a,b,44,382,fondo(467,245,34),noche,'13');
    forma(a,b,44,382,rect(116,5),menta,'00',2,r`\fscx4\t(0,470,\fscx100)`);
    forma(a,b,76,413,'m 11 17 b 11 0 36 0 36 17 b 36 34 11 34 11 17',menta,'00',2);
    forma(a,b,76,413,'m 0 29 b -4 22 35 -2 45 4 b 54 11 7 39 0 29 m 3 27 b 7 32 46 11 43 6 b 37 4 0 22 3 27',blanco,'00',3);
    texto(a,b,138,430,'MEKANISM ORBITAL',25,menta,700,ui,r`\fsp2.6`);
    evento(.45,b,5,r`\an4\move(72,524,72,510,0,310)\fnSegoe UI\b800\fs105\1c${color(blanco)}\fad(230,130)`,'Starship');
    texto(.77,b,78,587,'Del taller al despegue',38,blanco,500);

    const {chapa, separador, revestimiento, panel, mamparo, pesada, anillo, etapa_a, etapa_b,
        nariz, b_recuperable} = lote;
    const costo = pieza => `${pieza.segundos} s  /  ${pieza.fe} FE/t`;
    if (revestimiento.molde !== 'mekanism:steel_casing') throw Error('Revisá el molde de la estampadora.');
    zocalo(5,7.5,'Laminadora CNC',`${chapa.acero} lingotes de acero  →  ${resaltar(chapa.n+' chapa')}`,'MORE MACHINE');
    zocalo(7.5,9.5,'Torno CNC',`${separador.osmio} lingote de osmio  →  ${resaltar(separador.n+' separadores')}`,'MORE MACHINE');
    zocalo(9.5,12,'Estampadora CNC',`${revestimiento.chapa} chapas  →  ${resaltar(revestimiento.n+' revestimiento')}`,'MOLDE  /  CARCASA DE ACERO');
    // Centro de la tapa de cada CNC en la panorámica de Film, muestreado cada medio segundo.
    function apuntar(inicio,puntos) {
        for (let i=1;i<puntos.length;i++) {
            const [x,y]=puntos[i-1], [xx,yy]=puntos[i], t=inicio+i/2;
            evento(t-.5,t,5,r`\an7\move(${x-19},${y-47},${xx-19},${yy-47})\bord3\3c${color(noche)}\1c${color(menta)}\p1`,
                'm 0 0 l 19 10 38 0 38 12 19 24 0 12 0 0');
        }
    }
    apuntar(5,[[685,212],[692,212],[712,211],[744,210],[785,209],[833,207]]);
    apuntar(7.5,[[539,204],[587,203],[640,202],[693,201],[744,199]]);
    apuntar(9.5,[[442,202],[490,201],[531,201],[564,200],[585,200],[592,200]]);
    zocalo(12,18,'Conformadora de casco','Fabricá paneles curvos, largueros y aporte de soldadura.');
    zocalo(18,22,'Panel curvo',`Cargá ${panel.chapa} chapas y ${panel.infundida} aleación infundida. Pulsá «Iniciar».`,costo(panel));
    marcar(18.08,19.06,28,65,34,16);
    marcar(19.10,19.76,150,184,96,17);
    marcar(21.15,21.98,224,65,16,16);
    zocalo(22,27,'Banco de integración','Armá el bastidor con 7 soportes y 1 cuna.','OBRA  /  BASTIDOR  /  CONSTRUIR');
    zocalo(27,32,'Mamparo',`Buscá «mamparo». Usá ${mamparo.panel} paneles, ${mamparo.larguero} largueros y ${mamparo.sello} juntas.`,costo(mamparo));
    marcar(27.2,29.33,8,26,116,15);
    marcar(29.50,31.06,130,64,179,89);
    marcar(31.12,31.94,186,188,57,15);
    zocalo(32,34,'Controlador  /  Consumibles del vuelo lunar','Agua, LOX, metano y oxígeno respirable.','DESPEGUE  /  60.000 FE');
    zocalo(34,37,'Escritorio  /  Frecuencia','Pulsá «Sincronizar» para enlazar el control y la antena.','RESERVA  /  800 FE');
    marcar(35.29,35.99,43,5,83,16);
    marcar(36.03,36.98,15,187,134,20);
    zocalo(37,42,'Control de lanzamiento  /  Taller','Aportá piezas de tu inventario. Confirmá e iniciá el montaje.','STARSHIP');
    marcar(37.04,37.65,8,62,121,19);
    marcar(37.68,38.46,8,197,140,20);
    marcar(38.58,39.55,8,55,301,105);
    marcar(39.6,40.46,123,198,186,19);
    marcar(40.59,41.94,156,197,154,20);
    zocalo(42,46,'Obra  /  Plataforma, red local, pórtico y torre',
        `Alimentá el montaje a ${pesada.fe} FE/t durante ${pesada.segundos/60} minutos.`,`${(pesada.fe*pesada.segundos*20).toLocaleString('es-AR')} FE EN TOTAL`);
    forma(42,89.95,42,31,fondo(263,43,12),noche,'22');
    forma(42,89.95,60,44,'m 0 0 l 11 8 0 16 m 11 0 l 22 8 11 16',menta,'00',2);
    texto(42,89.95,98,52,'MONTAJE ACELERADO',21,blanco,700,ui,r`\fsp.9`);
    zocalo(46,52,'Super Heavy · Anillos',`Cada anillo lleva ${anillo.panel} paneles, ${anillo.larguero} largueros, ${anillo.aporte} aportes de soldadura y ${anillo.sello} juntas.`,`${etapa_a.anillo} ANILLOS`);
    zocalo(52,58,'Soldadura circular','Los cabezales recorren la unión. El cordón rojo se enfría al pasar.','SUPER HEAVY');
    zocalo(58,63,'Mamparos','Los gajos se cierran sobre el centro para separar los depósitos.','SUPER HEAVY');
    zocalo(63,68,'Motores y adaptador',`El carro lleva cada uno de los ${etapa_a.motor} motores a la base y lo eleva.`,'SUPER HEAVY');
    zocalo(68,74,'Starship · Segunda bahía',`La nave lleva otros ${etapa_b.anillo} anillos y ${etapa_b.motor} unidades motrices.`);
    zocalo(74,79,'Bodega y nariz',`Para fabricar la nariz, combiná ${nariz.panel} paneles y ${nariz.larguero} largueros en el banco.`,'STARSHIP');
    zocalo(79,83,'Escudo térmico',`El escudo lleva ${b_recuperable.loseta} losetas y ${b_recuperable.reforzada} aleaciones reforzadas.`,'STARSHIP');
    zocalo(83,90,'Apilado e inspección','La grúa eleva la Starship y la encaja sobre el Super Heavy.');
    zocalo(90,94,'Misión  /  Tierra → Luna  /  Volar a la Luna','Para el primer viaje, cargá un filtro y la base móvil M-01.','SUPER HEAVY');
    marcar(90.06,91.13,110,26,98,15);
    marcar(91.15,92.55,8,62,121,19);
    marcar(92.65,93.95,156,197,154,20);
    zocalo(94,97,'Últimos segundos de la cuenta','La torre te sube a la cabina durante la cuenta regresiva.','CUENTA TOTAL  /  30 s');
    // Cada cifra dura 24 cuadros enteros. Un fundido dejaría vacío el contador justo en el pulso.
    evento(94,97,1,r`\an7\pos(42,35)\1c${color(noche)}\1a&H12&\p1`,fondo(172,80,18));
    for (let i=0;i<3;i++)
        evento(94+i,95+i,5,r`\an4\pos(66,75)\fn${mono}\b700\fs63\1c${color(ambar)}`,'T−0'+(3-i));
    // Dejar libre el centro durante el encendido y el ascenso.
    forma(103.7,107.56,42,582,fondo(512,106),noche,'18');
    texto(103.7,107.56,67,610,'DEMO CON PERMISOS DE NIVEL 2',23,menta,700,ui,r`\fsp1.3`);
    texto(103.7,107.56,66,651,'/mek orbital starship',35,blanco,600,mono);
    return lineas.join('\n')+'\n';
}
