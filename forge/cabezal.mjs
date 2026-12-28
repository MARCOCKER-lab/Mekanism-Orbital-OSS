// Cabezal de soldadura estacionado en su base. El frente de colocación es el norte.
// Las mismas piezas aparecen sobre el carro circular de Falcon y en el brazo del pórtico.
export function cabezal({tex,model,full,led,both}){
 const rubber=0x17191b, iron=0x34383c, grey=0x52575b, steel=0x848a8e, light=0xb6baba;
 // El aro del reductor y su tornillo central se leen también de perfil en el inventario.
 tex('face_cabezal',iron,({oct,r,px})=>{
   oct(0,0,16,16,4,rubber);
   oct(1,1,14,14,4,steel);
   oct(2,2,12,12,3,grey);
   oct(3,3,10,10,3,iron);
   oct(4,4,8,8,2,rubber);
   oct(5,5,6,6,1,steel);
   r(6,5,4,1,light);r(6,9,4,2,grey);r(6,7,4,2,iron);
   for(const [x,y] of [[7,2],[2,7],[12,7],[7,12]]){r(x,y,2,2,rubber);px(x,y,steel);}
 },16,16,3);
 tex('lid_cabezal',iron,({r,rim})=>{
   rim(0,0,16,16,grey,rubber);
   for(const x of [1,12])rim(x,1,3,14,steel,rubber,grey);
   for(const z of [2,5,8,11]){r(5,z,6,2,rubber);r(5,z,6,1,grey);}
 },16,16,3);
 tex('flank_cabezal',iron,({r,rim})=>{
   rim(0,0,16,16,steel,rubber,grey);
   rim(2,1,12,14,rubber,steel,iron);
   r(5,2,6,12,rubber);r(6,2,4,12,grey);r(6,2,2,12,steel);
   r(2,12,12,2,iron);
 },16,16,3);
 tex('mat_weld_copper',0xbf7546,({rim,r})=>{
   rim(0,0,16,16,0xffc891,0x773d26);
   rim(1,1,14,14,0xe6975d,0x9b542d);
   r(2,2,2,12,0xe89a63);r(12,2,2,12,0xad5c36);
 },16,16,4);
 model('cabezal',b=>{
   // Placa de anclaje, zócalo del carro y mordazas laterales de acero.
   b(0,0,0,16,1.75,16,{up:'@lid_cabezal',down:'cast',all:'dk'},full);
   b(.5,1.75,.75,15.5,3.5,15.25,{up:'@lid_cabezal',down:'dk',all:'wire'},full);
   for(const x of [1,12]){
     b(x,3.5,4,x+3,5.5,14,'dk');
     b(x+.25,5.5,6,x+2.75,12.5,13,both('@flank_cabezal','cast'),full);
     b(x,7.5,6.5,x+3,12.75,12.5,'wire');
     b(x,2.25,.5,x+3,3,.75,'bolt');
   }
   b(5,1.75,.25,11,3.5,.75,'dk');
   b(6,2.25,.125,10,2.95,.25,'glow',led);
   for(const [a,A] of [[.5,4.75],[11.25,15.5]]){
     b(a,8.5,8,A,11.5,11,'alloy');
     b(a===.5?.25:15,7.5,7,a===.5?1:15.75,12.5,12,
       {all:'dk',west:'@face_cabezal',east:'@face_cabezal'},full);
   }

   // Un único eje de rotación para la cabeza, el portaelectrodo y la boquilla.
   const rot={origin:[8,10,9.5],axis:'x',angle:-22.5};
   const section=(z,Z,w,h,m)=>b(8-w/2,10-h/2,z,8+w/2,10+h/2,Z,m,{rot,full:true});
   section(7.5,13.5,6.5,5.5,{all:'cast',north:'dk',south:'vent',up:'@lid_cabezal'});
   section(13.5,14.25,5,4,{all:'dk',south:'vent'});
   section(6,7.5,5.5,5.5,'dk');
   section(5.5,6,5,5,'bolt');
   section(4,5.5,3.5,3.5,'wire');
   section(3.25,4,4.25,4.25,'weld_copper');
   section(1.5,3.25,3,3,'weld_copper');
   section(.85,1.5,1.75,1.75,'dk');
   section(.45,.85,.9,.9,'bolt');
   b(6,12.75,8.5,10,13,10,'dk',{rot});
   b(6.5,13,9,9.5,13.13,9.5,'glow',{...led,rot});

   // Dos líneas de alimentación vuelven bajo la articulación hasta la base.
   for(const x of [5.75,9.25]){
     b(x-.25,3.5,11.75,x+1.25,4.5,13.25,'bolt');
     b(x,4.5,12,x+1,6,13,'dk');
     b(x,5,13,x+1,6,15.5,'dk');
     b(x,6,14.5,x+1,11.5,15.5,'dk');
     b(x,11.5,13.4,x+1,12.5,15.5,'dk');
     b(x-.25,11.25,13.6,x+1.25,12.75,14.25,'bolt');
   }
 });
}
