package com.example.realwalk;

import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.BufferBuilder;

/** Половина конечности: боковые грани берут свою часть текстуры (смещение off). */
final class HalfBox extends ModelBox {
    private final TexturedQuad[] quads = new TexturedQuad[6];

    HalfBox(ModelRenderer r, int u, int v, int off, float x, float y, float z,
            int dx, int dy, int dz, float d, boolean mirror) {
        super(r, u, v, x, y, z, dx, dy, dz, d);
        float x1 = x - d, y1 = y - d, z1 = z - d;
        float x2 = x + dx + d, y2 = y + dy + d, z2 = z + dz + d;
        if (mirror) { float t = x1; x1 = x2; x2 = t; }
        PositionTextureVertex a = vert(x1, y1, z1), b = vert(x2, y1, z1), c = vert(x2, y2, z1), e = vert(x1, y2, z1);
        PositionTextureVertex f = vert(x1, y1, z2), g = vert(x2, y1, z2), h = vert(x2, y2, z2), i = vert(x1, y2, z2);
        int s = v + dz + off, t = s + dy;
        quads[0] = quad(r, u + dz + dx, s, u + dz + dx + dz, t, g, b, c, h);
        quads[1] = quad(r, u, s, u + dz, t, a, f, i, e);
        quads[2] = quad(r, u + dz, v, u + dz + dx, v + dz, g, f, a, b);
        quads[3] = quad(r, u + dz + dx, v + dz, u + dz + dx + dx, v, c, e, i, h);
        quads[4] = quad(r, u + dz, s, u + dz + dx, t, b, a, e, c);
        quads[5] = quad(r, u + dz + dx + dz, s, u + dz + dx + dz + dx, t, f, g, h, i);
        if (mirror) for (TexturedQuad q : quads) q.flipFace();
    }

    private static PositionTextureVertex vert(float x, float y, float z) {
        return new PositionTextureVertex(x, y, z, 0F, 0F);
    }

    private static TexturedQuad quad(ModelRenderer r, int u1, int v1, int u2, int v2, PositionTextureVertex... p) {
        return new TexturedQuad(p, u1, v1, u2, v2, r.textureWidth, r.textureHeight);
    }

    @Override
    public void render(BufferBuilder buffer, float scale) {
        for (TexturedQuad q : quads) q.draw(buffer, scale);
    }
}
