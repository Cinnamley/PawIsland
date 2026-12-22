package com.cinnamley.pawisland;

import android.graphics.*;

/** Reuse the island's own display list, even when the user shares a single other app. */
@android.annotation.TargetApi(29)
final class IslandGlitch {
    private final RenderNode node=new RenderNode("Island content");
    private final RectF[] slices=new RectF[18];
    private final int[] offsets=new int[18];
    IslandGlitch(){for(int i=0;i<slices.length;i++)slices[i]=new RectF();}
    Canvas begin(int w,int h){
        node.setPosition(0,0,w,h);
        return node.beginRecording(w,h);
    }
    void end(){node.endRecording();}
    void replay(Canvas c,GlitchMotion fx,float left,float right,float height,float density){
        int count=0;
        float mid=(left+right)*.5f;
        c.save();
        for(int side=0;side<2;side++){
            float power=fx.strength(side);
            if(power<=0)continue;
            int rows=3;
            for(int i=0;i<rows;i++){
                float y=height*(i+.24f+.46f*fx.lane(side,10+i))/rows;
                float thickness=Math.max(1,Math.min(height*.09f,density*4)*(.45f+power*.55f));
                float shift=Math.min((right-left)*.085f,8*density)*power*(.52f+.48f*fx.lane(side,30+i));
                int pieces=fx.pieces(side);
                float start=side==0?left:mid,width=(mid-left)/pieces;
                for(int j=0;j<pieces;j++){
                    int dx=Math.round(shift*fx.fragment(side,i,j));
                    if(dx==0)continue;
                    offsets[count]=(side==(i+j)%2?1:-1)*dx;
                    RectF band=slices[count++];
                    band.set(start+j*width,y,start+(j+1)*width,y+thickness);
                    c.clipOutRect(band);
                }
            }
        }
        c.drawRenderNode(node);
        c.restore();
        for(int i=0;i<count;i++){
            c.save();c.clipRect(slices[i]);c.translate(offsets[i],0);
            c.drawRenderNode(node);c.restore();
        }
    }
}
