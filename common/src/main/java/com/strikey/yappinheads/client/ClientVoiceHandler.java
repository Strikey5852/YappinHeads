package com.strikey.yappinheads.client;

import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class ClientVoiceHandler {
    public static void onReceive(ClientReceiveSoundEvent event) {
        MouthTracker.feed(event.getId(), event.getRawAudio());
    }

    public static void onOwnSound(ClientSoundEvent event) {
        if (event.getVoicechat().isMuted() || event.getVoicechat().isDisabled()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            MouthTracker.feed(player.getUUID(), event.getRawAudio());
        }
    }
}
