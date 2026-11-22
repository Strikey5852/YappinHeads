package com.strikey.yappinheads.voice;

import com.strikey.yappinheads.YappinHeads;
import com.strikey.yappinheads.client.ClientVoiceHandler;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;

public class YapVoicePlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return YappinHeads.MOD_ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        // ClientVoiceHandler touches client-only classes, so it must never load on a dedicated server
        if (Platform.getEnvironment() != Env.CLIENT) return;

        registration.registerEvent(ClientReceiveSoundEvent.EntitySound.class, ClientVoiceHandler::onReceive);
        registration.registerEvent(ClientReceiveSoundEvent.StaticSound.class, ClientVoiceHandler::onReceive);
        registration.registerEvent(ClientSoundEvent.class, ClientVoiceHandler::onOwnSound);
    }
}
