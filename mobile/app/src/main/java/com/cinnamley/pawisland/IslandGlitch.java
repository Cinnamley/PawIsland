package com.cinnamley.pawisland;

import android.graphics.*;

/** Reuse the island's own display list, even when the user shares a single other app. */
@android.annotation.TargetApi(29)
final class IslandGlitch {
    private final RenderNode node=new RenderNode("Island content");
    private final RectF[] slices={new RectF(),new RectF(),new RectF(),new RectF(),new RectF(),new RectF()};
    private final int[] offsets=new int[6];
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
            int rows=power>.62f?3:2;
            for(int i=0;i<rows;i++){
                float y=height*(i+.24f+.46f*fx.lane(side,10+i))/rows;
                float thickness=Math.max(1,Math.min(height*.09f,density*4)*(.45f+power*.55f));
                float shift=Math.min((right-left)*.085f,8*density)*power*(.52f+.48f*fx.lane(side,30+i));
                offsets[count]=(side==i%2?1:-1)*Math.max(1,Math.round(shift));
                RectF band=slices[count++];
                band.set(side==0?left:mid,y,side==0?mid:right,y+thickness);
                c.clipOutRect(band);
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
