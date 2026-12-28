package com.example.realwalk;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;

import java.util.Map;
import java.util.WeakHashMap;

final class Poser {
    private static final class State { float age, run, gun, crouch, air; Guns.Type last = Guns.Type.RIFLE; }
    private static final Map<EntityPlayer, State> STATES = new WeakHashMap<>();

    /** Вызывается после ванильной позы и поверх неё. */
    static void apply(ModelBiped m, Joints j, Entity entity, float swing, float amount, float age,
                      float yawDeg, float pitchDeg) {
        if (!(entity instanceof EntityPlayer)) return;
        if (age == 0F && amount == 0F) return; // рука от первого лица: не трогаем
        EntityPlayer p = (EntityPlayer) entity;
        if (p.isElytraFlying() || p.isPlayerSleeping() || p.isInWater()) return;
        if (p.isRiding()) {
            j.rightKnee.rotateAngleX = j.leftKnee.rotateAngleX = 1.35F;
            return;
        }

        State s = STATES.computeIfAbsent(p, k -> new State());
        float dt = MathHelper.clamp(age - s.age, 0F, 5F);
        s.age = age;
        Guns.Type type = Guns.typeOf(p.getHeldItemMainhand());
        if (type != Guns.Type.NONE) s.last = type;
        s.run = approach(s.run, p.isSprinting() ? 1F : 0F, dt * 0.15F);
        s.gun = approach(s.gun, type != Guns.Type.NONE ? 1F : 0F, dt * 0.2F);
        s.crouch = approach(s.crouch, p.isSneaking() ? 1F : 0F, dt * 0.25F);
        s.air = approach(s.air, !p.onGround && !p.capabilities.isFlying && !p.isOnLadder() ? 1F : 0F, dt * 0.2F);

        amount = Math.min(amount, 1F);
        float phase = swing * 0.6662F;
        float step = MathHelper.cos(phase);
        float sin = MathHelper.sin(phase);
        float c = s.crouch;

        // Ноги: бедро задаёт шаг, колено сгибается, пока нога идёт вперёд
        float stride = (0.7F + 0.4F * s.run) * amount * (1F - 0.4F * c);
        float kneeBend = (0.9F + 0.8F * s.run) * amount * (1F - 0.5F * c);
        m.bipedRightLeg.rotateAngleX = step * stride - 0.6F * c - 0.25F * s.air;
        m.bipedLeftLeg.rotateAngleX = -step * stride - 0.6F * c - 0.55F * s.air;
        j.rightKnee.rotateAngleX = 0.04F + Math.max(0F, sin) * kneeBend + 1.2F * c + 0.45F * s.air;
        j.leftKnee.rotateAngleX = 0.04F + Math.max(0F, -sin) * kneeBend + 1.2F * c + 0.9F * s.air;

        // Свободные руки: противофаза ногам и живые локти
        float armSwing = (0.55F + 0.45F * s.run) * amount;
        m.bipedRightArm.rotateAngleX += -step * armSwing - (-step * amount);
        m.bipedLeftArm.rotateAngleX += step * armSwing - (step * amount);
        if (c > 0F && p.isSneaking()) { // убираем ванильный сдвиг рук в приседе
            m.bipedRightArm.rotateAngleX -= 0.4F;
            m.bipedLeftArm.rotateAngleX -= 0.4F;
        }
        float relaxed = -0.12F - 0.25F * amount - 0.9F * s.run * amount - 0.35F * c;
        if (m.rightArmPose != ModelBiped.ArmPose.BOW_AND_ARROW) {
            j.rightElbow.rotateAngleX = relaxed - Math.max(0F, step) * 0.35F * amount;
        }
        if (m.leftArmPose != ModelBiped.ArmPose.BOW_AND_ARROW) {
            j.leftElbow.rotateAngleX = relaxed - Math.max(0F, -step) * 0.35F * amount;
        }

        // Корпус: наклон, разворот плеч, присед
        float lean = lerp(0.04F * amount + 0.18F * s.run * amount, 0.45F, c);
        float hipY = lerp(12F * MathHelper.cos(lean), 12.1F, c);
        float bodyY = hipY - 12F * MathHelper.cos(lean);
        float twist = step * 0.09F * amount * (1F - 0.6F * s.gun);
        m.bipedBody.rotateAngleX = lean;
        m.bipedBody.rotateAngleY = twist;
        m.bipedBody.rotationPointY = bodyY;
        m.bipedHead.rotationPointY = bodyY;
        m.bipedRightArm.rotationPointY += bodyY;
        m.bipedLeftArm.rotationPointY += bodyY;
        m.bipedRightArm.rotationPointX = -MathHelper.cos(twist) * 5F;
        m.bipedRightArm.rotationPointZ = MathHelper.sin(twist) * 5F;
        m.bipedLeftArm.rotationPointX = MathHelper.cos(twist) * 5F;
        m.bipedLeftArm.rotationPointZ = -MathHelper.sin(twist) * 5F;
        m.bipedRightLeg.rotationPointZ = m.bipedLeftLeg.rotationPointZ = 0.1F + MathHelper.sin(lean) * 12F;
        m.bipedRightLeg.rotationPointY = m.bipedLeftLeg.rotationPointY = hipY;

        if (m.swingProgress > 0F && s.gun < 0.5F) strike(m, j, p);
        if (s.gun > 0F) holdGun(m, j, p, s, step * amount, age, yawDeg, pitchDeg);
    }

