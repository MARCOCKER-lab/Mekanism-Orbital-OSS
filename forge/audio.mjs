// Síntesis original mono para posicionamiento 3D en Minecraft. Frecuencia y tiempos en Hz y segundos.
import { existsSync, mkdirSync, writeFileSync } from 'node:fs';
import { spawnSync } from 'node:child_process';

const ffmpeg = process.env.FFMPEG || 'ffmpeg';
const dir = new URL('./src/main/resources/assets/mekorbital/sounds/', import.meta.url);
mkdirSync(dir, { recursive: true });
const SR = 44100, TAU = 2*Math.PI, dt = 1/SR;
const { min, max, exp, sin, sqrt, tanh } = Math;
const frames = t => Math.round(t*SR);
const db = n => 10**(n/20);
const smooth = x => (x = min(1,max(0,x)), x*x*(3-2*x));
const gate = (t,attack,release,end) => smooth(t/attack)*smooth((end-t)/release);
const lp = hz => {
    let y=0;
    const a=1-exp(-TAU*hz/SR);
    return x => (y+=a*(x-y));
};
const osc = () => {
    let phase=0;
    return hz => sin(phase+=hz*TAU*dt);
};
let rng;
const random = () => (rng=(Math.imul(1664525,rng)+1013904223)>>>0)/4294967296;
const noise = () => random()*2-1;

function encode(url, pcm) {
    const p=spawnSync(ffmpeg,['-nostdin','-v','error','-f','s16le','-ar',String(SR),'-ac','1','-i','pipe:0',
        '-bitexact','-c:a','libvorbis','-q:a','5','-f','ogg','pipe:1'], { input:pcm, windowsHide:true, maxBuffer:8*1024*1024 });
    if(p.error || p.status!==0 || p.stdout.toString('ascii',0,4)!=='OggS') throw p.error || Error(String(p.stderr));
    writeFileSync(url,p.stdout);
}

function render(name,seconds,rms,ceiling,score) {
    rng=Array.from(name).reduce((v,x)=>Math.imul(v,33)+x.charCodeAt(0),7527)>>>0;
    const mix=new Float64Array(frames(seconds));
    function add(start,length,gen) {
        const offset=frames(start), n=min(mix.length-offset,frames(length));
        for(let i=0;i<n;i++) mix[i+offset]+=gen(i/SR,i);
    }
    // Resonancias de la chapa, pestillos y bastidores. El impacto excita varios modos inarmónicos.
    function hit(start,hz,gain,decay=0.16,bright=1) {
        const thud=lp(310), knock=lp(3700), cavity=lp(890);
        add(start,decay*5,t=>{
            const n=noise(), p=(t+.0017*(1-exp(-t*135)))*TAU*hz;
            const ring=.62*sin(p)+.32*sin(1.46*p)+.29*sin(1.87*p)+.15*sin(2.39*p);
            const clank=(.23*sin(4.61*p)+.13*sin(7.72*p)+.09*sin(11.46*p)+.145*sin(13.56*p))*exp(-.33*t/decay);
            const body=(ring+bright*clank)*exp(-2.1*t/decay)+4.65*thud(n)*exp(-1.5*t/decay);
            const clatter=bright*(3.9*cavity(n)*exp(-3.2*t/decay)+2.7*knock(n)*exp(-195*t));
            return gain*smooth(t/.0008)*tanh(.84*(body+clatter));
        });
    }
    function air(start,len,gain,cut=5900) {
        const low=lp(640),top=lp(cut),bore=lp(1240),lfo=lp(9);
        add(start,len,t=>{
            const w=noise(), a=top(w), b=low(a);
            return gain*gate(t,min(.045,len*.08),len*.67,len)*(a-b+1.7*(bore(a)-b))*(1+3.3*lfo(noise()));
        });
    }
    function echo(taps) {
        const copy=mix.slice();
        for(const [delay,level,hz] of taps) {
            const n=frames(delay), tail=lp(hz);
            for(let i=n;i<mix.length;i++) mix[i]+=tail(copy[i-n])*level;
        }
    }
    score({add,hit,air,echo});
    // Eliminar continua y graves inaudibles. Reservar margen para sonidos superpuestos y la codificación Vorbis.
    const rumble=lp(24), infra=lp(19), roll=lp(14400);
    let peak=0, sum=0;
    for(let i=0;i<mix.length;i++){
        let s=roll(mix[i]);s-=rumble(s);s-=infra(s);
        s*=gate(i/SR,.002,.028,seconds);
        mix[i]=s;peak=max(peak,Math.abs(s));sum+=s*s;
    }
    if(!Number.isFinite(sum)||sum<=0) throw Error(name);
    const gain=min(db(rms)/sqrt(sum/mix.length),db(ceiling)/peak), pcm=Buffer.alloc(mix.length*2);
    for(let i=0;i<mix.length;i++) pcm.writeInt16LE(Math.round(mix[i]*gain*32767),2*i);
    encode(new URL(name+'.ogg',dir),pcm);
}

