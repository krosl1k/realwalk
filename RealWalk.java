package com.example.realwalk;

import net.minecraft.block.BlockLadder;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import net.minecraft.client.model.ModelBase;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;

@Mod(modid = RealWalk.MODID, name = "Real Walk", version = "2.2",
     clientSideOnly = true, acceptableRemoteVersions = "*",
     acceptedMinecraftVersions = "[1.12.2]", dependencies = "after:mw")
public class RealWalk {
    public static final String MODID = "realwalk";

    @Mod.EventHandler
    @SuppressWarnings("rawtypes")
    public void postInit(FMLPostInitializationEvent event) {
        Map<String, RenderPlayer> skins = Minecraft.getMinecraft().getRenderManager().getSkinMap();
        for (Map.Entry<String, RenderPlayer> entry : skins.entrySet()) {
            RenderPlayer render = entry.getValue();
            try {
                // поля ищем по типу, а не по имени: в собранной игре имена другие
                field(ModelBase.class).set(render, new PosedPlayerModel("slim".equals(entry.getKey())));
                replaceArmor(render, (List) field(List.class).get(render));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        MinecraftForge.EVENT_BUS.register(this);
    }

    private static Field field(Class<?> type) {
        for (Field f : RenderLivingBase.class.getDeclaredFields()) {
            if (f.getType() == type && !Modifier.isStatic(f.getModifiers())) {
                f.setAccessible(true);
                return f;
            }
        }
        throw new IllegalStateException("RenderLivingBase: no field of type " + type.getName());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void replaceArmor(RenderPlayer render, List layers) {
            for (int i = 0; i < layers.size(); i++) {
                if (layers.get(i).getClass() == LayerBipedArmor.class) {
                    layers.set(i, new PosedArmorLayer(render));
                }
            }
    }

    /** Покачивание корпуса по высоте: двигаем всю модель вместе с бронёй. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void before(RenderPlayerEvent.Pre event) {
        EntityPlayer p = event.getEntityPlayer();
        GlStateManager.pushMatrix();
        faceLadder(p);
        if (p.onGround && !p.isRiding() && !p.isElytraFlying()) {
            float t = event.getPartialRenderTick();
            float amount = Math.min(1F, p.prevLimbSwingAmount + (p.limbSwingAmount - p.prevLimbSwingAmount) * t);
            float swing = p.limbSwing - p.limbSwingAmount * (1F - t);
            double bob = Math.abs(Math.sin(swing * 0.6662F)) * amount * RealWalkConfig.bobHeight;
            GlStateManager.translate(0, bob, 0);
        }
    }

    /** На лестнице поворачиваем тело лицом к ней. */
    private static void faceLadder(EntityPlayer p) {
        if (!Poser.isClimbing(p)) return;
        BlockPos pos = new BlockPos(p.posX, p.getEntityBoundingBox().minY, p.posZ);
        IBlockState state = p.world.getBlockState(pos);
        if (state.getBlock() instanceof BlockLadder) {
            float yaw = state.getValue(BlockLadder.FACING).getOpposite().getHorizontalAngle();
            p.renderYawOffset = p.prevRenderYawOffset = yaw;
        }
    }

    @SubscribeEvent
    public void after(RenderPlayerEvent.Post event) {
        GlStateManager.popMatrix();
    }
}


