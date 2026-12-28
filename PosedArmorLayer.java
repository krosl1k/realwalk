package com.example.realwalk;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.entity.Entity;

class PosedArmorLayer extends LayerBipedArmor {
    PosedArmorLayer(RenderLivingBase<?> renderer) { super(renderer); }

    @Override
    protected void initArmor() {
        modelLeggings = new PosedArmor(0.5F);
        modelArmor = new PosedArmor(1.0F);
    }

    private static final class PosedArmor extends ModelBiped {
        private final Joints joints;

        PosedArmor(float size) {
            super(size);
            joints = new Joints(
                    Limbs.split(this, bipedRightArm, 40, 16, -3F, -2F, 4, size, false),
                    Limbs.split(this, bipedLeftArm, 40, 16, -1F, -2F, 4, size, true),
                    Limbs.split(this, bipedRightLeg, 0, 16, -2F, 0F, 4, size, false),
                    Limbs.split(this, bipedLeftLeg, 0, 16, -2F, 0F, 4, size, true));
        }

        @Override
        public void setRotationAngles(float swing, float amount, float age, float yaw, float pitch,
                                      float scale, Entity entity) {
            bipedRightArm.rotationPointY = bipedLeftArm.rotationPointY = 2F;
            bipedBody.rotationPointY = 0F;
            joints.straighten();
            super.setRotationAngles(swing, amount, age, yaw, pitch, scale, entity);
            Poser.apply(this, joints, entity, swing, amount, age, yaw, pitch);
            copyModelAngles(bipedHead, bipedHeadwear);
        }
    }
}
