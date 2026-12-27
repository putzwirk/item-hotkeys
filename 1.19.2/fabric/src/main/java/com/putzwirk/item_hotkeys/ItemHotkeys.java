package com.putzwirk.item_hotkeys;

import net.fabricmc.api.ModInitializer;

public class ItemHotkeys implements ModInitializer {

    @Override
    public void onInitialize() {
        Constants.LOG.info("Hello Fabric world!");
        ItemHotkeysCommon.init();
    }
}
