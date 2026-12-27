package com.putzwirk.item_hotkeys;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(Constants.MOD_ID)
public class ItemHotkeys {

    public ItemHotkeys(IEventBus eventBus) {
        Constants.LOG.info("Hello NeoForge world!");
        ItemHotkeysCommon.init();
    }
}
