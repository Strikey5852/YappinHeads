package com.strikey.yappinheads.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.strikey.yappinheads.YappinHeads;
import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.lwjgl.glfw.GLFW;

public final class YappinHeadsClient {
    private static KeyMapping openMenuKey;

    public static void init() {
        ReloadListenerRegistry.register(PackType.CLIENT_RESOURCES,
                (ResourceManagerReloadListener) manager -> {
                    MouthMenuScreen menu = Minecraft.getInstance().screen instanceof MouthMenuScreen s ? s : null;
                    if (menu == null) YapConfig.load();
                    MouthRegistry.reload();
                    if (menu != null) menu.onReload();
                    RemoteMouths.sendMine();
                },
                ResourceLocation.fromNamespaceAndPath(YappinHeads.MOD_ID, "mouths"));

        openMenuKey = new KeyMapping("key.yappinheads.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_Y, "key.categories.yappinheads");
        KeyMappingRegistry.register(openMenuKey);

        ClientTickEvent.CLIENT_POST.register(mc -> {
            MouthTracker.tick();
            while (openMenuKey.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new MouthMenuScreen(null));
            }
        });
        RemoteMouths.init();
        ClientPlayerEvent.CLIENT_PLAYER_JOIN.register(player -> RemoteMouths.sendMine());
        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> {
            MouthTracker.clear();
            RemoteMouths.clear();
        });
    }
}
