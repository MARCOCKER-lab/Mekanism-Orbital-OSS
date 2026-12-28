// node amanecer.mjs amanecer-film.mp4 "El primer amanecer.mp4" [--previa]
// Reproduce los cortes de DawnFilm en 48 s, incluidos los tiempos del menú real.
import {spawnSync} from 'node:child_process';
import {existsSync,mkdtempSync,writeFileSync,renameSync,rmSync,mkdirSync} from 'node:fs';
import {join,dirname,resolve,basename} from 'node:path';
import {tmpdir} from 'node:os';
import {fileURLToPath} from 'node:url';

const [bruto,final,arg,...other]=process.argv.slice(2);
if(!bruto||!final||arg&&arg!=='--previa'||other.length)throw Error('Usá node amanecer.mjs entrada.mp4 salida.mp4 [--previa]');
const entrada=resolve(bruto),salida=resolve(final);
if(entrada.toLowerCase()===salida.toLowerCase())throw Error('Conservá la captura original.');
const ffLocal='C:\\Program Files\\Virtual Desktop Streamer\\ffmpeg.exe';
const ff=process.env.FFMPEG||(existsSync(ffLocal)?ffLocal:'ffmpeg');
const probe=process.env.FFPROBE||ff.replace(/ffmpeg(\.exe)?$/i,'ffprobe$1');
const sonidos=fileURLToPath(new URL('./src/main/resources/assets/mekorbital/sounds/',import.meta.url));
const preview=arg==='--previa',fps=preview?2:24,hz=48000,duration=48;
const chapters=[[0,'El primer amanecer'],[6,'Prever el corte'],[13,'El R-01 cruza el cráter'],
    [23,'El último cable'],[32,'Energía desde el este'],[40,'La huerta vuelve a encenderse']];
