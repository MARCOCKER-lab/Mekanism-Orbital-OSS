// Retorno de B y de la primera etapa ligera. El reloj está en segundos a 20 TPS.
// Este generador independiente solo escribe descent, winch y capture.
import { mkdirSync, writeFileSync } from 'node:fs';
import { spawnSync } from 'node:child_process';

const ffmpeg=process.env.FFMPEG || 'ffmpeg';
const dir=new URL('./src/main/resources/assets/mekorbital/sounds/',import.meta.url);
const rate=44100, tau=2*Math.PI;
const {exp,sin,sqrt,tanh,round,min,max,abs}=Math;
const samples=t=>round(rate*t);
const amp=db=>10**(db/20);
const fade=x=>(x=max(0,min(1,x)),x*x*(3-2*x));
const ramp=(t,start,end)=>fade((t-start)/(end-start));
const oscillator=()=>{
    let phase=0;
    return hz=>sin(phase+=tau*hz/rate);
};
function filter(hz){
    const a=1-exp(-tau*hz/rate);
    let v=0;
    return x=>(v+=a*(x-v));
}
mkdirSync(dir,{recursive:true});

function render(name,duration,rms,ceiling,score){
    const mix=new Float64Array(samples(duration));
    let seed=samples(duration)+15949;
    const noise=()=>((seed=(Math.imul(seed,1664525)+1013904223)>>>0)/2147483648-1);
    function add(start,length,source){
        const offset=samples(start), end=min(samples(length),mix.length-offset);
        for(let i=0;i<end;i++)mix[i+offset]+=source(i/rate);
    }
    // Resonancia de una caja de acero sometida a carga y golpe de un rodillo.
    function strike(start,hz,level,damping){
        const hit=filter(1570), low=filter(128);
        add(start,damping*6,t=>{
            const d=t/damping;
            const p=hz*tau*(t+.0021*(1-exp(-53*t)));
            const ring=sin(p)+.71*sin(1.407*p)+.38*sin(2.365*p);
            const rattle=sin(4.73*p)+.52*sin(7.03*p)+.41*sin(10.64*p);
            const contact=3.4*hit(noise())*exp(-124*t)+7.6*low(noise())*exp(-2.2*d);
            return level*fade(t/.0018)*tanh(contact+.7*ring*exp(-1.6*d)+.36*rattle*exp(-2.6*d));
        });
    }
    function hiss(start,length,level){
        const air=filter(4460), chamber=filter(690), wobble=filter(21);
        add(start,length,t=>{
            const jet=air(noise());
            return level*ramp(t,0,.037)*fade((length-t)/(.69*length))*
                (jet-.73*chamber(jet))*(1+4*wobble(noise()));
        });
    }
    score({add,noise,strike,hiss});
    const dry=mix.slice();
    // Reflexión corta de las dos caras de la torre y respuesta grave del piso.
    for(const [delay,level,hz] of [[.029,.16,3120],[.071,.115,2160],[.13,.102,1410],[.24,.061,680],[.34,.04,430]]){
        const n=samples(delay), wall=filter(hz);
        for(let i=n;i<mix.length;i++)mix[i]+=level*wall(dry[i-n]);
    }
    const rumble=filter(30),infra=filter(22),high=filter(9800);
    let power=0, peak=0;
    for(let i=0;i<mix.length;i++){
        const t=i/rate;
        let v=high(mix[i]);v-=rumble(v);v-=infra(v);
        const s=mix[i]=tanh(v)*ramp(t,0,.0018)*fade((duration-t)/.048);
        peak=max(peak,abs(s));power+=s*s;
    }
    if(!(power>0&&Number.isFinite(power)))throw Error(name);
    const gain=min(amp(rms)/sqrt(power/mix.length),amp(ceiling)/peak);
    const pcm=Buffer.alloc(mix.length*2);
    for(let i=0;i<mix.length;i++)pcm.writeInt16LE(round(mix[i]*gain*32767),2*i);
    const encoded=spawnSync(ffmpeg,['-nostdin','-v','error','-f','s16le','-ar',String(rate),'-ac','1','-i','pipe:0',
        '-bitexact','-c:a','libvorbis','-q:a','5','-f','ogg','pipe:1'],{input:pcm,windowsHide:true});
    if(encoded.error||encoded.status!==0||encoded.stdout.toString('ascii',0,4)!=='OggS')
        throw encoded.error||Error(String(encoded.stderr));
    writeFileSync(new URL(name+'.ogg',dir),encoded.stdout);
}

