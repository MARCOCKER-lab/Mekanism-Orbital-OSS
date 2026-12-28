// Node 24 · node regreso.mjs regreso-film.mp4 "Starship - Regreso.mp4"
// Para revisar las 56 muestras de regreso-prueba.mp4, agregar --previa al final.
import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, renameSync, rmSync, writeFileSync } from 'node:fs';
import { basename, dirname, join, resolve } from 'node:path';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';

const [origen,destino,modo] = process.argv.slice(2);
if (!origen || !destino || (modo && modo!=='--previa'))
    throw Error('Uso: node regreso.mjs regreso-film.mp4 final.mp4 [--previa]');
const entrada = resolve(origen), salida = resolve(destino);
if (entrada.toLowerCase()===salida.toLowerCase()) throw Error('Elegí una salida distinta del crudo.');
const duracion = 28, fps = modo==='--previa' ? 2 : 24, hz = 48000;
const streamer = 'C:\\Program Files\\Virtual Desktop Streamer\\ffmpeg.exe';
const ffmpeg = process.env.FFMPEG || (existsSync(streamer) ? streamer : 'ffmpeg');
const ffprobe = process.env.FFPROBE || ffmpeg.replace(/ffmpeg(\.exe)?$/i,'ffprobe$1');
const sonidos = fileURLToPath(new URL('./src/main/resources/assets/mekorbital/sounds/',import.meta.url));
const segundo = tick => (tick-1920)/20;

function ejecutar(programa,args,opciones={}) {
    const res = spawnSync(programa,args,{windowsHide:true,maxBuffer:16*1024*1024,...opciones});
    if (res.error) throw res.error;
    if (res.status!==0) throw Error(basename(programa)+' '+(res.stderr || res.signal || res.status));
    return res.stdout;
}
function revisar(archivo,tasa,final=false) {
    const info = JSON.parse(ejecutar(ffprobe,['-v','error','-of','json','-show_streams','-show_chapters',archivo]));
    const v = info.streams.find(s=>s.codec_type==='video');
    const a = info.streams.find(s=>s.codec_type==='audio');
    if (v?.width!==1280 || v.height!==720 || v.avg_frame_rate!==tasa+'/1' || Number(v.nb_frames)!==duracion*fps)
        throw Error(`Se esperaban ${duracion*fps} cuadros de 1280×720 a ${tasa} fps en ${archivo}.`);
    if (final && (v.codec_name!=='h264' || a?.codec_name!=='aac' || a.channels!==2 ||
        Math.abs(Number(a.duration)-duracion)>.03 || info.chapters.length!==5))
        throw Error('Falló la verificación del MP4 de regreso.');
}

// ASS sobre el material del cliente. El primer plano de los pernos entre 12 y 18 s queda limpio.
function rotulos() {
    const r=String.raw;
    const guion=[`[Script Info]
ScriptType: v4.00+
PlayResX: 1280
PlayResY: 720
WrapStyle: 2
ScaledBorderAndShadow: yes

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Texto,Segoe UI,32,&H00FFFFFF,&H00FFFFFF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text`];
    const marca=t=>'0:00:'+t.toFixed(2).padStart(5,'0');
    const tinta='&H221708&', menta='&HCDF478&', blanco='&HFFFAF6&';
    function capa(a,b,n,tags,cuerpo) {
        guion.push(`Dialogue: ${n},${marca(a)},${marca(b)},Texto,,0,0,0,,{\\fad(170,190)${tags}}${cuerpo}`);
    }
    function placa(a,b,x,y,w,h) {
        capa(a,b,1,r`\an7\pos(${x},${y})\1c${tinta}\1a&H20&\p1`,`m 0 0 l ${w-13} 0 ${w} 13 ${w} ${h} 0 ${h} 0 0`);
        capa(a,b,2,r`\an7\pos(${x},${y})\1c${menta}\p1`,`m 0 0 l 4 0 4 ${h} 0 ${h} 0 0`);
    }
    const ini=.32, fin=4.64;
    placa(ini,fin,42,558,443,122);
    capa(ini,fin,3,r`\an4\pos(69,589)\fs23\b700\fsp2.1\1c${menta}`,'MEKANISM ORBITAL');
    capa(.48,fin,3,r`\an4\move(67,649,67,636,0,260)\fs50\b700\1c${blanco}`,'Regreso de Starship');
    function estado(a,b,w,titulo) {
        placa(a,b,42,35,w,47);
        capa(a,b,3,r`\an4\pos(64,58)\b700\fs23\fsp1.1\1c${blanco}`,titulo);
    }
    estado(7.2,10.96,264,'STARSHIP EN DESCENSO');
    estado(24.62,27.48,232,'NAVE RECUPERADA');
    return guion.join('\n')+'\n';
}

function capitulos() {
    const lista=[';FFMETADATA1','title=Regreso de Starship','artist=Mekanism Orbital'];
    const cortes=[[0,'Brazos de la torre'],[7,'Descenso de Starship'],[12,'Captura'],[18,'Apoyo en la plataforma'],[24,'Repliegue de los brazos']];
    cortes.forEach(([t,texto],i)=>lista.push('[CHAPTER]','TIMEBASE=1/1000','START='+1000*t,
        'END='+1000*(cortes[i+1]?.[0] ?? duracion),'title='+texto));
    return lista.join('\n')+'\n';
}

