import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

// Run from the project root with java tools/CruciblePanel.java
class CruciblePanel {
    static final BufferedImage image = new BufferedImage(310,184,BufferedImage.TYPE_INT_ARGB);
    static final Graphics2D g = image.createGraphics();
    static void box(int x,int y,int w,int h,int rgb) {
        g.setColor(new Color(rgb)); g.fillRect(x,y,w,h);
    }
    static void plate(int x,int y,int w,int h,int fill,int light,int shade) {
        box(x,y,w,h,shade); box(x,y,w-1,h-1,light); box(x+1,y+1,w-2,h-2,fill);
    }
    static void bolt(int x,int y) {
        plate(x-2,y-2,5,5,0xb87543,0xffd18a,0x291913); box(x-1,y,3,1,0x503322);
    }
    public static void main(String[] args) throws Exception {
        plate(0,0,310,184,0x72412c,0xffcf85,0x190f10);
        plate(2,2,306,180,0x192024,0xc48a54,0x492c21);
        plate(5,5,300,174,0x263438,0x0e1316,0x91633f);
        for(int x:new int[]{5,305}) for(int y:new int[]{5,88,179}) bolt(x,y);
        for(int x:new int[]{24,191}) box(x,7,1,171,0x101719);
        for(int i=0;i<11;i++) plate(11,101+i*7,8,4,0x101619,0x101619,0x526264);
        plate(10,24,9,57,0x0d1417,0xbb8654,0x4c3024);
        for(int i=0;i<11;i++) box(19,78-i*5,i%2==0?4:2,1,0xdaa66a);
        for(int y:new int[]{25,43,61,104,122,140,162}) for(int x=28;x<=172;x+=18) {
            plate(x-1,y-1,18,18,y<80?0x302727:0x192326,0x0b1012,y<80?0x966144:0x536164);
            box(x,y,16,2,0x111719);
        }
        plate(9,83,180,9,0x110f10,0xbb8654,0x4c3024);
        for(int x=14;x<185;x+=9) plate(x,83,3,9,0x604637,0xbb8654,0x4c3024);
        plate(195,22,106,132,0x131d20,0x0b1012,0x856047);
        int r=32;
        for(int color:new int[]{0x080f11,0xc78a52,0x66412d,0x66412d,0xefb56b,0x35201a,0x171417}) {
            for(int y=-r;y<=r;y++) {
                int a=(int)sqrt(r*r-y*y); box(248-a,56+y,2*a+1,1,color);
            }
            r--;
        }
        for(int i=0;i<8;i++) bolt(248+(int)round(29*cos(i*PI/4)),56+(int)round(29*sin(i*PI/4)));
        plate(197,159,18,18,0x15191a,0x0b1012,0xad7948);
        // Preserve the hardware and shade the two TFC textures underneath it.
        for(int y=0;y<184;y++) for(int x=0;x<310;x++) {
            int alpha = switch(image.getRGB(x,y) & 0xffffff) {
                case 0x263438 -> 64;
                case 0x131d20 -> 152;
                case 0x302727, 0x192326, 0x15191a -> 121;
                default -> 255;
            };
            if(alpha<255) image.setRGB(x,y,(alpha<<24)|0x0a0d10);
        }
        ImageIO.write(image,"png",new File("src/main/resources/assets/vaporeora/textures/gui/large_crucible.png"));
    }
}
