package com.example.realwalk;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;

import java.util.Map;
import java.util.WeakHashMap;

final class Poser {
    /** Частота шага. У Minecraft 0.6662: чем меньше, тем медленнее двигаются руки и ноги. */
    private static final float CHOP_TICKS = 11F;
    static final float FREQ = 0.38F;
    /** Сколько тиков держать боевую стойку после последнего удара (20 тиков = 1 секунда). */
    private static final float GUARD_TICKS = 70F;
    private static final class State { boolean placing; float age, run, gun, crouch, air, climb, fist, lastSwing, guardUntil, dir = 1F; int combo = -1, slash; float chop = -1F; float land, torch; boolean torchRight; Guns.Type last = Guns.Type.RIFLE; }
    private static final Map<EntityPlayer, State> STATES = new WeakHashMap<>();

    /** Вызывается после ванильной позы и поверх неё. */
    static void apply(ModelBiped m, Joints j, Entity entity, float swing, float amount, float age,
                      float yawDeg, float pitchDeg) {
        if (!(entity instanceof EntityPlayer)) return;
        if (age == 0F && amount == 0F) return; // рука от первого лица: не трогаем
        EntityPlayer p = (EntityPlayer) entity;
        m.bipedRightLeg.rotateAngleZ = m.bipedLeftLeg.rotateAngleZ = 0F;
        m.bipedBody.rotateAngleZ = m.bipedHead.rotateAngleZ = 0F;
        m.bipedRightLeg.rotationPointX = -1.9F;
        m.bipedLeftLeg.rotationPointX = 1.9F;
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
        boolean airborne = !p.onGround && !p.capabilities.isFlying && !p.isOnLadder();
        if (!airborne && s.air > 0.6F) s.land = 1F; // приземление: короткий подсед
        s.air = approach(s.air, airborne ? 1F : 0F, dt * (airborne ? 0.25F : 0.5F));
        s.land = approach(s.land, 0F, dt * 0.15F);

        amount = Math.min(amount, 1F);
        float phase = swing * FREQ;
        float vanillaStep = MathHelper.cos(swing * 0.6662F);
        float step = MathHelper.cos(phase);
        float sin = MathHelper.sin(phase);
        float c = s.crouch;

        // идём вперёд или пятимся: от этого зависит, когда сгибать колено
        double forward = -(p.posX - p.prevPosX) * MathHelper.sin(p.renderYawOffset * 0.017453292F)
                + (p.posZ - p.prevPosZ) * MathHelper.cos(p.renderYawOffset * 0.017453292F);
        s.dir = approach(s.dir, forward < -0.02 ? -1F : 1F, dt * 0.3F);
        float swingR = Math.max(0F, sin * s.dir);
        float swingL = Math.max(0F, -sin * s.dir);
        // лёгкий подсед на опорной ноге сразу после касания пяткой
        float load = Math.max(0F, MathHelper.sin(phase * 2F) * s.dir) * 0F;

        float stride = (0.68F + 0.3F * s.run) * amount;
        float bend = (1.05F + 0.8F * s.run) * amount;
        float kneeR = 0.05F + swingR * (float) Math.sqrt(swingR) * bend + (swingR == 0F ? load : 0F);
        float kneeL = 0.05F + swingL * (float) Math.sqrt(swingL) * bend + (swingL == 0F ? load : 0F);

        // присед: низкая стойка, при шаге колени поднимаются по очереди
        float sneakR = -0.75F + step * 0.6F * amount - swingR * 0.25F * amount;
        float sneakL = -0.75F - step * 0.6F * amount - swingL * 0.25F * amount;

        float vy = (float) (p.posY - p.prevPosY);
        float rise = MathHelper.clamp(vy * 3F, 0F, 1F) * s.air;
        float fall = MathHelper.clamp(-vy * 1.6F, 0F, 1F) * s.air;
        float ground = 1F - 0.8F * s.air;

        m.bipedRightLeg.rotateAngleX = lerp(step * stride * ground, sneakR, c) - 0.75F * rise - 0.2F * fall - 0.5F * s.land;
        m.bipedLeftLeg.rotateAngleX = lerp(-step * stride * ground, sneakL, c) + 0.15F * rise - 0.2F * fall - 0.5F * s.land;
        m.bipedRightLeg.rotateAngleZ = 0.09F * c;
        m.bipedLeftLeg.rotateAngleZ = -0.09F * c;
        j.rightKnee.rotateAngleX = lerp(kneeR * ground, 1.25F + swingR * 0.9F * amount, c) + 1.25F * rise + 0.35F * fall + s.land;
        j.leftKnee.rotateAngleX = lerp(kneeL * ground, 1.25F + swingL * 0.9F * amount, c) + 0.55F * rise + 0.35F * fall + s.land;

        // руки чуть запаздывают за ногами, локоть сгибается на махе вперёд
        float armStep = MathHelper.cos(phase - 0.3F);
        float keepR = m.rightArmPose == ModelBiped.ArmPose.EMPTY ? 1F : 0.5F;
        float keepL = m.leftArmPose == ModelBiped.ArmPose.EMPTY ? 1F : 0.5F;
        float armSwing = (0.5F + 0.4F * s.run) * amount * (1F - 0.5F * c);
        m.bipedRightArm.rotateAngleX += -armStep * armSwing - (-vanillaStep * amount * keepR);
        m.bipedLeftArm.rotateAngleX += armStep * armSwing - (vanillaStep * amount * keepL);
        if (p.isSneaking()) { // убираем ванильный сдвиг рук в приседе
            m.bipedRightArm.rotateAngleX -= 0.4F;
            m.bipedLeftArm.rotateAngleX -= 0.4F;
        }
        m.bipedRightArm.rotateAngleX -= 0.35F * c;
        m.bipedLeftArm.rotateAngleX -= 0.35F * c;
        m.bipedRightArm.rotateAngleZ += 0.04F + 0.18F * c;
        m.bipedLeftArm.rotateAngleZ -= 0.04F + 0.18F * c;
        // в прыжке руки взлетают вверх, при падении расходятся в стороны
        m.bipedRightArm.rotateAngleX -= 0.9F * rise + 0.3F * fall;
        m.bipedLeftArm.rotateAngleX -= 0.9F * rise + 0.3F * fall;
        m.bipedRightArm.rotateAngleZ += 0.25F * rise + 0.75F * fall;
        m.bipedLeftArm.rotateAngleZ -= 0.25F * rise + 0.75F * fall;

        float relaxed = lerp(-0.15F - 0.2F * amount - 0.55F * s.run * amount, -0.75F, c);
        if (m.rightArmPose != ModelBiped.ArmPose.BOW_AND_ARROW) {
            j.rightElbow.rotateAngleX = relaxed - Math.max(0F, armStep) * (0.45F - 0.25F * s.run) * amount;
        }
        if (m.leftArmPose != ModelBiped.ArmPose.BOW_AND_ARROW) {
            j.leftElbow.rotateAngleX = relaxed - Math.max(0F, -armStep) * (0.45F - 0.25F * s.run) * amount;
        }

        // убираем ванильное покачивание рук («дыхание»)
        float breathZ = MathHelper.cos(age * 0.09F) * 0.05F + 0.05F;
        float breathX = MathHelper.sin(age * 0.067F) * 0.05F;
        m.bipedRightArm.rotateAngleZ -= breathZ;
        m.bipedLeftArm.rotateAngleZ += breathZ;
        m.bipedRightArm.rotateAngleX -= breathX;
        m.bipedLeftArm.rotateAngleX += breathX;

        // Корпус: наклон, разворот плеч, присед
        float lean = lerp(0.2F * s.run * amount, 0.55F, c);
        float hipY = lerp(12F * MathHelper.cos(lean), 12.35F, c) + 1.5F * s.land * (1F - c);
        float bodyY = hipY - 12F * MathHelper.cos(lean);
        float twist = -armStep * 0.075F * s.run * amount; // при беге плечи поворачиваются примерно на 4 градуса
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

        boolean emptyHand = p.getHeldItemMainhand().isEmpty() && p.getHeldItemOffhand().isEmpty();
        // в начале замаха решаем, что это: установка блока или удар
        if (m.swingProgress > 0F && (s.lastSwing <= 0F || m.swingProgress < s.lastSwing - 0.2F)) {
            s.placing = isPlacing(p);
        }
        boolean punching = emptyHand && !s.placing && (p.isSwingInProgress || m.swingProgress > 0F);
        float sp = m.swingProgress;
        if (punching && sp > 0F) {
            // новый замах: прогресс начался заново, бьём следующим ударом серии
            if (s.lastSwing <= 0F || sp < s.lastSwing - 0.2F) s.combo = (s.combo + 1) % 4;
            s.guardUntil = age + GUARD_TICKS;
        }
        ItemStack swung = p.getHeldItem(p.swingingHand == null ? EnumHand.MAIN_HAND : p.swingingHand);
        boolean sword = swung.getItem() instanceof ItemSword;
        boolean iron = swung.getItem() == Items.IRON_SWORD;
        if (sword && sp > 0F && (s.lastSwing <= 0F || sp < s.lastSwing - 0.2F)) {
            s.slash++;
            if (iron && (s.chop < 0F || age - s.chop > CHOP_TICKS * 0.6F)) s.chop = age;
        }
        if (s.chop >= 0F && (!iron || age - s.chop >= CHOP_TICKS)) s.chop = -1F;
        s.lastSwing = sp;
        if (s.placing && sp > 0F) s.guardUntil = 0F;
        if (!emptyHand) s.guardUntil = 0F;
        boolean guard = emptyHand && (punching || age < s.guardUntil);
        s.fist = approach(s.fist, guard ? 1F : 0F, dt * (guard ? 0.4F : 0.07F));
        if (!emptyHand) s.fist = 0F;
        if (s.fist == 0F) s.combo = -1;

        boolean climbing = isClimbing(p);
        s.climb = approach(s.climb, climbing ? 1F : 0F, dt * 0.25F);

        if (s.fist > 0F) punch(m, j, p, s.fist, Math.max(s.combo, 0), pitchDeg);
        else if (m.swingProgress > 0F && s.gun < 0.5F) {
            if (s.placing) place(m, j, p, pitchDeg);
            else if (sword) {
                if (!iron) slash(m, j, p, s.slash % 2);
            } else strike(m, j, p);
        }
        // факел держим как старый фонарь: на вытянутой руке перед собой
        boolean torchMain = isTorch(p.getHeldItemMainhand());
        boolean torchOff = isTorch(p.getHeldItemOffhand());
        if (torchMain || torchOff) s.torchRight = torchMain == (p.getPrimaryHand() == EnumHandSide.RIGHT);
        s.torch = approach(s.torch, (torchMain || torchOff) && type == Guns.Type.NONE ? 1F : 0F, dt * 0.2F);
        if (s.torch > 0F) lantern(m, j, p, s, step * amount, age, yawDeg);

        if (s.gun > 0F) holdGun(m, j, p, s, step * amount, age, yawDeg, pitchDeg);
        if (s.chop >= 0F) machete(m, j, p, (age - s.chop) / CHOP_TICKS);
        if (s.climb > 0F) climb(m, j, p, s.climb, age);
    }