// Los tiempos corresponden a Portico.draw. El tono cambia la duración del torno, igual que en el juego.
function mezcla() {
    const audio=new Float32Array(hz*duracion*2), cache=new Map();
    const torre=-.23;
    function efecto(tick,id,tono,nivel,pan=0) {
        if (!cache.has(id)) {
            const pcm=ejecutar(ffmpeg,['-nostdin','-v','error','-threads','1','-i',join(sonidos,id+'.ogg'),
                '-ac','1','-ar',String(hz),'-f','f32le','pipe:1']);
            cache.set(id,new Float32Array(pcm.buffer,pcm.byteOffset,pcm.byteLength/4));
        }
        const clip=cache.get(id);
        const offset=Math.round(hz*segundo(tick));
        const frames=Math.min(audio.length/2-offset,Math.floor((clip.length-1)/tono));
        const izq=nivel*Math.sqrt(1-pan), der=nivel*Math.sqrt(1+pan);
        for(let i=0;i<frames;i++) {
            const fase=i*tono, k=Math.floor(fase);
            const s=clip[k]+(fase-k)*(clip[k+1]-clip[k]);
            audio[2*(offset+i)]+=izq*s;
            audio[2*(offset+i)+1]+=der*s;
        }
    }
    efecto(1920,'descent',1,.78);
    efecto(1930,'winch',3.5/6.5,1.09,torre);
    efecto(2060,'lock',.87,1.1,torre);
    efecto(2110,'winch',.875,1.15,torre);
    efecto(2190,'lock',1.08,1.12,torre);
    efecto(2200,'capture',1,1);
    efecto(2212,'lock',.78,1.12,torre);
    efecto(2250,'winch',1,1.16,torre);
    efecto(2320,'settle',.88,1.08);
    efecto(2352,'open',1.45,1.18,torre);
    efecto(2372,'winch',1.4,1.09,torre);
    efecto(2422,'lock',1.12,1.15,torre);
    efecto(2422,'winch',70/58,.78,torre);
    // El aire de la plataforma continúa durante el silencio posterior a la captura.
    let semilla=27091,viento=0,pico=0;
    for (let i=0;i<audio.length;i+=2) {
        const t=i/(2*hz);
        semilla=(1664525*semilla+1013904223)>>>0;
        viento+=.009*(semilla/2147483648-1-viento);
        const env=Math.min(1,t/.28,(duracion-t)/.85);
        for (let j=i;j<=i+1;j++) {
            audio[j]=.91*Math.tanh((audio[j]+.068*viento)*env*1.62/.91);
            pico=Math.max(pico,Math.abs(audio[j]));
        }
    }
    if (!(pico>0)) throw Error('El audio del regreso no se pudo mezclar.');
    console.log('Captura a los '+segundo(2200)+' s · pico '+(20*Math.log10(pico)).toFixed(1)+' dBFS');
    return Buffer.from(audio.buffer);
}

revisar(entrada,24);
const temporal=mkdtempSync(join(tmpdir(),'orbital-regreso-'));
const parcial=join(dirname(salida),'.'+basename(salida)+'.'+process.pid+'.mp4');
try {
    mkdirSync(dirname(salida),{recursive:true});
    writeFileSync(join(temporal,'regreso.ass'),rotulos());
    writeFileSync(join(temporal,'tomas.txt'),capitulos());
    writeFileSync(join(temporal,'mezcla.f32'),mezcla());
    const vf=`setpts=(PTS-STARTPTS)*${24/fps},ass=regreso.ass,fade=in:st=0:d=0.28,fade=out:st=27.34:d=0.62`;
    ejecutar(ffmpeg,['-nostdin','-hide_banner','-loglevel','error','-stats','-xerror',
        '-filter_threads','1','-threads','2','-i',entrada,
        '-f','f32le','-ar',String(hz),'-ac','2','-i','mezcla.f32',
        '-f','ffmetadata','-i','tomas.txt','-map','0:v:0','-map','1:a:0',
        '-map_metadata','2','-map_chapters','2','-metadata:s:v:0','language=spa','-metadata:s:a:0','language=spa',
        '-vf',vf,'-r:v',String(fps),'-fps_mode:v','cfr','-pix_fmt','yuv420p',
        '-c:v','libopenh264','-threads:v','2','-profile:v','high','-coder','cabac',
        '-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709',
        '-b:v','9600k','-maxrate','14M','-g','48','-allow_skip_frames','0',
        '-c:a','aac','-b:a','192k','-movflags','+faststart',parcial],
        {cwd:temporal,stdio:['ignore','ignore','inherit']});
    revisar(parcial,fps,true);
    renameSync(parcial,salida);
    console.log(`${salida}\n${duracion*fps} cuadros a ${fps} fps · ${duracion} s · H.264 + AAC estéreo`);
} finally {
    rmSync(parcial,{force:true});
    rmSync(temporal,{recursive:true,force:true});
}
