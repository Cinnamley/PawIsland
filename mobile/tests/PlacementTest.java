package com.cinnamley.pawisland;
public class PlacementTest {
    public static void main(String[] args){
        int count=0;
        for(int[] screen:new int[][]{{720,1410},{1080,2100},{2280,950},{1440,2800},{600,400}})
        for(int size:new int[]{65,100,150})
        for(int x:new int[]{0,50,100})
        for(int y:new int[]{0,50,100})
        for(int[] panel:new int[][]{{302,54},{492,340},{468,100}}){
            Placement p=new Placement(screen[0],screen[1],3,panel[0],panel[1],size,x,y);
            if(p.x<0||p.y<0||p.x+p.width>screen[0]||p.y+p.height>screen[1]
                ||p.width+0.01<panel[0]*p.scale||p.height+0.01<panel[1]*p.scale)
                throw new AssertionError("Outside safe area");
            if(y==0 && p.y!=0)throw new AssertionError("Extra top gap");
            count++;
        }
        int[] empty=new int[4], edges={1,0,3,2};
        for(int r=0;r<4;r++){
            CameraSpace c=new CameraSpace(1080,2340,r,empty,empty,24,120);
            int[] pads={c.left,c.top,c.right,c.bottom};
            for(int i=0;i<4;i++)if(pads[i]!=(i==edges[r]?144:0))
                throw new AssertionError("Wrong camera edge for rotation "+r);
        }
        CameraSpace fitted=new CameraSpace(1080,2340,0,new int[]{0,130,0,0},new int[]{0,110,0,0},24,120);
        if(fitted.top!=24)throw new AssertionError("Double camera inset");
        CameraSpace partial=new CameraSpace(2340,1080,0,new int[]{30,0,0,0},new int[]{90,0,0,0},24,120);
        if(partial.left!=84||partial.top!=0)throw new AssertionError("Reported cutout takes precedence");
        byte[] fft=new byte[1024];
        fft[0]=100;fft[1]=100;
        for(int v:Bands.levels(fft,48000))if(v!=0)throw new AssertionError("Silence");
        fft[4]=-127;
        int[] levels=Bands.levels(fft,48000);
        if(levels[1]!=100||levels[23]!=0)throw new AssertionError("Bass");
        fft[600]=63;
        if(Bands.levels(fft,48000)[23]<=0)throw new AssertionError("Treble");
        System.out.println(count+" placements passed");
    }
}
