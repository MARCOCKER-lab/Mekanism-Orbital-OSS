// Node 24. El MP4 sin audio lo escribe Film.java con -Psmoke -Pfilm.
// node video.mjs "orbital-film.mp4" "Mekanism Orbital - Starship.mp4"
// Para ensayar un fragmento corto ya recortado, agregar su instante inicial, p. ej. --desde=94
// Para controlar el encuadre de orbital-prueba.mp4, agregar --previa (216 cuadros a 2 fps).
import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs';
import { basename, dirname, join, resolve } from 'node:path';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import { capitulos, duracion, rotulos } from './video/rotulos.mjs';
import { mezclar, frecuencia } from './video/sonido.mjs';

const [origen, destino, prueba] = process.argv.slice(2);
const previa = prueba === '--previa';
if (!origen || !destino || (prueba && !previa && !/^--desde=\d+(\.\d+)?$/.test(prueba))) {
    throw Error('Uso: node video.mjs crudo.mp4 final.mp4 [--desde=segundos | --previa]');
}
const entrada = resolve(origen), salida = resolve(destino);
if (entrada.toLowerCase() === salida.toLowerCase()) throw Error('Usá un nombre distinto para la salida.');
const fragmento = prueba && !previa;
const desde = fragmento ? Number(prueba.split('=')[1]) : 0;
const fps = previa ? 2 : 24;
const streamer = 'C:\\Program Files\\Virtual Desktop Streamer\\ffmpeg.exe';
const ffmpeg = process.env.FFMPEG || (existsSync(streamer) ? streamer : 'ffmpeg');
const ffprobe = process.env.FFPROBE || ffmpeg.replace(/ffmpeg(\.exe)?$/i, 'ffprobe$1');
const recursos = fileURLToPath(new URL('./src/main/resources/', import.meta.url));
const leer = nombre => readFileSync(join(recursos, 'orbital', nombre), 'utf8').replace(/^\uFEFF/, '');

function ejecutar(programa, argumentos, opciones = {}) {
    const res = spawnSync(programa, argumentos, { windowsHide: true, maxBuffer: 16*1024*1024, ...opciones });
    if (res.error) throw res.error;
    if (res.status !== 0) throw Error(basename(programa) + ' ' + (res.stderr || res.signal || res.status));
    return res.stdout;
}

function inspeccionar(archivo, fotogramas, tasa) {
    const datos = JSON.parse(ejecutar(ffprobe, ['-v','error','-of','json','-show_streams',
        '-show_chapters','-show_format', archivo]));
    const video = datos.streams.find(s => s.codec_type === 'video');
    const audio = datos.streams.find(s => s.codec_type === 'audio');
    const n = Number(video?.nb_frames);
    if (video?.width !== 1280 || video.height !== 720 || video.avg_frame_rate !== tasa+'/1'
        || !Number.isInteger(n) || n < 1 || desde+n/tasa > duracion+.01 || (fotogramas && n !== fotogramas)) {
        throw Error(`Se esperaba Film.java a 1280×720 y ${tasa} fps (${fotogramas || 'fragmento de prueba'} cuadros). Revisá ${archivo}.`);
    }
    return { n, audio, video, capitulos: datos.chapters.length };
}

// Las rutas CNC de More Machine reemplazan las antiguas recetas del taller, igual que en Plans.
function recetas() {
    const tabla = {};
    const cantidad = parte => {
        const [id, numero = '1'] = parte.split('*');
        return [id, Number(numero)];
    };
    for (const fila of leer('taller.txt').split(/\r?\n/)) {
        if (!fila || /^[#\[]/.test(fila)) continue;
        const [producto, , ticks, fe, lista] = fila.split('|');
        const [id, n] = cantidad(producto);
        tabla[id] = { n, segundos: Number(ticks)/20, fe: Number(fe),
            ...Object.fromEntries(lista.split(' ').map(cantidad)) };
    }
    for (const cnc of JSON.parse(leer('mekmm.json'))) {
        tabla[cnc.id] = { n: cnc.count, [cnc.material]: cnc.amount, molde: cnc.mold };
    }
    return tabla;
}

const { n } = inspeccionar(entrada, fragmento ? 0 : duracion*fps, 24);
const hasta = desde+n/fps;
const carpeta = mkdtempSync(join(tmpdir(), 'orbital-video-'));
const temporal = join(dirname(salida), '.'+basename(salida)+'.'+process.pid+'.mp4');
try {
    mkdirSync(dirname(salida), { recursive: true });
    const guia = capitulos(desde, hasta);
    writeFileSync(join(carpeta, 'capitulos.txt'), guia);
    writeFileSync(join(carpeta, 'texto.ass'), rotulos(recetas()));
    const efectos = join(recursos, 'assets', 'mekorbital', 'sounds');
    const decodificar = nombre => ejecutar(ffmpeg, ['-nostdin','-v','error','-threads','1',
        '-i', join(efectos,nombre+'.ogg'), '-ac','1','-ar',String(frecuencia),'-f','f32le','pipe:1']);
    const audio = mezclar(decodificar, desde, hasta);
    writeFileSync(join(carpeta, 'mezcla.f32'), audio);
    const filtros = [
        'setpts=(PTS-STARTPTS)*'+24/fps+'+'+desde+'/TB',
        'ass=texto.ass:shaping=complex',
        'fade=t=in:st=0:d=0.28',
        'fade=t=out:st='+(duracion-.78)+':d=0.74',
        'setpts=PTS-STARTPTS'
    ];
    // Recompresión por CPU y pocos hilos para poder seguir usando el juego durante el montaje.
    ejecutar(ffmpeg, ['-hide_banner','-nostdin','-loglevel','error','-stats','-xerror',
        '-filter_threads','1','-threads','2','-i',entrada,
        '-f','f32le','-ar',String(frecuencia),'-ac','2','-i','mezcla.f32',
        '-f','ffmetadata','-i','capitulos.txt','-map','0:v:0','-map','1:a:0',
        '-map_metadata','2','-map_chapters','2','-metadata:s:a:0','language=spa',
        '-metadata:s:v:0','language=spa','-vf',filtros.join(','),
        '-r:v',String(fps),'-fps_mode:v','cfr','-c:v','libopenh264','-threads:v','2','-profile:v','high','-coder','cabac',
        '-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709',
        '-rc_mode','quality','-b:v','9200k','-maxrate','14M','-g','48',
        '-allow_skip_frames','0','-pix_fmt','yuv420p','-c:a','aac','-b:a','192k',
        '-movflags','+faststart', temporal],
        { cwd: carpeta, stdio: ['ignore','ignore','inherit'] });
    const final = inspeccionar(temporal, n, fps);
    if (final.video.codec_name !== 'h264' || final.audio?.codec_name !== 'aac'
        || final.audio.channels !== 2 || Math.abs(Number(final.audio.duration)-n/fps) > .04
        || final.capitulos !== guia.split('[CHAPTER]').length-1) {
        throw Error('Revisá la sincronización de las pistas y los capítulos.');
    }
    renameSync(temporal, salida);
    console.log(`${salida}\n${n} cuadros a ${fps} fps · ${n/fps} s · H.264 + AAC estéreo · ${final.capitulos} capítulos`);
} finally {
    rmSync(temporal, { force: true });
    rmSync(carpeta, { recursive: true, force: true });
}