const shop = [[.013,.18,6500],[.029,.12,4400],[.051,.10,2800],[.083,.06,1700]];
const outside = [[.043,.26,4600],[.106,.18,2900],[.17,.17,1470],[.31,.13,940],[.43,.08,630]];

// El servidor enciende a f=1 y dispara engine a f=64. El primer tramo solapa al segundo
// con ruido independiente y fundido de potencia constante para tolerar el desfase de red.
function exhaust(ascent) {
    const end=ascent?19.5:5.5;
    render(ascent?'engine':'start',end,ascent?-22.5:-19.2,-5.8,({add,hit,air,echo})=>{
        if(!ascent) {
            hit(0,102,.38,.1);
            air(.014,.83,.185,3700);
            const pump=osc(), gear=osc(),soil=lp(77),whirr=osc();
            add(0,2.65,t=>{
                const speed=64+278*smooth(t/1.63);
                const whoosh=gate(t,.56,1.93,2.65)*(4.4*soil(noise())+.16*whirr(102-63*smooth(t/.87)));
                return whoosh+.139*gate(t,.15,1.95,2.65)*(pump(speed)+.48*gear(2.93*speed));
            });
            for(const t of [.11,.183,.29,.417,.524,.73]) hit(t,42+random()*28,.49,.21,.14);
        }
        const pressure=lp(65),body=lp(246),edge=lp(1320),airmass=lp(6900),ground=lp(125);
        const flutter=lp(14),turbulence=lp(5),shock=lp(2920),low=lp(470);
        let burst=0,target=0,tail=0,decay=0,rate=0,cut=0;
        const silt=lp(86), broad=lp(390), concuss=lp(152), far=lp(49);
        add(0,end,t=>{
            const wall=ascent?t+3.2:t;
            const power=ascent?sqrt(smooth(t/2.12)):sqrt(smooth((end-t)/2.32))*(.11+.48*smooth(t/.83)+.41*smooth(t/2.63));
            const range=max(0,wall-3.75);
            const distance=(1+.017*range*range)**(-.84);
            const near=1/(1+range*.29);
            const env=gate(t,ascent?.018:.14,ascent?4:.18,end)*power*distance;
            // Un caudal irregular produce pulsos de baja frecuencia y crestas breves de banda ancha.
            const n=noise(), gust=max(.44,min(1.62,1+14*turbulence(noise())+8*flutter(noise())));
            if(--rate<=0) {
                rate=frames(.003+random()**2*.042);target=(.18+random()**2)*gust;
                decay=exp(-dt/(.0015+random()*.011));
                tail=noise()*target;
            }
            burst+=(target-burst)*.18;target*=decay;tail*=decay;
            const deep=pressure(n+tail*.28),lo=body(n),mid=edge(noise()),hi=airmass(noise());
            const growl=tanh((8.1*deep+2.3*lo)*gust);
            const crack=shock(noise()*(.053+burst)*1.48+tail*.62);
            const pressureWave=tanh(10*silt(noise())+2.3*concuss(tail)+2*broad(n));
            const thunder=pressureWave+.45*far(growl);
            const stream=growl+.67*mid+.147*hi+crack;
            const wet=low(stream);
            cut=ground(growl);
            return env*(.98*thunder+near*stream+(1-near)*(.73*wet+.53*cut));
        });
        echo(outside);
    });
}
exhaust(false);
exhaust(true);

render('vent',3.35,-27,-10,({add,air,hit,echo})=>{
    hit(.005,242,.39,.055);
    hit(.08,162,.28,.083);
    air(.05,1.04,.36,6100);
    air(.14,3.1,.68,3950);
    const vortex=lp(350),gust=lp(21),whine=osc();
    add(.1,3,t=>gate(t,.23,1.97,3)*(3.68*vortex(noise())+.053*whine(675-226*t/3+5*sin(t*21)))*(1+4*gust(noise())));
    echo(shop);
});
render('alarm',1.42,-24,-12,({add,echo})=>{
    for(const [start,note] of [[.01,435],[.61,580]]) {
        const reed=osc(),harmonic=osc(),baffle=osc(),air=lp(2200);
        add(start,.57,t=>{
            const hz=note*(1-.027*exp(-26*t)+.003*sin(31*t)-.015*smooth((t-.32)/.18));
            return gate(t,.041,.24,.57)*tanh(1.36*reed(hz)+.41*harmonic(2.009*hz)+.22*baffle(2.992*hz)+.062*air(noise()));
        });
    }
    echo(outside);
});