// El empuje termina al tocar los brazos en el tick 2200. En el Falcon se
// reproduce a 1,12× y la misma caída acaba justo al posar las patas en 2320.
render('descent',14.5,-24,-7,({add,noise,hiss})=>{
    const sub=filter(70), plume=filter(234), thruster=filter(1210), air=filter(5060);
    const distant=filter(251), wind=filter(440), nozzle=filter(750), low=filter(115);
    const fluctuation=filter(8), irregular=filter(22),grain=filter(2500);
    const spool=oscillator(),pump=oscillator();
    let pulse=0,hot=0,cool=0,until=0;
    add(0,14.14,t=>{
        const near=ramp(t,.12,12.15), ground=ramp(t,7.7,12.3);
        const brake=ramp(t,10.15,12.43)*(1-ramp(t,13.02,13.85));
        const rateChange=max(.56,min(1.59,1+9*fluctuation(noise())+3.9*irregular(noise())));
        const gust=1+.13*sin(t*3.14)+.08*sin(t*7.1);
        if(--until<=0){
            const random=(noise()+1)*.5;
            until=samples(.004+.044*random*random);
            pulse=.18+abs(noise())**3;
            cool=exp(-1/samples(.002+.013*random));
        }
        hot+=.22*(pulse-hot);pulse*=cool;
        const turbulence=wind(noise()), soil=low(noise());
        const deep=tanh(rateChange*(8*sub(noise())+4*plume(noise())));
        const roar=1.16*deep+.72*tanh(8*soil)+.49*thruster(noise());
        const spray=air(noise())*.15+grain(noise()*(.18+hot*2.19));
        const sharp=nozzle(roar)+.53*spray+.22*thruster(noise());
        const distantRoar=distant(roar)+2.9*turbulence*gust;
        const whine=.12*spool(188-74*near+23*brake+8*rateChange)+.061*pump(457-138*near+32*brake);
        const engine=(1-near)*distantRoar+near*(sharp+whine)+ground*.26*roar;
        const amplitude=ramp(t,0,1.56)*(.116+.66*near+.21*brake)
            *(1-.52*ramp(t,13.29,13.88))*(1-ramp(t,13.94,14.052));
        return amplitude*engine;
    });
    hiss(13.86,.6,.21);
});

// Un tambor con reductora bajo carga. Los extremos marcan el arranque y el freno.
render('winch',3.5,-28,-11,({add,noise,strike,hiss})=>{
    const field=oscillator(), gear=oscillator(), pulley=oscillator();
    const vibration=filter(204), pump=filter(1060), irregular=filter(17);
    strike(.004,113,.64,.104);
    hiss(.025,.67,.43);
    add(.022,3.414,t=>{
        const run=ramp(t,0,.41)*(1-ramp(t,2.875,3.25));
        const load=.81+.19*sin(5.57*t)+2*irregular(noise());
        const frequency=83+run*76+load*14;
        const roller=pulley(frequency*.086);
        const drive=.35*field(frequency)+.135*gear(frequency*3.027+roller*4);
        const friction=(.9+roller*.15)*(.68*pump(noise())+1.4*vibration(noise()));
        return run*(drive+.34*friction)*(.89+.09*load);
    });
    for(let i=0;i<9;i++)strike(.48+i*.288,91+noise()*9,.105,.055);
    hiss(2.988,.451,.37);
    strike(3.179,99,.5,.145);
});

// La segunda mordaza recibe el peso apenas después de la primera. Los pistones
// amortiguan hasta +0,60 s y recuperan recorrido a +1,35 s.
render('capture',2.2,-23.6,-7.2,({add,noise,strike,hiss})=>{
    const shoe=filter(98), deck=filter(207), cylinder=oscillator(), slide=filter(822);
    strike(.001,67,1.45,.4);
    strike(.037,101,.97,.324);
    strike(.098,251,.56,.168);
    hiss(.053,.86,.67);
    add(0,.932,t=>{
        const u=ramp(t,0,.6);
        const shock=13*shoe(noise())+4*deck(noise());
        const effort=.37*cylinder(166-94*u)+.84*slide(noise());
        return ramp(t,0,.012)*(shock*exp(-4.56*t)+effort*fade((.87-t)/.38));
    });
    strike(.613,75,.7,.236);
    hiss(1.00,.66,.315);
    strike(1.35,88,.38,.176);
    strike(1.402,166,.19,.118);
    strike(1.898,113,.082,.079);
});
