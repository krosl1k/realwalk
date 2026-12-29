package com.example.realwalk;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.math.MathHelper;

/**
 * Конечность из двух половин с косым стыком: вершины сустава лежат на биссектрисе угла,
 * поэтому обе половины всегда сходятся без щели.
 */
final class Limbs {
    static ModelRenderer split(ModelBase model, ModelRenderer upper, int u, int v, float x, float y,
                               int width, float delta, boolean mirror) {
        // невидимый куб: игре (например, стрелам в теле) нужен непустой список
        upper.cubeList.clear();
        upper.cubeList.add(new ModelBox(upper, u, v, x, y, -2F, width, 12, 4, delta) {
            @Override
            public void render(BufferBuilder buffer, float scale) { }
        });

        ModelRenderer joint = new ModelRenderer(model);
        joint.setRotationPoint(0F, y + 6F, 0F);
        model.boxList.remove(joint);

        Drawer drawer = new Drawer(model, joint, u, v, x, y, width, delta, mirror);
        drawer.textureWidth = upper.textureWidth;
        drawer.textureHeight = upper.textureHeight;
        model.boxList.remove(drawer);
        upper.addChild(drawer);
        return joint;
    }

    private static final class Drawer extends ModelRenderer {
        private final ModelRenderer joint;
        private final int u, v, width;
        private final float x, y, delta;
        private final boolean mirror;

        Drawer(ModelBase model, ModelRenderer joint, int u, int v, float x, float y,
               int width, float delta, boolean mirror) {
            super(model);
            this.joint = joint;
            this.u = u;
            this.v = v;
            this.x = x;
            this.y = y;
            this.width = width;
            this.delta = delta;
            this.mirror = mirror;
        }

        @Override
        public void render(float scale) {
            float angle = MathHelper.clamp(joint.rotateAngleX, -2.2F, 2.2F);
            float k = (float) Math.tan(angle / 2F);
            BufferBuilder buffer = Tessellator.getInstance().getBuffer();

            half(buffer, scale, true, k);
            float jy = joint.rotationPointY * scale;
            GlStateManager.pushMatrix();
            GlStateManager.translate(0F, jy, 0F);
            GlStateManager.rotate((float) Math.toDegrees(angle), 1F, 0F, 0F);
            half(buffer, scale, false, k);
            GlStateManager.popMatrix();
        }

        private void half(BufferBuilder buffer, float scale, boolean upper, float k) {
            float x1 = x - delta, x2 = x + width + delta;
            float z1 = -2F - delta, z2 = 2F + delta;
            if (mirror) { float t = x1; x1 = x2; x2 = t; }
            float joinY = upper ? y + 6F : 0F;
            float s1 = upper ? -k : k;
            // края у сустава смещены вдоль Y в зависимости от Z
            float top1 = upper ? y - delta : joinY + z1 * s1;
            float top2 = upper ? y - delta : joinY + z2 * s1;
            float bot1 = upper ? joinY + z1 * s1 : 6F + delta;
            float bot2 = upper ? joinY + z2 * s1 : 6F + delta;

            PositionTextureVertex a = vert(x1, top1, z1), b = vert(x2, top1, z1);
            PositionTextureVertex c = vert(x2, bot1, z1), e = vert(x1, bot1, z1);
            PositionTextureVertex f = vert(x1, top2, z2), g = vert(x2, top2, z2);
            PositionTextureVertex h = vert(x2, bot2, z2), i = vert(x1, bot2, z2);

            int dz = 4, s = v + dz + (upper ? 0 : 6), t = s + 6;
            draw(buffer, scale, u + dz + width, s, u + dz + width + dz, t, g, b, c, h);
            draw(buffer, scale, u, s, u + dz, t, a, f, i, e);
            draw(buffer, scale, u + dz, s, u + dz + width, t, b, a, e, c);
            draw(buffer, scale, u + dz + width + dz, s, u + dz + width + dz + width, t, f, g, h, i);
            // торцы только снаружи: плечо/бедро сверху, кисть/стопа снизу
            if (upper) {
                draw(buffer, scale, u + dz, v, u + dz + width, v + dz, g, f, a, b);
            } else {
                draw(buffer, scale, u + dz + width, v + dz, u + dz + width + width, v, c, e, i, h);
            }
        }

        private static PositionTextureVertex vert(float x, float y, float z) {
            return new PositionTextureVertex(x, y, z, 0F, 0F);
        }

        private void draw(BufferBuilder buffer, float scale, int u1, int v1, int u2, int v2,
                          PositionTextureVertex... points) {
            TexturedQuad quad = new TexturedQuad(points, u1, v1, u2, v2, textureWidth, textureHeight);
            if (mirror) quad.flipFace();
            quad.draw(buffer, scale);
        }
    }
}

