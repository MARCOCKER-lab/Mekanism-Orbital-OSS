// Fondos mono de cabina. Sólo genera cabin.ogg y thrust.ogg.
// Desde forge, definir FFMPEG si hace falta y ejecutar node cabina.mjs.
import { mkdirSync, writeFileSync } from 'node:fs';
import { spawnSync } from 'node:child_process';

const dir = new URL('./src/main/resources/assets/mekorbital/sounds/', import.meta.url);
mkdirSync(dir, { recursive: true });
const rate = 44100, tau = 2 * Math.PI;
const { abs, cos, exp, max, min, sin, sqrt, tanh } = Math;
const db = n => 10 ** (n / 20);
let seed;
const noise = () => ((seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 2147483648) - 1;
function low(hz) {
    const k = 1 - exp(-tau * hz / rate);
    let y = 0;
    return x => (y += k * (x - y));
}
function mode(hz, width) {
    // Resonancia de un panel, excitada por ruido de banda ancha.
    const r = exp(-Math.PI * width / rate), a = 2 * r * cos(tau * hz / rate);
    const k = sqrt(1 - r * r) * sin(tau * hz / rate);
    let y = 0, z = 0;
    return x => {
        const out = k * x + a * y - r * r * z;
        z = y;
        return y = out;
    };
}
function render(name, seconds, rms, ceiling, generate) {
    const size = rate * seconds, samples = new Float64Array(size);
    const dc = low(25), sub = low(23), roll = low(6800);
    // Frecuencias enteras en ciclos por vuelta. La primera vuelta estabiliza
    // todos los filtros con exactamente la misma excitación que la segunda.
    for (let lap = 0; lap < 2; lap++) {
        seed = 38721 + size;
        for (let i = 0; i < size; i++) {
            let v = generate(i * tau / size);
            v -= dc(v);
            samples[i] = roll(v - sub(v));
        }
    }
    let peak = 0, sum = 0, seam = 0, delta = Infinity;
    for (let i = 0; i < size; i++) {
        const v = samples[i];
        sum += v * v;
        peak = max(peak, abs(v));
        // Colocar la unión cerca de un cruce por cero casi horizontal.
        const step = abs(v) + abs(samples[(i + size - 1) % size]);
        if (step < delta) { seam = i; delta = step; }
    }
    if (!Number.isFinite(sum) || sum <= 0) throw Error(name);
    const gain = min(db(rms) / sqrt(sum / size), db(ceiling) / peak);
    const pcm = Buffer.alloc(size * 2);
    for (let i = 0; i < size; i++) pcm.writeInt16LE(Math.round(32767 * gain * samples[(i + seam) % size]), 2 * i);
    const result = spawnSync(process.env.FFMPEG || 'ffmpeg', [
        '-nostdin', '-v', 'error', '-f', 's16le', '-ar', String(rate), '-ac', '1', '-i', 'pipe:0',
        '-bitexact', '-c:a', 'libvorbis', '-q:a', '5', '-f', 'ogg', 'pipe:1'
    ], { input: pcm, windowsHide: true, maxBuffer: 8 * 1024 * 1024 });
    if (result.error || result.status !== 0 || result.stdout.toString('ascii', 0, 4) !== 'OggS')
        throw result.error || Error(String(result.stderr));
    writeFileSync(new URL(name + '.ogg', dir), result.stdout);
}

// Ventilación recirculada, dos impulsores casi al unísono y resonancia del conducto.
{
    const top = low(3100), baffle = low(1400), body = low(355), flutter = low(9);
    const duct = mode(280, 92), fan = mode(147, 21), bearing = mode(617, 54);
    render('cabin', 11, -23.5, -9, p => {
        const w = noise();
        const flow = 1 + .058 * sin(p) + .033 * sin(5 * p) + 4 * flutter(noise());
        const air = top(w) + .62 * baffle(w) + 1.65 * body(w);
        const blade = 1353 * p + .71 * sin(2 * p) + .17 * sin(13 * p);
        const hum = sin(blade) + .36 * sin(2 * blade) + .64 * sin(1337 * p + .58 * sin(3 * p));
        return flow * (.73 * air + .27 * duct(w) + .23 * fan(w) + .085 * bearing(w)) + .049 * hum;
    });
}

// Carga en la estructura. Graves transmitidos por los largueros y pequeñas
// vibraciones de chapa. No hay gases, explosiones ni audio exterior.
{
    const spar = mode(66, 30), frame = mode(107, 47), skin = mode(189, 63);
    const plate = mode(431, 74), bolts = mode(785, 156);
    const gust = low(5), tremor = low(24), thrust = low(165), hiss = low(1280);
    render('thrust', 13, -18.5, -6, p => {
        const w = noise(), load = max(.38, 1 + 14 * gust(noise()) + 4 * tremor(noise()));
        const column = .84 * spar(w) + .54 * frame(w) + .28 * skin(w) + 3.7 * thrust(w);
        const flutter = min(1, .06 + 1.25 * max(0, abs(column) * load - .59));
        const rattle = .26 * plate(w) + .15 * bolts(noise()) + .65 * hiss(noise());
        return tanh(column * .73 * load) + flutter * rattle + .034 * sin(1625 * p + 3.3 * sin(8 * p));
    });
}
