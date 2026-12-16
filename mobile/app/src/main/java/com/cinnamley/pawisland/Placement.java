package com.cinnamley.pawisland;

final class Placement {
    final int width,height,x,y;
    final float scale;
    Placement(int availableWidth,int availableHeight,float density,float panelWidth,float panelHeight,
              int size,int horizontal,int vertical) {
        int gap=Math.min(Math.round(8*density),Math.min(availableWidth,availableHeight)/4);
        int w=availableWidth-2*gap, h=availableHeight-2*gap;
        float base=Math.min(density,Math.min(w/520f,h/350f));
        scale=Math.min(base*size/100f,Math.min(w/panelWidth,h/panelHeight));
        width=Math.min(w,(int)Math.ceil(panelWidth*scale));
        height=Math.min(h,(int)Math.ceil(panelHeight*scale));
        x=gap+Math.round((w-width)*horizontal/100f);
        y=gap+Math.round((h-height)*vertical/100f);
    }
}
