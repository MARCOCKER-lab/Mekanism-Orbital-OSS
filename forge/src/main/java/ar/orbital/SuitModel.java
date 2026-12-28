package ar.orbital;


import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.*;
import java.util.*;

final class SuitModel extends HumanoidModel<LivingEntity>{
    static final Map<String,SuitModel> cache=new HashMap<>();
    static final int SHELL=0,SEAL=1,METAL=2,SOFT=3,BAND=4,VISOR=5,LAMP=6,SOLE=7,PANEL=8,FLAG=9,GLINT=10,OXY=11,MESH=12,ACCENT=13;
    static SuitModel select(boolean eva,EquipmentSlot slot){
        return cache.computeIfAbsent((eva?"eva":"cabina")+slot,k->new SuitModel(model(eva,slot)));
    }
    SuitModel(ModelPart root){super(root);}
    static void box(CubeListBuilder b,int mat,float x,float y,float z,float w,float h,float d){
        b.texOffs((mat%4)*64,(mat/4)*32).addBox(x,y,z,w,h,d);
    }
    static ModelPart model(boolean eva,EquipmentSlot slot){
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        for(String key:List.of("head","hat","body","right_arm","left_arm","right_leg","left_leg")){
            CubeListBuilder b=CubeListBuilder.create();int s=key.startsWith("right")?-1:1;
            if(eva)exterior(b,key,slot,s);
            else cabin(b,key,slot,s);
            root.addOrReplaceChild(key,b,PartPose.ZERO);
        }
        return LayerDefinition.create(mesh,256,128).bakeRoot();
    }
    // A low-profile pressure suit fits between the seat and the shoulder harness.
    private static void cabin(CubeListBuilder b,String key,EquipmentSlot slot,int s){
        if(key.equals("head")&&slot==EquipmentSlot.HEAD){
            box(b,SHELL,-4.56f,-8.59f,-4.56f,9.12f,9.12f,9.12f);
            box(b,SHELL,-3.79f,-8.96f,-3.84f,7.58f,.44f,7.68f);
            box(b,SEAL,-4.61f,-6.77f,-4.82f,9.22f,4.54f,9.46f);
            box(b,VISOR,-4.38f,-6.55f,-4.96f,8.76f,4.07f,.41f);
            box(b,GLINT,-3.61f,-6.36f,-5.02f,3.3f,.24f,.12f);
            for(int i:new int[]{-1,1}){
                box(b,SHELL,i*3.94f-.68f,-3.38f,-5.04f,1.36f,1.82f,1.23f);
                box(b,SHELL,i*3.16f-.48f,-2.85f,-5.02f,.96f,1.58f,1.01f);
                box(b,METAL,i*4.63f-.37f,-5.97f,-1.49f,.74f,3.18f,3.02f);
                box(b,BAND,i*4.98f-.16f,-5.52f,-.97f,.32f,2.26f,1.94f);
            }
            box(b,SHELL,-2.88f,-2.21f,-4.89f,5.76f,1.96f,.51f);
            box(b,MESH,-1.28f,-1.56f,-4.99f,2.56f,.6f,.34f);
            box(b,SEAL,-4.59f,-.52f,-4.6f,9.18f,.87f,9.2f);
        }
        if(slot==EquipmentSlot.CHEST&&key.equals("body")){
            box(b,SOFT,-4.32f,.04f,-2.32f,8.64f,11.98f,4.64f);
            box(b,SHELL,-4.4f,.67f,-2.53f,8.8f,4.29f,5.06f);
            box(b,SEAL,-4.44f,.02f,-2.58f,8.88f,1.17f,5.16f);
            box(b,BAND,-4.43f,4.52f,-2.6f,8.86f,.65f,5.2f);
            box(b,METAL,-.29f,1.2f,-2.58f,.58f,8.86f,.36f);
            box(b,SEAL,1.14f,2.08f,-2.86f,2.25f,1.44f,.53f);
            box(b,LAMP,1.46f,2.42f,-2.98f,1.58f,.52f,.19f);
            box(b,SEAL,-4.42f,9.35f,-2.53f,8.84f,1.6f,5.06f);
            box(b,METAL,-.86f,9.19f,-2.78f,1.72f,1.97f,.45f);
            for(int i:new int[]{-1,1}){
                box(b,BAND,i*3.71f-.4f,5.08f,-2.47f,.8f,4.34f,.41f);
                box(b,METAL,i*3.64f-.61f,9.45f,-2.75f,1.22f,1.42f,.52f);
            }
        }
        if(slot==EquipmentSlot.CHEST&&key.endsWith("_arm")){
            float x=s-2.29f;
            box(b,SOFT,x,-2.27f,-2.29f,4.58f,12.55f,4.58f);
            box(b,SHELL,x-.06f,-2.36f,-2.37f,4.7f,3.44f,4.74f);
            box(b,FLAG,s*3.34f-.12f,-1.83f,-1.58f,.24f,2.21f,3.16f);
            box(b,BAND,x-.07f,1.04f,-2.39f,4.72f,.61f,4.78f);
            box(b,BAND,x-.05f,7.07f,-2.35f,4.68f,.58f,4.7f);
            box(b,SEAL,x-.08f,7.7f,-2.38f,4.74f,2.67f,4.76f);
        }
        if(key.endsWith("_leg")){
            if(slot==EquipmentSlot.LEGS){
                box(b,SOFT,-2.28f,-.17f,-2.29f,4.56f,11.84f,4.58f);
                box(b,BAND,s*2.22f-.19f,.02f,-2.32f,.38f,8.77f,1.51f);
                box(b,SHELL,-1.68f,4.66f,-2.45f,3.36f,2.64f,.36f);
            }
            if(slot==EquipmentSlot.FEET){
                box(b,SEAL,-2.31f,8.58f,-2.39f,4.62f,3.22f,4.82f);
                box(b,BAND,-2.35f,8.43f,-2.48f,4.7f,.64f,4.96f);
                box(b,SOLE,-2.34f,10.64f,-2.86f,4.68f,1.66f,5.3f);
            }
        }
    }
    private static void exterior(CubeListBuilder b,String key,EquipmentSlot slot,int s){
        if(key.equals("head")&&slot==EquipmentSlot.HEAD){
            box(b,SEAL,-4.6f,-8.5f,-4.6f,9.2f,9,9.2f);
            box(b,SHELL,-4.4f,-9.05f,-4.42f,8.8f,2,8.9f);
            box(b,SHELL,-4.85f,-7.9f,-3.7f,9.7f,7.9f,8.55f);
            box(b,METAL,-4.5f,-7.5f,-4.93f,9,6.45f,1.35f);
            box(b,SEAL,-4.4f,-7.25f,-5.08f,8.8f,6,1);
            box(b,VISOR,-4,-6.98f,-5.22f,8,5,1);
            box(b,GLINT,-3.6f,-6.83f,-5.29f,4.1f,.42f,.15f);
            box(b,SHELL,-4.2f,-1.71f,-5.17f,8.4f,1.95f,2.1f);
            box(b,METAL,-3.72f,-8.56f,-5.47f,7.44f,1.04f,1.58f);
            box(b,SHELL,-3.64f,-8.68f,-5.61f,7.28f,.73f,1.8f);
            box(b,MESH,-2,-1.42f,-5.25f,4,1.25f,.4f);
            for(int i:new int[]{-1,1}){
                box(b,METAL,i*4.8f-.6f,-6.1f,-2.2f,1.2f,4,4.5f);
                box(b,BAND,i*5.3f-.32f,-5.65f,-1.5f,.64f,3.05f,3);
                box(b,LAMP,i*3.74f-.5f,-1.2f,-5.35f,1,.45f,.4f);
                box(b,SEAL,i*4.43f-.94f,-8.84f,-5.58f,1.88f,2.24f,2.55f);
                box(b,LAMP,i*4.43f-.64f,-8.49f,-5.73f,1.28f,1.31f,.34f);
                box(b,METAL,i*4.78f-.49f,-6.65f,-4.77f,.98f,5.9f,2.82f);
            }
        }
        if(slot==EquipmentSlot.CHEST){
            if(key.equals("body")){
                box(b,SOFT,-4.28f,.1f,-2.36f,8.56f,11.82f,4.72f);
                box(b,SHELL,-4.55f,.76f,-2.7f,9.1f,7.47f,5.45f);
                box(b,METAL,-4.47f,.08f,-3.05f,8.94f,1.4f,6.1f);
                box(b,SEAL,-4.4f,9.34f,-2.7f,8.8f,2.15f,5.45f);
                box(b,METAL,-1.38f,9.3f,-2.9f,2.76f,2.2f,.62f);
                box(b,LAMP,-.7f,10,-3.05f,1.4f,.5f,.32f);
                for(int i:new int[]{-1,1}){
                    box(b,BAND,i*3.25f-.48f,1.4f,-2.93f,1,7.95f,.4f);
                    box(b,METAL,i*3.34f-.68f,7.45f,-3.46f,1.36f,1.7f,1.74f);
                }
                box(b,METAL,-2.94f,2.21f,-3.68f,5.88f,4.94f,1.08f);
                box(b,SEAL,-2.71f,2.4f,-3.82f,5.42f,4.51f,.67f);
                box(b,PANEL,-2.5f,2.6f,-3.94f,5,4,.58f);
                box(b,SEAL,-4.2f,1,2.42f,8.4f,9.5f,4);
                box(b,SHELL,-3.75f,.52f,3.2f,7.5f,10,3.7f);
                box(b,MESH,-2.5f,2.7f,6.7f,5,3,.46f);
                box(b,LAMP,-2.5f,7.6f,6.8f,5,.7f,.3f);
                for(int i:new int[]{-1,1}){
                    box(b,OXY,i*3.68f-1,1.6f,3.7f,2,7,2.6f);
                    for(int j:new int[]{2,7})box(b,METAL,i*3.68f-1.08f,j,3.62f,2.16f,.8f,2.8f);
                    box(b,SEAL,i*3.34f-.49f,7.81f,-3.68f,.98f,.98f,.43f);
                    box(b,ACCENT,i*3.34f-.31f,7.99f,-3.82f,.62f,1.66f,.7f);
                    box(b,ACCENT,i*3.98f-.75f,9.04f,-3.73f,1.5f,.68f,1.38f);
                    box(b,ACCENT,i*4.47f-.36f,9.08f,-2.81f,.72f,.71f,6.98f);
                }
                box(b,METAL,2.4f,-2.4f,4.7f,.52f,3.7f,.52f);
            }
            if(key.endsWith("_arm")){
                float x=s-2.33f;
                box(b,SOFT,x,-2.1f,-2.31f,4.66f,12.35f,4.62f);
                // Independent shoulder yokes and forearm telemetry move with the arms.
                float center=s*1.54f;
                box(b,SEAL,center-2.76f,-3.04f,-2.86f,5.52f,5.29f,5.72f);
                box(b,SHELL,center-2.84f,-2.74f,-3.08f,5.68f,3.72f,6.16f);
                box(b,SHELL,center-2.44f,-3.42f,-2.63f,4.88f,.81f,5.26f);
                box(b,BAND,center-2.79f,.73f,-3.14f,5.58f,.91f,6.28f);
                box(b,METAL,center-1.84f,-1.96f,-3.24f,3.68f,1.45f,.46f);
                box(b,LAMP,center-1.4f,-1.61f,-3.42f,2.8f,.67f,.3f);
                box(b,SHELL,x-.04f,4.64f,-2.39f,4.74f,3.94f,4.78f);
                if(s>0){
                    box(b,METAL,x+.44f,4.98f,-2.78f,3.78f,2.21f,.83f);
                    box(b,SEAL,x+.72f,5.21f,-2.94f,3.22f,1.71f,.45f);
                    box(b,LAMP,x+1.05f,5.58f,-3.03f,2.56f,.84f,.18f);
                }
                box(b,METAL,x-.11f,7.64f,-2.5f,4.88f,.99f,5);
                box(b,SOLE,x,8.7f,-2.33f,4.66f,1.99f,4.66f);
                box(b,FLAG,s*4.38f-.15f,-2.23f,-1.8f,.3f,2.61f,3.63f);
            }
        }
        if(key.endsWith("_leg")){
            if(slot==EquipmentSlot.LEGS){
                box(b,SOFT,-2.15f,-.1f,-2.29f,4.3f,11.6f,4.58f);
                box(b,SHELL,-2.16f,.5f,-2.42f,4.32f,4.7f,4.84f);
                box(b,METAL,-1.84f,5.4f,-2.64f,3.68f,2.3f,.6f);
                box(b,SEAL,-1.45f,5.76f,-2.83f,2.9f,1.61f,.53f);
                box(b,BAND,s*2.18f-.47f,1.6f,-1.8f,.94f,2.2f,3.6f);
            }
            if(slot==EquipmentSlot.FEET){
                box(b,SHELL,-2.22f,8,-2.5f,4.44f,3.5f,4.95f);
                box(b,BAND,-2.25f,8.25f,-2.55f,4.5f,.88f,5.06f);
                box(b,METAL,-2.22f,10,-3.34f,4.44f,1.8f,5.2f);
                box(b,SOLE,-2.34f,11.28f,-3.39f,4.68f,.9f,6.12f);
            }
        }
    }
}
