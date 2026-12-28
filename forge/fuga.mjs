// Fuga de la ISS. Una sola fuente mono en el punto de rotura durante 80 ticks.
// Ejecutar por separado para que no se recodifiquen otros efectos del mod.
import { mkdirSync, writeFileSync } from 'node:fs';
import { spawnSync } from 'node:child_process';

const ffmpeg = process.env.FFMPEG || 'ffmpeg';
const dir = new URL('./src/main/resources/assets/mekorbital/sounds/', import.meta.url);
const rate = 44100, duration = 80/20, tau = 2*Math.PI;
const { exp, sin, min, max, sqrt, tanh, round } = Math;
const frames = t => round(t*rate);
const amp = db => 10**(db/20);
const fade = x => (x = max(0,min(x,1)), x*x*(3-2*x));
const mix = new Float64Array(frames(duration));
let seed = 208634;
const noise = () => ((seed = (Math.imul(seed,1664525)+1013904223)>>>0)/2147483648-1);
function lowpass(hz) {
    const a = 1-exp(-hz*tau/rate);
    let y=0;
    return x => (y+=a*(x-y));
}

// La chapa pierde tensión. El primer chasquido flexiona el panel y dos
// traqueteos breves quedan amortiguados por el bastidor.
function buckle(start,hz,gain,decay) {
    const offset = frames(start);
    const bolt = lowpass(2800), panel = lowpass(390);
    for(let i=0;i<frames(decay*7)&&i+offset<mix.length;i++){
        const t=i/rate, u=t/decay;
        const p=hz*tau*(t+.0015*(1-exp(-54*t)));
        const resonances=sin(p)+.62*sin(1.79*p)+.47*sin(3.24*p);
        const edge=.41*sin(5.93*p)+.21*sin(8.38*p)+.14*sin(11.42*p);
        const click=bolt(noise())*exp(-84*t)+panel(noise())*exp(-3.6*u);
        mix[offset+i]+=gain*fade(t/.0017)*tanh(.54*resonances*exp(-1.6*u)+edge*exp(-2.1*u)+2.65*click);
    }
}
buckle(.002,138,.88,.21);
buckle(.058,291,.56,.17);
buckle(.153,191,.32,.12);
buckle(.282,398,.18,.11);

// El flujo inicial es grave y ancho. El soplido del borde persiste mientras
// descienden la presión y la altura de la resonancia de la abertura.
const body=lowpass(190), wall=lowpass(82), air=lowpass(4850), middle=lowpass(1580);
const rumble=lowpass(475), fluctuation=lowpass(10), flutter=lowpass(29), reed=lowpass(11);
let whistle=0, cavity=0;
for(let i=0;i<mix.length;i++){
    const t=i/rate;
    const pressure=exp(-.36*t)*fade((duration-.03-t)/1.69);
    const gust=max(.54,min(1.5,1+9*fluctuation(noise())+4*flutter(noise())));
    const pulse=fade((t-.065)/.085)*exp(-3.2*t);
    const surge=fade((t-.075)/.124)*pressure*(.94+.29*exp(-1.9*t));
    const n=air(noise()), band=middle(n), low=rumble(band);
    const bass=body(noise()), hull=wall(noise());
    const rush=1.4*(band-low)+.89*low+(.3+.48*pressure)*(n-band);
    const tremor=reed(noise());
    whistle+=tau*(378+720*pressure+29*gust+404*tremor)/rate;
    cavity+=tau*(109+162*pressure+125*tremor)/rate;
    const breath=fade((t-.134)/.46)*((.105+1.3*tremor)*sin(whistle)+.061*sin(cavity));
    mix[i]+=pulse*tanh(5.2*hull+2.6*bass)+surge*tanh(gust*(rush+breath+1.64*bass));
}

// Reflexiones cortas de cabina, cada vez con menos agudos.
const direct=mix.slice();
for (const [delay,gain,hz] of [[.007,.17,4850],[.018,.14,2510],[.032,.11,1820],[.054,.085,980],[.089,.045,690]]) {
    const lag=frames(delay), bounce=lowpass(hz);
    for(let i=lag;i<mix.length;i++) mix[i]+=gain*bounce(direct[i-lag]);
}
const dc=lowpass(36), high=lowpass(8600);
let peak=0, power=0;
for(let i=0;i<mix.length;i++){
    const raw=high(mix[i]), t=i/rate;
    const s=mix[i]=tanh(.93*(raw-dc(raw)))*fade(t/.0015)*fade((duration-t)/.08);
    peak=max(peak,Math.abs(s)); power+=s*s;
}
if(!(power>0 && Number.isFinite(power))) throw Error('Señal de fuga inválida');
const gain=min(amp(-25.5)/sqrt(power/mix.length),amp(-8.5)/peak);
const pcm=Buffer.alloc(mix.length*2);
for(let i=0;i<mix.length;i++) pcm.writeInt16LE(round(mix[i]*gain*32767),i*2);
const encoded=spawnSync(ffmpeg,['-nostdin','-v','error','-f','s16le','-ar',String(rate),'-ac','1','-i','pipe:0',
    '-bitexact','-c:a','libvorbis','-q:a','5','-f','ogg','pipe:1'],{input:pcm,windowsHide:true});
if(encoded.error || encoded.status!==0 || encoded.stdout.toString('ascii',0,4)!=='OggS')
    throw encoded.error || Error(String(encoded.stderr));
mkdirSync(dir,{recursive:true});
writeFileSync(new URL('leak.ogg',dir),encoded.stdout);