    private static boolean isPlacing(EntityPlayer p) {
        EnumHand hand = p.swingingHand == null ? EnumHand.MAIN_HAND : p.swingingHand;
        boolean block = p.getHeldItem(hand).getItem() instanceof ItemBlock;
        Minecraft mc = Minecraft.getMinecraft();
        if (p != mc.player) return block; // у других игроков судим по предмету в руке
        if (mc.gameSettings.keyBindAttack.isKeyDown()) return false;
        return block || mc.gameSettings.keyBindUseItem.isKeyDown();
    }

    /** Установка: рука плавно выносится к месту блока и возвращается, без замаха. */
    private static void place(ModelBiped m, Joints j, EntityPlayer p, float pitchDeg) {
        boolean mainRight = p.getPrimaryHand() == EnumHandSide.RIGHT;
        boolean right = (p.swingingHand == EnumHand.OFF_HAND) != mainRight;
        ModelRenderer arm = right ? m.bipedRightArm : m.bipedLeftArm;
        ModelRenderer elbow = right ? j.rightElbow : j.leftElbow;

        float reach = MathHelper.sin(m.swingProgress * (float) Math.PI);
        float pitch = pitchDeg * 0.017453292F;
        float side = right ? 1F : -1F;

        // ванильный поворот корпуса при взмахе здесь не нужен
        m.bipedBody.rotateAngleY = 0F;
        m.bipedRightArm.rotationPointX = -5F;
        m.bipedLeftArm.rotationPointX = 5F;
        m.bipedRightArm.rotationPointZ = m.bipedLeftArm.rotationPointZ = 0F;

        blend(arm, -1.25F + pitch, -side * 0.15F, reach);
        elbow.rotateAngleX = lerp(elbow.rotateAngleX, -0.25F, reach);
    }

