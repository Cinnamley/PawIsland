package com.cinnamley.pawisland;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

/** Transient, local-only banner. No notification title or body is retained. */
final class DeviceCard extends FrameLayout {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextView primary,secondary;
    private final ImageView icon;
    private final boolean motion;
    private long start;
    private int accent,life;
    private final float s;
    DeviceCard(Context c,float scale,boolean animate){
        super(c);s=scale;motion=animate;setWillNotDraw(false);
        icon=new ImageView(c);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        place(icon,12,10,26,26);
        primary=line(14,true);place(primary,49,3,-1,22);
        secondary=line(11,false);place(secondary,49,23,-1,18);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
    }
    private void place(View v,int x,int y,int w,int h){
        LayoutParams lp=new LayoutParams(w<0?-1:Math.round(w*s),Math.round(h*s));
        lp.leftMargin=Math.round(x*s);lp.topMargin=Math.round(y*s);
        if(w<0)lp.rightMargin=Math.round(17*s);addView(v,lp);
    }
    private TextView line(float size,boolean bold){
        TextView t=new TextView(getContext());
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,s*size);
        t.setTextColor(bold?0xfff8fbff:0xffc5d0e6);
        t.setGravity(Gravity.CENTER_VERTICAL);t.setIncludeFontPadding(false);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setSingleLine();t.setEllipsize(android.text.TextUtils.TruncateAt.END);return t;
    }
    void bind(String name,String detail,Drawable logo,int color,long since,int duration){
        primary.setText(name);secondary.setText(detail);icon.setImageDrawable(logo);
        setContentDescription(name+", "+detail);
        accent=color;start=since;life=duration;
        if(motion&&SystemClock.uptimeMillis()-start<100){
            setAlpha(.25f);setTranslationY(-7*s);
            animate().alpha(1).translationY(0).setDuration(180).start();
        }
        invalidate();
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),r=14*s;
        float t=Math.min(1,Math.max(0,(SystemClock.uptimeMillis()-start)/(float)life));
        p.setStyle(Paint.Style.FILL);p.setColor(0xf509101e);
        c.drawRoundRect(0,0,w,h,r,r,p);
        p.setColor(accent);p.setAlpha(38);c.drawCircle(25*s,h*.5f,18*s,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(s);p.setAlpha(78);
        c.drawRoundRect(s,s,w-s,h-s,r,r,p);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(1.6f*s);p.setAlpha(218);
        if(motion){
            c.drawLine(r,h-s*1.5f,r+(w-2*r)*(1-t),h-s*1.5f,p);
            if(t<1)postInvalidateDelayed(32);
        }
        super.onDraw(c);
    }
}
