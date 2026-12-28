package com.example.realwalk;

import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumHandSide;

class PosedPlayerModel extends ModelPlayer {
    private final float armY;
    private final Joints skin, wear;

    PosedPlayerModel(boolean slim) {
        super(0F, slim);
        armY = slim ? 2.5F : 2F;
        int w = slim ? 3 : 4;
        float rx = slim ? -2F : -3F;
        skin = new Joints(
                Limbs.split(this, bipedRightArm, 40, 16, rx, -2F, w, 0F, false),
                Limbs.split(this, bipedLeftArm, 32, 48, -1F, -2F, w, 0F, false),
                Limbs.split(this, bipedRightLeg, 0, 16, -2F, 0F, 4, 0F, false),
                Limbs.split(this, bipedLeftLeg, 16, 48, -2F, 0F, 4, 0F, false));
        wear = new Joints(
                Limbs.split(this, bipedRightArmwear, 40, 32, rx, -2F, w, 0.25F, false),
                Limbs.split(this, bipedLeftArmwear, 48, 48, -1F, -2F, w, 0.25F, false),
                Limbs.split(this, bipedRightLegwear, 0, 32, -2F, 0F, 4, 0.25F, false),
                Limbs.split(this, bipedLeftLegwear, 0, 48, -2F, 0F, 4, 0.25F, false));
    }

    @Override
    public void setRotationAngles(float swing, float amount, float age, float yaw, float pitch,
                                  float scale, Entity entity) {
        // сбрасываем то, что ваниль не восстанавливает сама
        bipedRightArm.rotationPointY = bipedLeftArm.rotationPointY = armY;
        bipedBody.rotationPointY = 0F;
        skin.straighten();
        super.setRotationAngles(swing, amount, age, yaw, pitch, scale, entity);
        Poser.apply(this, skin, entity, swing, amount, age, yaw, pitch);

        follow(bipedRightLeg, bipedRightLegwear, skin.rightKnee, wear.rightKnee);
        follow(bipedLeftLeg, bipedLeftLegwear, skin.leftKnee, wear.leftKnee);
        follow(bipedRightArm, bipedRightArmwear, skin.rightElbow, wear.rightElbow);
        follow(bipedLeftArm, bipedLeftArmwear, skin.leftElbow, wear.leftElbow);
        copyModelAngles(bipedBody, bipedBodyWear);
        copyModelAngles(bipedHead, bipedHeadwear);
    }

    private static void follow(ModelRenderer from, ModelRenderer to, ModelRenderer joint, ModelRenderer wearJoint) {
        copyModelAngles(from, to);
        wearJoint.rotateAngleX = joint.rotateAngleX;
    }

    /** Предмет в руке следует за предплечьем. */
    @Override
    public void postRenderArm(float scale, EnumHandSide side) {
        super.postRenderArm(scale, side);
        ModelRenderer elbow = side == EnumHandSide.RIGHT ? skin.rightElbow : skin.leftElbow;
        float y = elbow.rotationPointY * scale;
        GlStateManager.translate(0F, y, 0F);
        GlStateManager.rotate((float) Math.toDegrees(elbow.rotateAngleX), 1F, 0F, 0F);
        GlStateManager.translate(0F, -y, 0F);
    }
}