    static boolean isClimbing(EntityPlayer p) {
        return p.isOnLadder() && !p.onGround && !p.capabilities.isFlying;
    }

    /** Кулачный бой в духе Mo' Bends: боевая стойка и прямые удары двумя руками по очереди. */
    private static void punch(ModelBiped m, Joints j, EntityPlayer p, float w, int combo, float pitchDeg) {
        float side = p.getPrimaryHand() == EnumHandSide.RIGHT ? 1F : -1F;
        boolean mainHand = combo % 2 == 1; // первой бьёт передняя рука
        boolean right = mainHand == (side > 0F);
        float armSide = right ? 1F : -1F;

        ModelRenderer arm = right ? m.bipedRightArm : m.bipedLeftArm;
        ModelRenderer other = right ? m.bipedLeftArm : m.bipedRightArm;
        ModelRenderer elbow = right ? j.rightElbow : j.leftElbow;
        ModelRenderer otherElbow = right ? j.leftElbow : j.rightElbow;

        // кулак вылетает быстро и возвращается медленнее
        float sp = m.swingProgress;
        float hit = sp <= 0F ? 0F : sp < 0.4F ? sp / 0.4F : (1F - sp) / 0.6F;
        hit = hit * hit * (3F - 2F * hit);
        float pitch = pitchDeg * 0.017453292F;

        // стоим боком, удар идёт поворотом всего корпуса
        float stance = side * 0.35F;
        float strike = mainHand ? -side * 0.45F : side * 0.6F;
        float twist = lerp(m.bipedBody.rotateAngleY, lerp(stance, strike, hit), w);
        float oldLean = m.bipedBody.rotateAngleX;
        float lean = oldLean + (0.1F + 0.12F * hit) * w;
        float dy = 12F * (MathHelper.cos(oldLean) - MathHelper.cos(lean));
        float dz = 12F * (MathHelper.sin(lean) - MathHelper.sin(oldLean));
        m.bipedBody.rotateAngleX = lean;
        m.bipedBody.rotateAngleY = twist;
        m.bipedBody.rotationPointY += dy;
        m.bipedHead.rotationPointY += dy;
        m.bipedRightArm.rotationPointY += dy;
        m.bipedLeftArm.rotationPointY += dy;
        m.bipedRightLeg.rotationPointZ += dz;
        m.bipedLeftLeg.rotationPointZ += dz;
        m.bipedRightArm.rotationPointX = -MathHelper.cos(twist) * 5F;
        m.bipedRightArm.rotationPointZ = MathHelper.sin(twist) * 5F;
        m.bipedLeftArm.rotationPointX = MathHelper.cos(twist) * 5F;
        m.bipedLeftArm.rotationPointZ = -MathHelper.sin(twist) * 5F;

        blend(arm, lerp(-0.75F, -1.57F + pitch, hit), -armSide * lerp(0.35F, 0.15F, hit), w);
        elbow.rotateAngleX = lerp(elbow.rotateAngleX, lerp(-1.95F, 0F, hit), w);
        blend(other, -0.75F, armSide * 0.4F, w);
        otherElbow.rotateAngleX = lerp(otherElbow.rotateAngleX, -2F, w);

        // ноги в стойке, пока стоим на месте
        float still = w * (1F - Math.min(1F, p.limbSwingAmount * 4F));
        if (still > 0F && !p.isSneaking()) {
            ModelRenderer front = side > 0F ? m.bipedLeftLeg : m.bipedRightLeg;
            ModelRenderer back = side > 0F ? m.bipedRightLeg : m.bipedLeftLeg;
            ModelRenderer frontKnee = side > 0F ? j.leftKnee : j.rightKnee;
            ModelRenderer backKnee = side > 0F ? j.rightKnee : j.leftKnee;
            front.rotateAngleX = lerp(front.rotateAngleX, -0.4F, still);
            back.rotateAngleX = lerp(back.rotateAngleX, 0.15F, still);
            frontKnee.rotateAngleX = lerp(frontKnee.rotateAngleX, 0.45F, still);
            backKnee.rotateAngleX = lerp(backKnee.rotateAngleX, 0.3F, still);
            m.bipedRightLeg.rotateAngleZ = 0.1F * still;
            m.bipedLeftLeg.rotateAngleZ = -0.1F * still;
        }
    }

