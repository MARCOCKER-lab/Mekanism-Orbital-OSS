// Guías de montaje de la línea Falcon, del puente de integración y del ascensor.
// El plano de rodadura está a 6/16 del apoyo. Rail.java gira también su colisión.
export function via({tex,model,full,both}){
 const edge=0xa0a4a5, iron=0x737779, gray=0x515557, dark=0x303233, black=0x18191a;
 const lip=0xeee5c3, amber=0xe1a036;
 // Perfil I. Las bandas longitudinales no tienen tapajuntas en las fronteras
 // del bloque. La junta de la pletina queda sobre el durmiente, bajo la guía.
 tex('mat_via_cabeza',0xa8acad,({r})=>{
   for(const [x,c] of [0x72787a,0xe1e5e4,0xb5babb,0x777d7e].entries())r(4*x,0,4,16,c);
 },16,16,2);
 tex('mat_via_canto',gray,({r})=>{
   r(0,0,16,5,edge);r(0,5,16,6,iron);r(0,11,16,5,dark);
 },16,16,2);
 tex('mat_via_zapata',gray,({r})=>{
   for(const [x,c] of [iron,gray,0x404344,dark,dark,0x404344,gray,iron].entries())r(2*x,0,2,16,c);
   r(0,7,16,1,0x2b2c2d);r(0,8,16,1,0x68696a);
 },16,16,2);
 tex('mat_via_base',gray,({r,rim})=>{
   rim(0,0,16,16,iron,black,dark);r(1,2,14,12,gray);
   for(const x of [1,12]){
     r(x,4,3,8,black);r(x,4,3,6,iron);r(x+1,6,1,4,edge);
   }
 },16,16,3);
 // Un patín y dos bridas con perno por traviesa. La única pieza pulida es
 // la superficie que pisan los rodillos. El alma se mantiene más oscura.
 model('riel',b=>{
   b(0,0,4,16,1.5,12,{up:'via_base',all:'dk'},full);
   b(4,1.5,0,12,2.5,16,{up:'via_zapata',down:'wire',all:'dk'},full);
   b(7,2.5,0,9,4.5,16,'wire');
   b(6,4.5,0,10,6,16,{up:'via_cabeza',down:'alloy',east:'via_canto',west:'via_canto',all:'bolt'},full);
   for(const x of [4,10])b(x,2.5,6, x+2,3.5,10,{up:'bolt',all:'wire'},full);
 });
 // El carro de pie es el torno de arrastre. Los dos rodillos libres guían el
 // paso de la cuna a ambos lados del motorreductor. No usa tomas ni pantallas.
 tex('mat_via_rodillo',iron,({r})=>{
   for(const [y,c] of [dark,gray,iron,edge,0xc7c9c8,iron,gray,dark].entries())r(0,2*y,16,2,c);
   for(const x of [1,14])r(x,0,1,16,gray);
 },16,16,3);
 tex('mat_via_motor',dark,({r,rim,oct})=>{
   rim(0,0,16,16,iron,black,gray);
   rim(1,1,14,14,edge,dark);
   oct(2,2,12,12,3,black);oct(3,3,10,10,3,iron);
   oct(4,4,8,8,2,dark);oct(5,5,6,6,2,amber);
   r(7,7,2,2,gray);r(7,7,2,1,lip);
 },16,16,3);
 model('carro',b=>{
   b(0,0,0,16,2,16,{up:'cast',all:'dk'},full);
   b(1,2,1,15,7,15,both('vent','wire'),full);
   for(const z of [0,15])b(0,6,z,16,7,z+1,'alloy');
   for(const x of [0,13]){
     b(x,7,0,x+3,8,16,both('wire','cast'),full);b(x,9,0,x+3,14,16,both('wire','cast'),full);
     b(x,14,0,x+3,15,16,{up:'via_cabeza',all:'dk'},full);
     b(x+.25,8,0,x+2.75,9,16,'stripe');
   }
   b(3,7,0,13,10,16,both('wire','dk'),full);
   for(const z of [1,9]){
     b(3,10,z,13,15,z+6,{up:'via_rodillo',all:'bolt'},full);
     b(4,15,z+1,12,16,z+5,{up:'via_rodillo',all:'alloy'},full);
     for(const x of [0,15]){
       // Cubo exterior de la caja, a ras del costado y sin invadir el cabezal.
       b(x,2,z,x+1,7,z+6,{east:'via_motor',west:'via_motor',all:'wire'},full);
     }
   }
 });
}
