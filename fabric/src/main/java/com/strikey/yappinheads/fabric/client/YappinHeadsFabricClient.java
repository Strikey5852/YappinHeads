package com.strikey.yappinheads.fabric.client;

import com.strikey.yappinheads.client.YappinHeadsClient;
import net.fabricmc.api.ClientModInitializer;

public final class YappinHeadsFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        YappinHeadsClient.init();
    }
}
