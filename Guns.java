package com.example.realwalk;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import java.util.Locale;

final class Guns {
    enum Type { NONE, RIFLE, PISTOL }

    static Type typeOf(ItemStack stack) {
        if (stack.isEmpty()) return Type.NONE;
        ResourceLocation id = stack.getItem().getRegistryName();
        if (id == null) return Type.NONE;

        boolean gun = false;
        // Vic's Modern Warfare и форки: класс ...weaponlib.Weapon. Патроны и обвесы сюда не попадают.
        for (Class<?> c = stack.getItem().getClass(); c != Item.class && c != null; c = c.getSuperclass()) {
            if (c.getName().endsWith(".weaponlib.Weapon")) { gun = true; break; }
        }
        for (String extra : RealWalkConfig.extraGuns) {
            if (extra.equals(id.toString())) gun = true;
        }
        if (!gun) return Type.NONE;

        String path = id.getResourcePath().toLowerCase(Locale.ROOT);
        for (String part : RealWalkConfig.pistolNames) {
            if (path.contains(part)) return Type.PISTOL;
        }
        return Type.RIFLE;
    }
}
