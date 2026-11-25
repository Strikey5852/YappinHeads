package com.strikey.yappinheads.net;

import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class MouthServer {
    private static final long MIN_INTERVAL_MS = 250;

    private static final Map<UUID, MouthData> MOUTHS = new HashMap<>();
    private static final Map<UUID, Long> LAST_UPDATE = new HashMap<>();

    public static void init() {
        if (Platform.getEnvironment() == Env.SERVER) {
            NetworkManager.registerS2CPayloadType(SyncMouthPayload.TYPE, SyncMouthPayload.CODEC);
        }
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, SetMouthPayload.TYPE, SetMouthPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) update(player, payload.data());
                }));

        PlayerEvent.PLAYER_JOIN.register(player -> {
            if (!NetworkManager.canPlayerReceive(player, SyncMouthPayload.TYPE)) return;
            MOUTHS.forEach((id, data) -> {
                if (!id.equals(player.getUUID())) {
                    NetworkManager.sendToPlayer(player, new SyncMouthPayload(id, Optional.of(data)));
                }
            });
        });
        PlayerEvent.PLAYER_QUIT.register(player -> {
            LAST_UPDATE.remove(player.getUUID());
            if (MOUTHS.remove(player.getUUID()) != null) {
                broadcast(player, new SyncMouthPayload(player.getUUID(), Optional.empty()));
            }
        });
    }

    private static void update(ServerPlayer player, MouthData data) {
        long now = System.currentTimeMillis();
        Long last = LAST_UPDATE.put(player.getUUID(), now);
        if (last != null && now - last < MIN_INTERVAL_MS) return;
        if (!data.valid()) return;
        MOUTHS.put(player.getUUID(), data);
        broadcast(player, new SyncMouthPayload(player.getUUID(), Optional.of(data)));
    }

    private static void broadcast(ServerPlayer from, SyncMouthPayload payload) {
        for (ServerPlayer p : from.server.getPlayerList().getPlayers()) {
            if (p != from && NetworkManager.canPlayerReceive(p, SyncMouthPayload.TYPE)) {
                NetworkManager.sendToPlayer(p, payload);
            }
        }
    }
}
