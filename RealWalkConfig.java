package com.example.realwalk;

import net.minecraftforge.common.config.Config;

@Config(modid = RealWalk.MODID)
public class RealWalkConfig {
    @Config.Comment("Высота покачивания при шаге, в блоках")
    public static double bobHeight = 0.05;

    @Config.Comment("ID оружия из других модов, которое держать двумя руками")
    public static String[] extraGuns = {};

    @Config.Comment("Части ID, по которым оружие считается пистолетом")
    public static String[] pistolNames = {"pistol", "glock", "m1911", "deagle", "desert_eagle", "makarov", "p226", "revolver"};
}
