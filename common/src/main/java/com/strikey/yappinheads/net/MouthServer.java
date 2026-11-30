package com.strikey.yappinheads.net;

import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class MouthServer {
    private static final long MIN_INTERVAL_MS = 250;

    private static final Map<UUID, MouthData> MOUTHS = new HashMap<>();
    private static final Map<UUID, MouthData> PENDING = new HashMap<>();
    private static final Map<UUID, Long> LAST_UPDATE = new HashMap<>();

    public static void init() {
        if (Platform.getEnvironment() == Env.SERVER) {
            NetworkManager.registerS2CPayloadType(SyncMouthPayload.TYPE, SyncMouthPayload.CODEC);
        }
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, SetMouthPayload.TYPE, SetMouthPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (payload.data().valid()) PENDING.put(context.getPlayer().getUUID(), payload.data());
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
            PENDING.remove(player.getUUID());
            LAST_UPDATE.remove(player.getUUID());
            if (MOUTHS.remove(player.getUUID()) != null) {
                broadcast(player, new SyncMouthPayload(player.getUUID(), Optional.empty()));
            }
        });
        TickEvent.SERVER_POST.register(MouthServer::sendPending);
    }

    private static void sendPending(MinecraftServer server) {
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<UUID, MouthData>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, MouthData> e = it.next();
            UUID id = e.getKey();
            if (now - LAST_UPDATE.getOrDefault(id, 0L) < MIN_INTERVAL_MS) continue;
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) continue;
            LAST_UPDATE.put(id, now);
            MOUTHS.put(id, e.getValue());
            broadcast(player, new SyncMouthPayload(id, Optional.of(e.getValue())));
        }
    }

    private static void broadcast(ServerPlayer from, SyncMouthPayload payload) {
        for (ServerPlayer p : from.server.getPlayerList().getPlayers()) {
            if (p != from && NetworkManager.canPlayerReceive(p, SyncMouthPayload.TYPE)) {
                NetworkManager.sendToPlayer(p, payload);
            }
        }
    }
}
