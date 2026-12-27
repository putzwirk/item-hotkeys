package com.putzwirk.item_hotkeys;

import net.minecraftforge.fml.common.Mod;

@Mod(Constants.MOD_ID)
public class ItemHotkeys {

    public ItemHotkeys() {
        Constants.LOG.info("Hello Forge world!");
        ItemHotkeysCommon.init();
    }
}
