package com.vaporeora.vaporeoramod.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Model UVs in the original atlas dimensions. Batch the tiles of each layer before shading it. */
public enum FurnacePanel
{
    CONVERTING("converting", 256, new Tile(186,50,32,15), new Tile(58,50,32,15), new Tile(0,0,16,32)),
    SMELTING("smelting", 512, new Tile(32,32,32,32), new Tile(192,96,32,17), new Tile(0,0,32,32));

    private record Tile(int u, int v, int width, int height) {}
    private record Plate(int x, int y, int width, int height, Tile tile, int shade) {}
    private final ResourceLocation texture;
    private final int atlasHeight;
    private final Plate[][] layers;

    FurnacePanel(String name, int height, Tile shell, Tile trim, Tile base)
    {
        texture = ResourceLocation.fromNamespaceAndPath("vaporeora", "textures/block/" + name + "_furnace_red.png");
        atlasHeight = height;
        boolean tower = name.equals("smelting");
        layers = new Plate[][] {
            { new Plate(0,0,288,232,shell,31) },
            { new Plate(7,4,274,18,trim,133),
            new Plate(8,24,60,82,shell,82), new Plate(220,24,60,82,shell,82),
            new Plate(70,24,148,82,base,173), new Plate(8,108,272,34,base,173),
            new Plate(59,145,170,83,base,102), new Plate(12,173,40,41,trim,71),
            new Plate(236,173,40,41,trim,71) },
            { tower ? new Plate(110,32,68,59,shell,13) : new Plate(86,46,116,48,shell,13) }
        };
    }

    private void tile(BufferBuilder buffer, Matrix4f pose, Plate p)
    {
        Tile tile = p.tile;
        int right = p.x + p.width, bottom = p.y + p.height;
        for (int y = p.y; y < bottom; )
        {
            int dy = y % tile.height, h = Math.min(tile.height - dy, bottom - y);
            float v = (tile.v + dy) / (float)atlasHeight, v2 = v + h / (float)atlasHeight;
            for (int x = p.x; x < right; )
            {
                int dx = x % tile.width, w = Math.min(tile.width - dx, right - x);
                float u = (tile.u + dx) / 256f, u2 = u + w / 256f;
                buffer.addVertex(pose, x, y, 0).setUv(u,v);
                buffer.addVertex(pose, x, y+h, 0).setUv(u,v2);
                buffer.addVertex(pose, x+w, y+h, 0).setUv(u2,v2);
                buffer.addVertex(pose, x+w, y, 0).setUv(u2,v);
                x += w;
            }
            y += h;
        }
    }

    public void draw(GuiGraphics g)
    {
        for (Plate[] layer : layers) drawLayer(g, layer);
        for (int x = 5; x <= 283; x += 278)
            for (int y : new int[]{6,107,226}) bolt(g,x,y);
        for (int x : new int[]{12,236})
        {
            for (int y = 179; y <= 203; y += 6)
            {
                g.fill(x+6,y,x+34,y+3,0xff130f10);
                g.hLine(x+6,x+33,y+3,0xffb97d58);
            }
            bolt(g,x+3,176);
            bolt(g,x+36,176);
            bolt(g,x+3,210);
            bolt(g,x+36,210);
        }
    }

    private void drawLayer(GuiGraphics g, Plate[] plates)
    {
        g.flush();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (Plate p : plates) tile(buffer, g.pose().last().pose(), p);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        for (Plate p : plates)
        {
            int x = p.x, y = p.y, w = p.width, h = p.height;
            g.fill(x+2, y+2, x+w-2, y+h-2, (p.shade << 24) | 0x0e0c0f);
            g.renderOutline(x,y,w,h,0xff100e10);
            g.renderOutline(x+1,y+1,w-2,h-2,0xff311e19);
            g.hLine(x+1,x+w-2,y+h-2,0xffac7353);
            g.vLine(x+w-2,y,y+h-1,0xffac7353);
        }
    }

    private static void bolt(GuiGraphics g, int x, int y)
    {
        g.fill(x-2,y-2,x+3,y+3,0xff261617);
        g.fillGradient(x-2,y-2,x+2,y+2,0xffffd496,0xff794733);
        g.hLine(x-1,x+1,y,0xff563326);
    }
}
