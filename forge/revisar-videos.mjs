// Revisión de los MP4 ya editados. Node.js 22+, FFmpeg y FFprobe.
import {existsSync,statSync} from 'node:fs';
import {resolve} from 'node:path';
import {spawnSync} from 'node:child_process';
import {strict as assert} from 'node:assert';
const here=new URL('.',import.meta.url);
const desktop='C:/Program Files/Virtual Desktop Streamer/ffmpeg.exe';
const ffmpeg=process.env.FFMPEG||(existsSync(desktop)?desktop:'ffmpeg');
const ffprobe=process.env.FFPROBE||ffmpeg.replace(/ffmpeg(\.exe)?$/i,'ffprobe$1');
const movies=[["taller","Starship - Del taller al despegue.mp4",108],["falcon","Falcon 9 - Carga orbital.mp4",76],["iss","ISS - Montaje y vida orbital.mp4",92],["dragon","Dragon - Ida y vuelta.mp4",84],["luna","Starship - Mision lunar.mp4",136],["regreso","Starship - Regreso.mp4",28],["amanecer","Luna - El primer amanecer.mp4",48]];
function run(bin,args){
    const res=spawnSync(bin,args,{encoding:'utf8',windowsHide:true,maxBuffer:8*1024*1024});
    if(res.error)throw res.error;
    if(res.status!==0)throw new Error(res.stderr.slice(-700));
    return res;
}
const selected=new Set(process.argv.slice(2));
let total=0;
for(const [id,name,seconds] of movies){
    if(selected.size&&!selected.has(id))continue;
    const file=resolve(process.env.ORBITAL_VIDEO_DIR||decodeURIComponent(new URL('../Entrega/',here).pathname).replace(/^\/(?=[A-Za-z]:)/,''),name);
    assert(statSync(file).size>1024*100,name);
    const meta=JSON.parse(run(ffprobe,['-v','error','-of','json','-show_streams','-show_format','-show_chapters',file]).stdout);
    const v=meta.streams.find(s=>s.codec_type==='video'),a=meta.streams.find(s=>s.codec_type==='audio');
    assert(v&&a&&v.width===1280&&v.height===720&&v.codec_name==='h264'&&a.codec_name==='aac',name+' · formato');
    assert(+v.nb_frames===seconds*24&&v.r_frame_rate==='24/1'&&Math.abs(+v.duration-seconds)<.05,name+' · duración');
    assert(a.channels===2&&Math.abs(+a.duration-seconds)<.12&&Math.abs((+v.start_time||0)-(+a.start_time||0))<.1,name+' · audio');
    const chapters=meta.chapters||[];
    let last=0;
    for(const ch of chapters){
        assert(+ch.end_time>+ch.start_time&&Math.abs(+ch.start_time-last)<.11&&ch.tags?.title,name+' · capítulos');
        last=+ch.end_time;
    }
    if(chapters.length)assert(Math.abs(last-seconds)<.15,name+' · índice incompleto');
    const log=run(ffmpeg,['-nostdin','-nostats','-hide_banner','-xerror','-threads','2','-i',file,
        '-filter_threads','1','-vf','scale=320:180,blackdetect=d=0.33:pix_th=0.035:pic_th=0.99,freezedetect=n=-57dB:d=3.2',
        '-af','volumedetect','-f','null','-']).stderr;
    const peak=Number(log.match(/max_volume: ([-.\d]+)/)?.[1]),mean=Number(log.match(/mean_volume: ([-.\d]+)/)?.[1]);
    assert(Number.isFinite(mean)&&mean>-64&&peak<0,name+' · nivel de audio');
    console.log(id+' · '+v.nb_frames+' cuadros · '+seconds+' s · '+chapters.length+' capítulos · '+a.sample_rate+' Hz · media '+mean+' dB · pico '+peak+' dB');
    for(const line of log.split(/\r?\n/))if(/black_start|freeze_(?:start|duration|end)/.test(line))console.log('Revisar '+id+' '+line.replace(/^.*?\] /,''));
    total+=seconds;
}
assert(total>0);
console.log('MP4 decodificados · '+total+' s · '+total*24+' cuadros');
