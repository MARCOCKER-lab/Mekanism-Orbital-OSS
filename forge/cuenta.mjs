// Avisos independientes de plataforma. Cada evento termina antes del segundo siguiente
// para poder frenar la secuencia con Abortar o pausarla al descargar el mundo.
import { mkdirSync, writeFileSync } from 'node:fs';
import { spawnSync } from 'node:child_process';

const dir = new URL('./src/main/resources/assets/mekorbital/sounds/', import.meta.url);
const ffmpeg = process.env.FFMPEG || 'ffmpeg';
const rate = 44100, tau = 2*Math.PI;
const { exp, sin, min, max, round, sqrt } = Math;
const samples = seconds => round(seconds*rate);
const amp = db => 10**(db/20);
const fade = x => (x = min(1,max(0,x)), x*x*(3-2*x));
mkdirSync(dir, { recursive:true });

// Una portadora suave con cuerpo una octava por debajo. El transitorio de relé
// comparte el ataque con el tono. Las dos reflexiones tardías se oyen más opacas.
function cue(name, duration, rms, notes) {
    const mix = new Float64Array(samples(duration));
    let seed = 87062;
    for (const [start, hz, len, level] of notes) {
        const offset = samples(start);
        let contact = 0, shell = 0;
        for (let i = 0; i < samples(len); i++) {
            const t = i/rate, u = t/len;
            const phase = tau*hz*(t - .00021*(1-exp(-102*t)));
            const body = sin(phase) + .41*sin(phase*.5) + .096*sin(phase*2.001)*exp(-6*u);
            const env = fade(t/.009)*fade((1-u)/.54)*exp(-.94*u);
            seed = (Math.imul(1664525,seed)+1013904223)>>>0;
            contact += .41*(seed/2147483648 - 1 - contact);
            shell += .085*(contact-shell);
            const relay = fade(t/.002)*exp(-91*t)*(.52*(contact-shell)+.31*sin(tau*188*t));
            mix[offset+i] += level*(body*env+relay);
        }
    }
    const direct = mix.slice();
    for (const [delay, gain, cutoff] of [[.032,.16,3400],[.092,.12,1830],[.163,.08,1130],[.258,.045,740]]) {
        const lag = samples(delay), filter = 1-exp(-tau*cutoff/rate);
        let wall = 0;
        for (let i = lag; i < mix.length; i++) {
            wall += filter*(direct[i-lag]-wall);
            mix[i] += gain*wall;
        }
    }
    let peak = 0, power = 0;
    for (let i = 0; i < mix.length; i++) {
        const s = mix[i] *= fade((mix.length-1-i)/samples(.025));
        peak = max(peak,Math.abs(s));
        power += s*s;
    }
    if (!(power > 0 && Number.isFinite(power))) throw Error(name);
    const gain = min(amp(rms)/sqrt(power/mix.length),amp(-14)/peak);
    const pcm = Buffer.alloc(mix.length*2);
    for (let i = 0; i < mix.length; i++) pcm.writeInt16LE(round(gain*mix[i]*32767),2*i);
    const result = spawnSync(ffmpeg, ['-nostdin','-v','error','-f','s16le','-ar',String(rate),'-ac','1','-i','pipe:0',
        '-bitexact','-c:a','libvorbis','-q:a','6','-f','ogg','pipe:1'], {input:pcm,windowsHide:true});
    if (result.error || result.status !== 0 || result.stdout.toString('ascii',0,4) !== 'OggS')
        throw result.error || Error(String(result.stderr));
    writeFileSync(new URL(name+'.ogg',dir),result.stdout);
}

// [inicio, frecuencia, duración, amplitud]. La quinta y la octava del primer
// aviso se reconocen en los dos pulsos del tramo final. El servidor afina cada uno.
cue('countdown', .94, -26, [[.006,329.63,.175,.77],[.151,493.88,.18,.89],[.315,659.26,.36,1]]);
cue('count_tick', .42, -28, [[.006,659.26,.144,1]]);
cue('count_final', .69, -25, [[.006,493.88,.137,.84],[.17,659.26,.242,1]]);