    /** Лестница: руки и ноги перехватываются по диагонали в такт высоте. */
    private static void climb(ModelBiped m, Joints j, EntityPlayer p, float w, float age) {
        double partial = MathHelper.clamp(age - p.ticksExisted, 0F, 1F);
        float phase = (float) ((p.prevPosY + (p.posY - p.prevPosY) * partial) * 4.0);
        float a = 0.5F + 0.5F * MathHelper.sin(phase); // 1 = правая рука наверху
        float b = 1F - a;

        m.bipedBody.rotateAngleX = lerp(m.bipedBody.rotateAngleX, 0F, w);
        m.bipedBody.rotateAngleY = lerp(m.bipedBody.rotateAngleY, 0F, w);
        m.bipedBody.rotationPointY = lerp(m.bipedBody.rotationPointY, 0F, w);
        m.bipedHead.rotationPointY = lerp(m.bipedHead.rotationPointY, 0F, w);
        m.bipedRightArm.rotationPointX = -5F;
        m.bipedLeftArm.rotationPointX = 5F;
        m.bipedRightArm.rotationPointZ = m.bipedLeftArm.rotationPointZ = 0F;
        m.bipedRightLeg.rotationPointZ = m.bipedLeftLeg.rotationPointZ = 0.1F;
        m.bipedRightLeg.rotationPointY = m.bipedLeftLeg.rotationPointY = 12F;
        m.bipedHead.rotateAngleY = MathHelper.clamp(m.bipedHead.rotateAngleY, -1.3F, 1.3F);

        blend(m.bipedRightArm, -1.7F - 0.9F * a, 0F, w);
        blend(m.bipedLeftArm, -1.7F - 0.9F * b, 0F, w);
        j.rightElbow.rotateAngleX = lerp(j.rightElbow.rotateAngleX, -1.3F + 1.0F * a, w);
        j.leftElbow.rotateAngleX = lerp(j.leftElbow.rotateAngleX, -1.3F + 1.0F * b, w);

        m.bipedRightLeg.rotateAngleX = lerp(m.bipedRightLeg.rotateAngleX, -0.15F - 1.0F * b, w);
        m.bipedLeftLeg.rotateAngleX = lerp(m.bipedLeftLeg.rotateAngleX, -0.15F - 1.0F * a, w);
        j.rightKnee.rotateAngleX = lerp(j.rightKnee.rotateAngleX, 0.25F + 1.35F * b, w);
        j.leftKnee.rotateAngleX = lerp(j.leftKnee.rotateAngleX, 0.25F + 1.35F * a, w);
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

    private static boolean isTorch(ItemStack stack) {
        return stack.getItem() == Item.getItemFromBlock(Blocks.TORCH)
                || stack.getItem() == Item.getItemFromBlock(Blocks.REDSTONE_TORCH);
    }

    private static void lantern(ModelBiped m, Joints j, EntityPlayer p, State s, float step, float age, float yawDeg) {
        boolean right = s.torchRight;
        float armSide = right ? 1F : -1F;
        ModelRenderer arm = right ? m.bipedRightArm : m.bipedLeftArm;
        ModelRenderer elbow = right ? j.rightElbow : j.leftElbow;

        boolean mainRight = p.getPrimaryHand() == EnumHandSide.RIGHT;
        boolean swingingThis = right == ((p.swingingHand == EnumHand.OFF_HAND) != mainRight);
        float w = s.torch * (swingingThis ? 1F - MathHelper.sin(m.swingProgress * (float) Math.PI) : 1F);

        float sway = 0F;
        float yaw = MathHelper.clamp(yawDeg, -45F, 45F) * 0.017453292F;
        blend(arm, -1.3F + sway, yaw * 0.6F + armSide * 0.18F, w);
        elbow.rotateAngleX = lerp(elbow.rotateAngleX, -0.1F, w);
    }

    /** Меч: по очереди удар наискось сверху и обратный горизонтальный взмах. */
    private static void slash(ModelBiped m, Joints j, EntityPlayer p, int variant) {
        boolean mainRight = p.getPrimaryHand() == EnumHandSide.RIGHT;
        boolean right = (p.swingingHand == EnumHand.OFF_HAND) != mainRight;
        float armSide = right ? 1F : -1F;
        ModelRenderer arm = right ? m.bipedRightArm : m.bipedLeftArm;
        ModelRenderer elbow = right ? j.rightElbow : j.leftElbow;

        float sp = m.swingProgress;
        float w = Math.min(1F, MathHelper.sin(sp * (float) Math.PI) * 2.5F);
        float cut = MathHelper.clamp((sp - 0.25F) / 0.5F, 0F, 1F);
        cut = cut * cut * (3F - 2F * cut);

        float twist = armSide * lerp(0.4F, -0.5F, cut) * w;
        if (variant == 1) twist = -twist;
        m.bipedBody.rotateAngleY = twist;
        m.bipedRightArm.rotationPointX = -MathHelper.cos(twist) * 5F;
        m.bipedRightArm.rotationPointZ = MathHelper.sin(twist) * 5F;
        m.bipedLeftArm.rotationPointX = MathHelper.cos(twist) * 5F;
        m.bipedLeftArm.rotationPointZ = -MathHelper.sin(twist) * 5F;

        j.wristRight = right;
        j.wristX = lerp(-0.55F, 0.95F, cut) * w;
        j.wristZ = armSide * (variant == 0 ? 0.45F : -0.9F) * w;
        if (variant == 0) {
            blend(arm, lerp(-2.7F, -0.45F, cut), armSide * lerp(0.55F, -0.75F, cut), w);
            elbow.rotateAngleX = lerp(elbow.rotateAngleX, lerp(-1.25F, -0.1F, cut), w);
        } else {
            blend(arm, lerp(-1.55F, -1.3F, cut), armSide * lerp(-0.95F, 0.85F, cut), w);
            elbow.rotateAngleX = lerp(elbow.rotateAngleX, lerp(-0.7F, -0.1F, cut), w);
        }
    }

    /** Железный меч: тяжёлый рубящий удар наискось от плеча к противоположному бедру. */
    private static void machete(ModelBiped m, Joints j, EntityPlayer p, float t) {
        boolean mainRight = p.getPrimaryHand() == EnumHandSide.RIGHT;
        boolean right = (p.swingingHand == EnumHand.OFF_HAND) != mainRight;
        float armSide = right ? 1F : -1F;
        ModelRenderer arm = right ? m.bipedRightArm : m.bipedLeftArm;
        ModelRenderer other = right ? m.bipedLeftArm : m.bipedRightArm;
        ModelRenderer elbow = right ? j.rightElbow : j.leftElbow;
        ModelRenderer otherElbow = right ? j.leftElbow : j.rightElbow;

        float w = MathHelper.clamp(Math.min(t / 0.18F, (1F - t) / 0.3F), 0F, 1F);
        // замах до 0.3, затем резкий разгоняющийся рубящий ход
        float cut = MathHelper.clamp((t - 0.3F) / 0.3F, 0F, 1F);
        cut *= cut;
        // кисть доворачивает клинок чуть позже руки
        float snap = MathHelper.clamp((t - 0.38F) / 0.25F, 0F, 1F);

        blend(arm, lerp(-2.75F, -0.3F, cut), armSide * lerp(0.6F, -0.75F, cut), w);
        elbow.rotateAngleX = lerp(elbow.rotateAngleX, lerp(-1.65F, -0.1F, cut), w);
        j.wristRight = right;
        j.wristX = lerp(-0.8F, 1.15F, snap) * w;
        j.wristZ = armSide * 0.5F * w;

        // свободная рука отводится назад для равновесия
        blend(other, lerp(-0.6F, 0.45F, cut), 0F, w);
        other.rotateAngleZ -= armSide * 0.3F * w;
        otherElbow.rotateAngleX = lerp(otherElbow.rotateAngleX, -0.7F, w);

        // корпус скручивается и всем весом уходит в удар
        float twist = armSide * lerp(0.5F, -0.6F, cut) * w;
        float oldLean = m.bipedBody.rotateAngleX;
        float lean = oldLean + lerp(-0.08F, 0.32F, cut) * w;
        float dy = 12F * (MathHelper.cos(oldLean) - MathHelper.cos(lean));
        float dz = 12F * (MathHelper.sin(lean) - MathHelper.sin(oldLean));
        m.bipedBody.rotateAngleX = lean;
        m.bipedBody.rotateAngleY = twist;
        m.bipedBody.rotationPointY += dy;
        m.bipedHead.rotationPointY += dy;
        m.bipedRightArm.rotationPointY += dy;
        m.bipedLeftArm.rotationPointY += dy;
        m.bipedRightLeg.rotationPointZ += dz;
        m.bipedLeftLeg.rotationPointZ += dz;
        m.bipedRightArm.rotationPointX = -MathHelper.cos(twist) * 5F;
        m.bipedRightArm.rotationPointZ = MathHelper.sin(twist) * 5F;
        m.bipedLeftArm.rotationPointX = MathHelper.cos(twist) * 5F;
        m.bipedLeftArm.rotationPointZ = -MathHelper.sin(twist) * 5F;
    }

    /**
     * Хват оружия. У каждой руки: плечо, поворот внутрь, локоть.
     * Плечо + локоть = направление предплечья (-1.57 это прямо вперёд).
     */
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
        float aim = s.crouch;
        float w = s.gun;
        float r = s.run;

        // плечи смотрят прямо, чтобы руки доставали до оружия
        m.bipedBody.rotateAngleY = lerp(m.bipedBody.rotateAngleY, 0F, w);
        main.rotationPointX = lerp(main.rotationPointX, -5F * side, w);
        support.rotationPointX = lerp(support.rotationPointX, 5F * side, w);
        main.rotationPointZ = lerp(main.rotationPointZ, 0F, w);
        support.rotationPointZ = lerp(support.rotationPointZ, 0F, w);

        if (s.last == Guns.Type.PISTOL) {
            // одна рука. Вторую задаём заново: при выстреле игра или оружейный мод
            // могут сами поставить её на оружие
            float free = side * step * lerp(0.5F, 0.9F, r) - 0.35F * s.crouch;
            blend(support, free, 0F, w);
            support.rotateAngleZ = lerp(support.rotateAngleZ, -side * 0.05F, w);
            supElbow.rotateAngleX = lerp(supElbow.rotateAngleX, lerp(-0.2F, -0.7F, Math.max(r, s.crouch)), w);
            float x = lerp(-1.5F + pitch, 0.15F + step * 0.2F, r);
            float y = lerp(yaw - side * 0.08F, 0F, r);
            blend(main, x, y, w);
            mainElbow.rotateAngleX = lerp(mainElbow.rotateAngleX, lerp(-0.07F, -0.5F, r), w);
            return;
        }

        float mx, me, sx, se, in;
        if (s.last == Guns.Type.SHOTGUN) { // от бедра, в приседе к плечу
            mx = lerp(0F, -0.55F, aim);
            me = lerp(-1.5F, -1.0F, aim);
            sx = lerp(-0.8F, -1.1F, aim);
            se = lerp(-0.7F, -0.5F, aim);
            in = 0.8F;
        } else if (s.last == Guns.Type.SNIPER) { // передняя рука далеко вперёд
            mx = -0.4F;
            me = -1.2F;
            sx = -1.4F;
            se = -0.15F;
            in = 0.7F;
            m.bipedHead.rotateAngleZ = side * (0.1F + 0.15F * aim) * w;
        } else { // автомат, пистолет-пулемёт, пулемёт
            mx = lerp(-0.45F, -0.6F, aim);
            me = lerp(-1.1F, -0.95F, aim);
            sx = -1.15F;
            se = -0.45F;
            in = 0.8F;
        }

        float my = yaw - side * 0.35F;
        float sy = yaw + side * in;
        // бег: ствол опущен вниз
        mx = lerp(mx + pitch, 0.25F + step * 0.1F, r);
        sx = lerp(sx + pitch, -0.1F + step * 0.1F, r);
        me = lerp(me, -0.75F, r);
        se = lerp(se, -0.7F, r);
        my = lerp(my, -side * 0.35F, r);
        sy = lerp(sy, side * 0.75F, r);

        blend(main, mx, my, w);
        blend(support, sx, sy, w);
        mainElbow.rotateAngleX = lerp(mainElbow.rotateAngleX, me, w);
        supElbow.rotateAngleX = lerp(supElbow.rotateAngleX, se, w);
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
