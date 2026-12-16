package com.cinnamley.pawisland;

/** Portrait overlay geometry. Inputs are display pixels, drawing units are dp.
 * Origin is the physical top of the display, even with a visible status bar. */
final class CameraDock {
    final float density,cy,radius,wing;
    final int cx,bar,screen,upper;
    CameraDock(int width,float dpi,int status,int centerX,int centerY,int diameter,int trim,int radiusTrim){
        screen=width;
        density=dpi;
        // Some One UI modes report a safe inset but no cutout rectangle.
        bar=Math.round(status>0?status/dpi:width*.094f/dpi);
        cx=centerX>0&&Math.abs(centerX-width/2)<=width*.1f?centerX:width/2;
        float detected=diameter>0?diameter/(2*dpi):width*.021f/dpi;
        radius=Math.max(6,Math.min(16,Math.max(7,Math.min(13,detected))+radiusTrim));
        float mid=centerY>0?centerY/dpi:bar*.54f;
        cy=Math.max(radius+2,Math.min(bar+10,mid+trim));
        // A narrow silhouette leaves space for the system clock and the network icons.
        wing=Math.max(radius+8,Math.min(37,width*.082f/dpi));
        upper=Math.max(bar,(int)Math.ceil(cy+radius+4));
    }
    int width(boolean mini,boolean caption){
        int max=(int)(2*Math.min(cx,screen-cx)/density);
        return Math.min(max,caption?264:mini?180:56);
    }
    int body(boolean mini){return upper+(mini?40:18);}
    int height(boolean mini,boolean caption){return body(mini)+(caption?36:0);}
    int x(int width){return cx-Math.round(width*density/2);}
    static float reveal(float t){
        if(t<=0)return 0;
        if(t>=1)return 1;
        return 1-(1-t)*(1-t)*(1-1.8f*t);
    }
}