// Servo de husillo y bomba hidráulica. La conformadora muerde la pieza, trabaja bajo carga y libera.
function drive(add,start,len,level,rpm) {
    const motor=osc(),mesh=osc(),pump=osc(),motorNoise=lp(580),roller=lp(205),jitter=lp(17);
    add(start,len,t=>{
        const u=t/len, weight=smooth((u-.25)/.13)*smooth((.8-u)/.21);
        const speed=rpm*(.37+.71*gate(u,.23,.31,1)-.19*weight+.008*sin(t*29)+jitter(noise())*.15);
        const phase=pump(speed*.23);
        const whir=.65*motor(speed)+.257*mesh(speed*5.011)+.21*phase;
        return level*gate(u,.115,.22,1)*(whir+motorNoise(noise())*1.72+roller(noise())*4.8)*(.88+.12*phase+.3*weight);
    });
}
render('cycle',2.83,-30,-13,({add,air,hit,echo})=>{
    hit(.01,147,.94,.08);hit(.097,241,.55,.053);
    drive(add,.08,2.21,.72,112);
    air(.19,.92,.35,3250);
    for(let i=0;i<8;i++) hit(.52+.104*i,219+noise()*15,.13,.024,.65);
    hit(1.33,64,1.45,.16,.6);hit(1.355,145,.51,.17);
    air(1.375,1.04,.66);
    hit(2.17,101,.83,.102);hit(2.24,288,.32,.068);
    echo(shop);
});
render('weld',1.77,-31,-13,({add,air,echo})=>{
    drive(add,.015,1.54,.27,96);
    air(.032,1.62,.27,2800);
    const arc=lp(5150),hum=osc(),wire=lp(630),buzz=osc();
    let spark=0, hot=0;
    add(.13,1.32,t=>{
        const gap=1-.68*smooth((.052-Math.abs(t-.47))/.044)-.46*smooth((.036-Math.abs(t-.91))/.034);
        if(random()<.0062) spark=.14+random()**3*1.18;
        hot+=.3*(spark-hot);spark*=.979;
        const n=noise();
        const current=hum(100.21);
        return gate(t,.02,.11,1.32)*gap*(.177*tanh(2.6*current)+.08*buzz(803+current*28)+.55*wire(n)+(.36+.18*current+hot*2.8)*arc(n));
    });
    echo(shop);
});
render('motor',2.15,-30.5,-14,({add,air,hit,echo})=>{
    hit(.008,155,.68,.06);drive(add,.034,1.92,.73,137);air(.09,.45,.38,3950);
    hit(1.781,123,.52,.074);echo(shop);
});
render('lock',.51,-31,-14,({hit,air,echo})=>{
    hit(.001,312,.49,.03);air(.014,.21,.54);hit(.079,111,.95,.078);hit(.124,263,.49,.051);echo(shop);
});
render('settle',1.68,-26.5,-10,({hit,air,echo})=>{
    hit(.01,61,1,.18,.28);hit(.075,94,.65,.13,.54);air(.093,1.05,.41,2400);
    hit(.36,77,.37,.13,.6);hit(.655,192,.22,.075);hit(.733,133,.19,.071);echo(outside);
});
render('open',1.31,-30.5,-14,({add,air,hit,echo})=>{
    hit(.006,207,.71,.043);hit(.08,158,.73,.072);air(.04,.66,.86);
    drive(add,.13,.88,.44,146);hit(.917,83,.85,.073);echo(shop);
});

function chime(name,length,notes) {
    render(name,length,-31,-18,({add,hit,echo})=>{
        hit(.003,281,.28,.01,.65);
        for(const [start,len,frequency] of notes) {
            const root=osc(),overtone=osc();
            add(start,len,t=>gate(t,.009,len*.64,len)*(.81*root(frequency)+.09*overtone(2.001*frequency)));
        }
        echo([[.023,.088,2300],[.063,.06,2100]]);
    });
}
chime('click',.15,[[.005,.073,1165]]);
chime('radio',.39,[[.01,.121,777],[.127,.187,1036]]);
chime('scan',.64,[[.013,.14,522],[.13,.165,783],[.25,.26,1044]]);

// Mantener la transmisión original en instalaciones existentes. Recrearla al regenerar desde cero.
const signal=new URL('signal.ogg',dir);
if(!existsSync(signal)){
    rng=51;
    for(const s of [1.2,.6,.2,.27,1.4,4,.65,2]) for(let i=0;i<Math.floor(s*SR);i++) random();
    const pcm=Buffer.alloc(4*SR*2);
    let last=0;
    for(let i=0;i<pcm.length/2;i++){
        const t=i/SR,x=t/4;
        last=.82*last+.18*noise();
        let v=0;
        for(const [start,dur,pitch] of [[.4,.12,750],[.7,.12,750],[1,.12,750],[2.1,.6,175],[3,.6,135]])
            if(t>start&&t<start+dur) v+=sin(TAU*t*pitch)*sin(Math.PI*(t-start)/dur);
        pcm.writeInt16LE(Math.round(12000*min(1,x*40,(1-x)*12)*(.92*v+.08*last)),2*i);
    }
    encode(signal,pcm);
}