    /** Удар и ломание блока: замах с согнутым локтем, затем разгибание. */
    private static void strike(ModelBiped m, Joints j, EntityPlayer p) {
        float sp = m.swingProgress;
        boolean mainRight = p.getPrimaryHand() == EnumHandSide.RIGHT;
        boolean right = (p.swingingHand == EnumHand.OFF_HAND) != mainRight;
        ModelRenderer arm = right ? m.bipedRightArm : m.bipedLeftArm;
        ModelRenderer elbow = right ? j.rightElbow : j.leftElbow;

        float windup = MathHelper.sin(MathHelper.sqrt(sp) * (float) Math.PI);
        float hit = MathHelper.sin(sp * (float) Math.PI);
        arm.rotateAngleX -= 0.35F * windup;
        elbow.rotateAngleX = -0.2F - 1.3F * Math.max(0F, windup - hit * 0.7F);

        // корпус вкладывается в удар
        m.bipedBody.rotateAngleY += (right ? 1F : -1F) * -0.15F * hit;
        m.bipedRightArm.rotationPointX = -MathHelper.cos(m.bipedBody.rotateAngleY) * 5F;
        m.bipedRightArm.rotationPointZ = MathHelper.sin(m.bipedBody.rotateAngleY) * 5F;
        m.bipedLeftArm.rotationPointX = MathHelper.cos(m.bipedBody.rotateAngleY) * 5F;
        m.bipedLeftArm.rotationPointZ = -MathHelper.sin(m.bipedBody.rotateAngleY) * 5F;
    }

    private static void holdGun(ModelBiped m, Joints j, EntityPlayer p, State s, float step, float age,
                                float yawDeg, float pitchDeg) {
        boolean right = p.getPrimaryHand() == EnumHandSide.RIGHT;
        float side = right ? 1F : -1F;
        ModelRenderer main = right ? m.bipedRightArm : m.bipedLeftArm;
        ModelRenderer support = right ? m.bipedLeftArm : m.bipedRightArm;
        ModelRenderer mainElbow = right ? j.rightElbow : j.leftElbow;
        ModelRenderer supElbow = right ? j.leftElbow : j.rightElbow;

        float yaw = MathHelper.clamp(yawDeg, -60F, 60F) * 0.017453292F;
        float pitch = pitchDeg * 0.017453292F;
        float breath = MathHelper.sin(age * 0.07F) * 0.025F;
        boolean pistol = s.last == Guns.Type.PISTOL;
        float aim = s.crouch;

        // Изготовка. Плечо + локоть = направление ствола (-1.57 это прямо вперёд)
        float mainBend = pistol ? -0.12F : -1.05F + 0.1F * aim;
        float supBend = pistol ? -0.2F : -0.55F;
        float mainX = -1.5708F + pitch - mainBend + breath;
        float mainY = yaw - side * (pistol ? 0.12F : 0.1F);
        float supX = -1.5708F + pitch - supBend + breath;
        float supY = yaw + side * (pistol ? 0.5F : 0.7F);
        float mb = mainBend, sb = supBend;

        // Бег: оружие по диагонали у груди, локти прижаты
        float r = pistol ? s.run * 0.7F : s.run;
        mainX = lerp(mainX, 0.1F + step * 0.12F, r);
        mainY = lerp(mainY, -side * 0.3F, r);
        supX = lerp(supX, -0.35F + step * 0.12F, r);
        supY = lerp(supY, side * 0.65F, r);
        mb = lerp(mb, -1.25F, r);
        sb = lerp(sb, -1.2F, r);

        blend(main, mainX, mainY, s.gun);
        blend(support, supX, supY, s.gun);
        mainElbow.rotateAngleX = lerp(mainElbow.rotateAngleX, mb, s.gun);
        supElbow.rotateAngleX = lerp(supElbow.rotateAngleX, sb, s.gun);
    }

    private static void blend(ModelRenderer arm, float x, float y, float k) {
        arm.rotateAngleX = lerp(arm.rotateAngleX, x, k);
        arm.rotateAngleY = lerp(arm.rotateAngleY, y, k);
        arm.rotateAngleZ = lerp(arm.rotateAngleZ, 0F, k);
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float approach(float v, float target, float d) {
        return v < target ? Math.min(v + d, target) : Math.max(v - d, target);
    }
}