function run(bin,args,cwd){
    const r=spawnSync(bin,args,{windowsHide:true,cwd,maxBuffer:16*1024*1024});
    if(r.error)throw r.error;
    if(r.status!==0)throw Error(basename(bin)+' · '+(r.stderr||r.status));
    return r.stdout;
}
function check(file,encoded){
    const info=JSON.parse(run(probe,['-v','error','-show_streams','-show_chapters','-of','json',file]));
    const v=info.streams.find(s=>s.codec_type==='video'),a=info.streams.find(s=>s.codec_type==='audio');
    if(!v||v.avg_frame_rate!==(encoded?fps:24)+'/1'||v.width!==1280||v.height!==720||Number(v.nb_frames)!==duration*fps)
        throw Error('Se esperaban '+(duration*fps)+' cuadros de Studio de 1280 × 720. Revisá '+file);
    if(encoded&&(!a||a.codec_name!=='aac'||v.codec_name!=='h264'||a.channels!==2||Number(a.sample_rate)!==hz||
        Math.abs(+a.duration-duration)>.03||Math.abs(+v.start_time-a.start_time)>.01||
        info.chapters.length!==chapters.length||chapters.some(([time,title],i)=>info.chapters[i].tags?.title!==title||
            Math.abs(time-info.chapters[i].start_time)>.001)))throw Error('Revisá pistas, duración y capítulos de '+file);
}
function meta(){
    const list=[';FFMETADATA1','title=El primer amanecer · M-01','artist=Mekanism Orbital',
        'comment=Demostración acelerada en mundo de prueba. El pronóstico, los consumos y los efectos corresponden al addon.'];
    chapters.forEach(([t,title],i)=>list.push('[CHAPTER]','TIMEBASE=1/1000','START='+t*1000,
        'END='+(chapters[i+1]?.[0]??duration)*1000,'title='+title));
    return list.join('\n')+'\n';
}
function mix(){
    const track=new Float32Array(2*hz*duration),sources=new Map();
    // Exterior sin propagación de sonido. Sólo casco, mandos y la vibración del chasis.
    function cue(time,id,db,pan=0,speed=1,length=120,inS=.005,outS=.05,loop=false){
        if(!sources.has(id)){
            const raw=run(ff,['-nostdin','-v','error','-i',join(sonidos,id+'.ogg'),'-ac','1','-ar',String(hz),'-f','f32le','pipe:1']);
            sources.set(id,new Float32Array(raw.buffer,raw.byteOffset,raw.length/4));
        }
        const pcm=sources.get(id),off=Math.round(time*hz);
        const n=Math.min(Math.round(length*hz),duration*hz-off,loop?Infinity:Math.floor((pcm.length-1)/speed));
        const gain=10**(db/20),L=gain*Math.sqrt(1-pan),R=gain*Math.sqrt(1+pan);
        for(let i=0;i<n;i++){
            const f=i*speed%pcm.length,k=Math.floor(f),w=f-k;
            const v=(pcm[k]*(1-w)+pcm[(k+1)%pcm.length]*w)*Math.min(1,(i+1)/(inS*hz),(n-i)/(outS*hz));
            track[2*(i+off)]+=v*L;track[2*(i+off)+1]+=v*R;
        }
    }
    function room(t,d,db){
        cue(t,'cabin',db,-.43,.91,d,.42,.75,true);
        cue(t,'cabin',db-4,.53,1.07,d,.58,.85,true);
    }
    room(0,48,-19);room(5.31,7.94,-6);
    cue(.83,'radio',2,-.11,.9);
    cue(5.93,'click',4,-.17);
    cue(6.17,'scan',3,.18,.88);
    cue(10.21,'radio',1.5,.21);
    cue(12.83,'lock',1,-.08,1.09);
    room(12.56,10.57,-12);
    for(const [t,pan,speed] of [[13,-.31,.71],[15.15,-.11,.83],[16.82,.07,.94],[18.67,.23,1.06],[20.25,.2,.89],[21.64,.12,.76]])
        cue(t,'motor',1.2,pan,speed,2.28,.12,.33);
    cue(22.87,'lock',3,.15,.73);
    room(23,3.31,-9);
    cue(25.84,'vent',-6,.12,1.33,1.44,.08,.55);
    cue(28.96,'click',4,-.06,.81);
    cue(29.04,'lock',5,-.08,1.15);
    cue(29.2,'signal',1,.13,1.07);
    cue(32.35,'radio',2,.21,1.03);
    room(34.56,10.19,-6);
    cue(34.93,'click',5,.07);
    cue(35.21,'scan',3,-.25,1.04);
    cue(39.97,'open',-.5,-.18,.86);
    cue(40.48,'motor',-3,.31,.75);
    cue(44.24,'radio',3,-.09,.95);
    let peak=0,rms=0;
    for(let i=0;i<track.length;i++){
        const t=i/(hz*2);
        track[i]=.88*Math.tanh(track[i]*2.13)*Math.min(1,t/.35,(duration-t)/.93);
        peak=Math.max(peak,Math.abs(track[i]));rms+=track[i]**2;
    }
    if(!(rms>0))throw Error('Falta el sonido de la colonia.');
    console.log('Pico '+(20*Math.log10(peak)).toFixed(1)+' dBFS · RMS '+(10*Math.log10(rms/track.length)).toFixed(1)+' dBFS');
    return Buffer.from(track.buffer);
}
function overlays(){
    const lines=['[Script Info]','ScriptType: v4.00+','PlayResX: 1280','PlayResY: 720','WrapStyle: 2',
        'ScaledBorderAndShadow: yes','YCbCr Matrix: TV.709','','[V4+ Styles]',
        'Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding',
        'Style: Texto,Segoe UI,32,&H00FFFFFF,&H00FFFFFF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1',
        '','[Events]','Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text'];
    const ts=t=>'0:00:'+t.toFixed(2).padStart(5,'0');
    const mint='CDF478',white='FFFAF6',amber='8AD6FF',night='221708';
    function line(layer,a,b,x,y,color,fmt,content){
        if(!(0<=a&&a<b&&b<=duration))throw Error(content);
        const alignment=layer===1?'\\an7':'';
        lines.push('Dialogue: '+layer+','+ts(a)+','+ts(b)+',Texto,,0,0,0,,{\\fad(135,115)'+alignment+'\\pos('+x+','+y+')\\1c&H'+color+'&'+fmt+'}'+content);
    }
    function box(a,b,x,y,w,h,c,cut=0){
        line(1,a,b,x,y,c,(c===night?'\\1a&H11&':'')+'\\p1','m 0 0 l '+(w-cut)+' 0 '+w+' '+cut+' '+w+' '+h+' 0 '+h+' 0 0');
    }
    function text(a,b,x,y,msg,size,col=white,anchor=4,font='Segoe UI',weight=600){
        line(2,a,b,x,y,col,'\\an'+anchor+'\\fs'+size+'\\fn'+font+'\\b'+weight,msg);
    }
    function plate(a,b,tag,content,value='',danger=false){
        const tone=danger?amber:mint;
        box(a,b,42,605,1196,87,night,16);box(a,b,42,605,5,87,tone);
        text(a,b,69,648,String(1+chapters.findLastIndex(([time])=>time<=a)).padStart(2,'0'),49,tone,4,'Consolas',700);
        box(a,b,141,622,2,52,'6F6146');
        text(a,b,168,628,tag.toUpperCase(),25,tone);
        text(a,b,168,663,content,35);
        if(value)text(a,b,1205,628,value,23,white,6,'Consolas');
    }
    box(.32,5.72,42,496,625,192,night,26);box(.32,5.72,42,496,119,4,mint);
    text(.32,5.72,68,530,'MEKANISM ORBITAL     /     M-01',24,mint,4,'Consolas',700);
    text(.52,5.72,65,591,'El primer amanecer',71,white,4,'Segoe UI',800);
    text(.8,5.72,69,653,'Una noche en la colonia lunar',32);
    box(6,44,867,31,371,41,night,10);
    text(6,44,1205,51,'DEMOSTRACIÓN ACELERADA',22,white,6,'Consolas');
    plate(6,9.74,'Proyectos  /  Noche lunar','Quedan 2 minutos de noche y batería para 75 segundos.','300 000 FE',true);
    plate(9.74,13,'El déficit','Para mantener la huerta faltan 45 segundos de energía.','−180 000 FE',true);
    plate(13,17,'Ruta del R-01','El puesto a 64 metros al este ya recibe sol.','+X');
    plate(17,22.7,'Cruce del cráter','Seguí el tendido hasta el último poste.');
    plate(23,26,'Ahorro automático','La colonia apaga las lámparas de cultivo.','SOPORTE VITAL',true);
    plate(26,31.84,'Último tramo','Uní los dos extremos con cable universal de Mekanism.');
    plate(32,35,'El puesto al sol','Las cuatro alas solares rodean el banco de energía.','+200 FE/t');
    plate(35,39.8,'Balance de la red','El aporte cubre el consumo de la huerta y de la base.','200 FE/t');
    plate(40,44,'Invernadero','Las ocho bandejas vuelven a recibir luz.');
    return lines.join('\n')+'\n';
}
check(entrada,false);
const temp=mkdtempSync(join(tmpdir(),'orbital-amanecer-'));
const part=join(dirname(salida),'.amanecer-'+process.pid+'.mp4');
try{
    mkdirSync(dirname(salida),{recursive:true});
    writeFileSync(join(temp,'titulos.ass'),overlays());
    writeFileSync(join(temp,'episodio.txt'),meta());
    writeFileSync(join(temp,'audio.f32'),mix());
    const filters=['setpts=(PTS-STARTPTS)*'+24/fps,'ass=titulos.ass:shaping=complex',
        'fade=t=in:st=0:d=0.28','fade=t=out:st=47.35:d=0.61'];
    run(ff,['-nostdin','-v','error','-xerror','-filter_threads','1','-threads','2','-i',entrada,
        '-f','f32le','-ar',String(hz),'-ac','2','-i','audio.f32','-f','ffmetadata','-i','episodio.txt',
        '-map','0:v:0','-map','1:a:0','-map_metadata','2','-map_chapters','2',
        '-metadata:s:v:0','language=spa','-metadata:s:a:0','language=spa',
        '-vf',filters.join(','),'-r:v',String(fps),'-fps_mode:v','cfr','-pix_fmt','yuv420p',
        '-c:v','libopenh264','-threads:v','2','-profile:v','high','-coder','cabac',
        '-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709',
        '-rc_mode','quality','-b:v','9200k','-maxrate','14M','-g',String(2*fps),'-allow_skip_frames','0',
        '-c:a','aac','-b:a','192k','-movflags','+faststart','-y',part],temp);
    check(part,true);
    renameSync(part,salida);
    console.log(duration*fps+' cuadros a '+fps+' fps · '+duration+' s · H.264 + AAC estéreo · '+chapters.length+' capítulos');
}finally{
    rmSync(temp,{recursive:true,force:true});
    rmSync(part,{force:true});
}
