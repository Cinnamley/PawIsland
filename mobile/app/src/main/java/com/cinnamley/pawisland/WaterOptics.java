package com.cinnamley.pawisland;

/** Refraction from air into water. Displacement is expressed in screen pixels. */
final class WaterOptics {
    static float offset(float slope,float depth){
        if(depth<=0||slope==0)return 0;
        double normal=Math.atan(slope);
        double ray=normal-Math.asin(Math.sin(normal)/1.333);
        return (float)(depth*Math.tan(ray));
    }
    static int source(int value,int length,int limit){
        return Math.max(0,Math.min(value,limit-length));
    }
    static boolean hidden(boolean playing,boolean locked,boolean keyboard,boolean immersive,boolean auto){
        return !playing||locked||keyboard||(auto&&immersive);
    }
}
