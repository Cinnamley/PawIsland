package com.cinnamley.pawisland;

// The system already fits bars and cutouts. Only reserve the remaining margin.
final class CameraSpace {
    final int left,top,right,bottom;
    CameraSpace(int w,int h,int rotation,int[] safe,int[] cut,int extra,int fallback){
        boolean known=false;
        for(int n:cut)known|=n>0;
        int[] pad=new int[4];
        for(int i=0;i<4;i++){
            if(cut[i]>0 || (!known && i==(5-rotation)%4)){
                int edge=known?cut[i]:fallback;
                pad[i]=Math.min((i%2==0?w:h)/4,Math.max(0,edge-safe[i])+extra);
            }
        }
        left=pad[0];top=pad[1];right=pad[2];bottom=pad[3];
    }
}
