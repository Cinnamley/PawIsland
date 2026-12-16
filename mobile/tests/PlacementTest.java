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
            count++;
        }
        System.out.println(count+" placements passed");
    }
}
