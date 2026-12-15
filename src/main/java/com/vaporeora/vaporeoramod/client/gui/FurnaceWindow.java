package com.vaporeora.vaporeoramod.client.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Local 144 x 78 cutaway. Residual heat lights the lining even when the batch stops. */
public final class FurnaceWindow
{
    private FurnaceWindow() {}

    private static void pipe(GuiGraphics g, int x, int y, int w)
    {
        g.fillGradient(x, y, x+w, y+8, 0xFFC98D5C, 0xFF48291F);
        g.hLine(x, x+w-1, y+1, 0xFFF0BD83);
        for (int i=x+3; i<x+w-2; i+=14)
            g.fillGradient(i, y-2, i+3, y+10, 0xFFBCB7A5, 0xFF3F3A36);
    }

    public static void draw(GuiGraphics g, boolean tower, boolean running, boolean recycling,
                            int heat, int air, double t)
    {
        float warmth = Math.min(1f, heat / 1350f);
        int glow = 0xFF000000 | (49 + (int)(206*warmth)) << 16 | (35 + (int)(108*warmth)) << 8 | 28;
        int left = tower ? 44 : 20;
        int right = 144-left;
        int top = tower ? 6 : 20;
        int floor = tower ? 60 : 63;
        for (int side : new int[]{left, right-8})
        {
            g.fillGradient(side, floor, side+8, 73, 0xFF2B2321, 0xFF726559);
            g.fill(side-3, 72, side+11, 75, 0xFF95755B);
        }
        g.fillGradient(left+7, top+4, right-7, floor, 0xFF160F11, glow);
        for (int y=top+5; y<floor-5; y+=7)
        {
            for (int x : new int[]{left-5,right-2})
                g.fillGradient(x,y,x+7,y+6,0xFFCCA37B,0xFF542F23);
        }
        pipe(g,left-3,top-2,right-left+6);
        pipe(g,left-3,floor-2,right-left+6);
        if (tower)
        {
            for (int i=0; i<10; i++)
            {
                int x=52+i*4;
                int h = running ? 12+(int)(6*Math.sin(i*3.1+t*.42)+5*Math.sin(i+t*.67))+air*3 : 0;
                if (h>0)
                {
                    g.fillGradient(x,49-h,x+4,53,0x22DC3212,0xFFFF902D);
                    g.fillGradient(x+1,49-h/2,x+3,52,0x55FFB927,0xFFFFEE91);
                }
                int y = 49+i%3*2;
                g.fillGradient(x,y,x+4,58,glow,0xFF4C251E);
                g.fill(x,y,x+3,y+2,running ? 0xFFFFDF79 : 0xFF756254);
            }
            if (recycling)
            {
                pipe(g,96,47,26);
                g.fillGradient(111,68,130,74,0xFFCE9164,0xFF654130);
                g.hLine(111,129,68,glow);
                if (running)
                {
                    int y=54+(int)(Math.pow((t%14)/14,2)*12);
                    g.fill(119,y,122,y+3,0xFFFFCB51);
                }
            }
        }
        else
        {
            for (int x=35; x<=104; x+=23)
            {
                g.fillGradient(x,24,x+4,36,0xFFE6B283,0xFF67432B);
                if (running && air>0) g.fillGradient(x,36,x+4,50,0xFFB5FFFF,0x00FFED83);
            }
            for (int i=0; i<30; i++)
            {
                int x=27+3*i;
                int y=47+(running ? (int)(2*Math.sin(i*.75+t*.32)+Math.sin(i-t*.58)) : 0);
                g.fillGradient(x,y,x+3,61,glow,0xFF4D211C);
                g.fill(x,y,x+3,y+2,running ? 0xFFFFD16B : glow);
            }
            if (running) for (int i=0; i<9; i++)
            {
                int x=33+i*9;
                int y=57-(int)((t*.6+i*7)%15);
                g.renderOutline(x,y,3,3,0xFFFFDF83);
                if (y<45) g.hLine(x-2,x+4,y-1,0xFFFFBD47);
            }
        }
        int nozzle = tower ? 45 : 35;
        pipe(g,0,nozzle,left+10);
        if (!tower) pipe(g,right-10,nozzle,left+10);
        if (air>0) for (int i=0; i<3+air; i++)
        {
            int x=left+10+(int)((t*air*1.25+i*7)%(tower ? 13 : 32));
            int y=nozzle+1+i;
            g.hLine(x,x+4,y,0xFF9BE7EA);
            if (!tower) g.hLine(139-x,143-x,y,0xFF9BE7EA);
        }
        if (running)
        {
            for (int i=0; i<8+air*3; i++)
            {
                double age=((t+i*13)%32)/32;
                int x=72+(int)((tower ? 16 : 37)*Math.sin(i*2.4+age*.8));
                int y=45-(int)(age*(tower ? 31 : 18));
                g.fill(x,y,x+1,y+2,i%2==0 ? 0xFFFFEE9D : 0xFFFF9346);
            }
            if (!tower) for (int i=0; i<6; i++)
            {
                int x=69+(int)(4*Math.sin(i+t*.13));
                int y=14-(int)((t*.4+i*3)%15);
                g.fill(x,y,x+6,y+4,0x668C9595);
            }
        }
    }
}