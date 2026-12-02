package com.strikey.yappinheads.neoforge;

import com.strikey.yappinheads.YappinHeads;
import com.strikey.yappinheads.client.YappinHeadsClient;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(YappinHeads.MOD_ID)
public final class YappinHeadsNeoForge {
    public YappinHeadsNeoForge() {
        YappinHeads.init();
        if (FMLEnvironment.dist.isClient()) {
            YappinHeadsClient.init();
        }
    }
}
