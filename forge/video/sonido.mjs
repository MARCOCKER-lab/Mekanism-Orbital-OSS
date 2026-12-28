// El framebuffer de Film no lleva audio. Las capas de primer plano usan los OGG del propio mod.
import { duracion } from './rotulos.mjs';
export const frecuencia = 48000;
const muestra = t => Math.round(t*frecuencia);
const ganancia = db => 10**(db/20);

export function mezclar(decodificar, desde, hasta) {
    const cache = new Map();
    const salida = new Float32Array((muestra(hasta)-muestra(desde))*2);
    function efecto(nombre, segundo, db=4, pan=0, tono=1, limite=Infinity) {
        if (segundo >= hasta || segundo+Math.min(limite,20/tono) <= desde) return;
        if (!cache.has(nombre)) {
            const bytes = decodificar(nombre);
            cache.set(nombre,new Float32Array(bytes.buffer, bytes.byteOffset, bytes.byteLength/4));
        }
        const clip = cache.get(nombre);
        const inicio = muestra(segundo)-muestra(desde);
        const largo = Math.min(muestra(limite),Math.floor((clip.length-1)/tono));
        const izq = Math.sqrt(1-pan)*ganancia(db), der = Math.sqrt(1+pan)*ganancia(db);
        for (let i=Math.max(0,-inicio);i<Math.min(largo,salida.length/2-inicio);i++) {
            const n = i*tono, j = Math.floor(n);
            const a = (clip[j]+(clip[j+1]-clip[j])*(n-j)) * Math.min(1,(largo-i)/1440);
            salida[2*(inicio+i)] += a*izq;
            salida[2*(inicio+i)+1] += a*der;
        }
    }

    efecto('vent',0,-3,-.36,.82);
    efecto('scan',.51,6);
    efecto('motor',2.11,-1,.25,.76);
    efecto('cycle',5,4,.35,1.12);
    efecto('motor',7.52,5,0,1.11);
    efecto('cycle',9.56,5,-.35,1.2);
    // El impacto de cycle.ogg cae a 1,33 s. Film muestra tres golpes a los 13, 15 y 17 s.
    for (const t of [12,14,16]) efecto('cycle',t,7,0,1.33);
    efecto('lock',17.81,5);
    efecto('click',18.1,4);
    efecto('click',19.59,6);
    efecto('cycle',19.61,2,-.23,1.86);
    efecto('lock',21.15,6);
    efecto('motor',22,5,-.17,.88);
    efecto('weld',23.01,8,.17,1.14,.48);
    efecto('motor',24.05,4,.22,1.1);
    efecto('weld',25.47,8,-.2,.96,.55);
    efecto('lock',26.75,6,0,1.24);
    for (let i=0;i<7;i++) efecto('click',27.7+i*.25,-1,0,1+.025*(i%3));
    efecto('scan',29.55,3);
    efecto('vent',32,2,-.33,1.12);
    efecto('radio',35.25,6,.21);
    efecto('click',37.27,6);
    efecto('click',40.88,6);
    efecto('cycle',41.01,2,0,.92);
    efecto('motor',43.52,5,-.15,.84);

    efecto('motor',46,6,.25,.89);
    efecto('lock',48.49,7);
    efecto('weld',48.63,8,-.16,.83);
    efecto('motor',50.7,5,.12,1.52);
    efecto('lock',51.84,5);
    for (const [t,pan] of [[52,-.18],[54,0],[56,.18]]) efecto('weld',t,8,pan,.91);
    efecto('motor',58,5,-.1,.85);
    efecto('weld',60,7,.2,.97);
    efecto('scan',62.12,5);
    efecto('motor',63,5,.18,.81);
    efecto('lock',65.67,8,.04,.86);
    efecto('motor',66,4,-.15,1.16);
    efecto('lock',67.76,6);
    for (let i=0;i<6;i++) {
        efecto('motor',68+i,1,0,1.86,.95);
        efecto('weld',68.5+i,1,-.23+.085*i,1.32,.46);
    }
    efecto('motor',74,5,-.3,.92);
    efecto('motor',76.2,4,.25,1.06);
    efecto('lock',78.57,7);
    efecto('motor',79,5,-.14,.93);
    for (let i=0;i<6;i++) efecto('lock',79.59+.56*i,2,(i%2?1:-1)*.22,1.14+i*.02);
    efecto('motor',83,7,.41,.83);
    efecto('motor',85.21,6,0,.87);
    efecto('motor',87.28,6,-.19,1.1);
    efecto('lock',89,7,0,.78);
    efecto('scan',89.38,5);

    efecto('vent',90,2,-.18,.86);
    efecto('click',90.28,4);
    efecto('click',91.26,4);
    efecto('click',92.78,5);
    efecto('countdown',92.91,4);
    for (let i=0;i<3;i++) efecto('count_final',94+i,6,0,2**(i/12));
    efecto('start',97,1.5);
    efecto('engine',100.2,2);

    // Un fondo de aire muy suave evita cortes secos entre máquinas y al navegar por los menús.
    // Se desvanece al encenderse los motores. Dejar margen para los picos de la compresión AAC.
    let semilla = 3728, lento = 0, rapido = 0, pico = 0, potencia = 0;
    for (let i=0;i<salida.length;i+=2) {
        const t = desde+i/(2*frecuencia);
        semilla = (Math.imul(1664525,semilla)+1013904223)>>>0;
        const ruido = semilla/2147483648-1;
        lento += .004*(ruido-lento);
        rapido += .08*(ruido-rapido);
        const aire = (.11*lento+.013*rapido)*Math.min(1,Math.max(0,98-t));
        const envolvente = Math.min(1,t/.30,Math.max(0,(duracion-t)/1.27));
        for (let c=i;c<=i+1;c++) {
            const s = (salida[c]+aire)*envolvente;
            salida[c] = .92*Math.tanh(1.30*s/.92);
            pico = Math.max(pico, Math.abs(salida[c]));
            potencia += salida[c]*salida[c];
        }
    }
    if (!(potencia>0)) throw Error('Falló la mezcla de audio');
    console.log('Mezcla estéreo · pico '+(20*Math.log10(pico)).toFixed(1)+' dBFS · RMS '
        +(10*Math.log10(potencia/salida.length)).toFixed(1)+' dBFS');
    return Buffer.from(salida.buffer);
}
