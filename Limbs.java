package com.example.realwalk;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;

/** Делит конечность: сама часть становится плечом/бедром, дочерняя — предплечьем/голенью. */
final class Limbs {
    static ModelRenderer split(ModelBase model, ModelRenderer upper, int u, int v, float x, float y,
                               int width, float delta, boolean mirror) {
        upper.cubeList.clear();
        upper.cubeList.add(new HalfBox(upper, u, v, 0, x, y, -2F, width, 6, 4, delta, mirror));

        ModelRenderer lower = new ModelRenderer(model);
        lower.setTextureSize((int) upper.textureWidth, (int) upper.textureHeight);
        lower.setRotationPoint(0F, y + 6F, 0F);
        lower.cubeList.add(new HalfBox(lower, u, v, 6, x, 0F, -2F, width, 6, 4, delta, mirror));
        upper.addChild(lower);
        return lower;
    }
}
