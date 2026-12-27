package com.putzwirk.item_hotkeys;

import com.putzwirk.item_hotkeys.platform.Services;

public class ItemHotkeysCommon {

    public static void init() {
        Constants.LOG.info("Item Hotkeys loaded on {}", Services.PLATFORM.getPlatformName());
    }
}
