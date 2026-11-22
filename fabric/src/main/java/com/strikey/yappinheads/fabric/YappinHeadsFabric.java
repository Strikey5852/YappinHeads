package com.strikey.yappinheads.fabric;

import com.strikey.yappinheads.YappinHeads;
import net.fabricmc.api.ModInitializer;

public final class YappinHeadsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        YappinHeads.init();
    }
}
