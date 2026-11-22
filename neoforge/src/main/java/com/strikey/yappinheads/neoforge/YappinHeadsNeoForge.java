package com.strikey.yappinheads.neoforge;

import com.strikey.yappinheads.YappinHeads;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(YappinHeads.MOD_ID)
public final class YappinHeadsNeoForge {
    public YappinHeadsNeoForge() {
        YappinHeads.init();
        if (FMLEnvironment.dist.isClient()) {
            YappinHeads.initClient();
        }
    }
}
