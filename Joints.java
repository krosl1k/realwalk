package com.example.realwalk;

import net.minecraft.client.model.ModelRenderer;

/** Локти и колени одной модели. */
final class Joints {
    final ModelRenderer rightElbow, leftElbow, rightKnee, leftKnee;

    Joints(ModelRenderer rightElbow, ModelRenderer leftElbow, ModelRenderer rightKnee, ModelRenderer leftKnee) {
        this.rightElbow = rightElbow;
        this.leftElbow = leftElbow;
        this.rightKnee = rightKnee;
        this.leftKnee = leftKnee;
    }

    void straighten() {
        rightElbow.rotateAngleX = leftElbow.rotateAngleX = 0F;
        rightKnee.rotateAngleX = leftKnee.rotateAngleX = 0F;
    }
}
