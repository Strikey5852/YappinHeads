package com.strikey.yappinheads.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.strikey.yappinheads.YappinHeads;
import com.strikey.yappinheads.client.YapConfig.PlayerMouth;
import com.strikey.yappinheads.net.MouthData;
import com.strikey.yappinheads.net.SetMouthPayload;
import com.strikey.yappinheads.net.SyncMouthPayload;
import dev.architectury.networking.NetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RemoteMouths {
    public record Shown(MouthStyle style, float offset, float position, int stretch) {}

    private record Remote(MouthData data, MouthStyle style) {}

    private static final Map<UUID, Remote> REMOTE = new HashMap<>();

    public static void init() {
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, SyncMouthPayload.TYPE, SyncMouthPayload.CODEC,
                (payload, context) -> context.queue(() -> accept(payload)));
    }

    public static boolean canSync() {
        return Minecraft.getInstance().getConnection() != null && NetworkManager.canServerReceive(SetMouthPayload.TYPE);
    }

    public static void sendMine() {
        if (!canSync()) return;
        YapConfig cfg = YapConfig.get();
        MouthStyle style = MouthRegistry.resolve(cfg.myMouth, ownId());
        byte[] png = style == null ? null : MouthRegistry.png(style.id());
        if (png == null) return;
        String name = style.id().substring(0, Math.min(style.id().length(), MouthData.MAX_NAME));
        MouthData data = new MouthData(name, png, style.topCap(), style.bottomCap(), cfg.mouthOffset,
                cfg.mouthPosition, cfg.maxStretch);
        if (data.valid()) NetworkManager.sendToServer(new SetMouthPayload(data));
    }

    private static void accept(SyncMouthPayload payload) {
        release(REMOTE.remove(payload.player()));
        MouthData data = payload.data().orElse(null);
        if (data == null || !data.valid()) return;

        NativeImage image;
        try {
            image = NativeImage.read(data.png());
        } catch (IOException | RuntimeException e) {
            return;
        }
        if (image.getWidth() > MouthData.MAX_WIDTH || image.getHeight() > MouthData.MAX_HEIGHT) {
            image.close();
            return;
        }
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(YappinHeads.MOD_ID, "remote/" + payload.player());
        MouthStyle style = MouthRegistry.create(Minecraft.getInstance().getTextureManager(), rl, data.name(), image,
                data.topRows(), data.bottomRows());
        REMOTE.put(payload.player(), new Remote(data, style));
    }

    private static void release(@Nullable Remote remote) {
        if (remote != null) Minecraft.getInstance().getTextureManager().release(remote.style.texture());
    }

    public static void clear() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        for (Remote r : REMOTE.values()) textures.release(r.style.texture());
        REMOTE.clear();
    }

    public static @Nullable MouthData data(UUID player) {
        Remote r = REMOTE.get(player);
        return r == null ? null : r.data;
    }

    public static UUID ownId() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null ? mc.player.getUUID() : mc.getGameProfile().getId();
    }

    public static PlayerMouth mode(UUID player) {
        return YapConfig.get().playerMouths.getOrDefault(player, PlayerMouth.THEIRS);
    }

    public static @Nullable Shown shown(UUID player) {
        YapConfig cfg = YapConfig.get();
        if (player.equals(ownId())) {
            MouthStyle style = MouthRegistry.resolve(cfg.myMouth, player);
            return style == null ? null : new Shown(style, cfg.mouthOffset, cfg.mouthPosition, cfg.maxStretch);
        }

        PlayerMouth mode = mode(player);
        if (mode == PlayerMouth.NONE) return null;
        Remote r = REMOTE.get(player);
        MouthStyle style = r != null && mode == PlayerMouth.THEIRS ? r.style : MouthRegistry.resolve(null, player);
        if (style == null) return null;
        return r != null ? new Shown(style, r.data.offset(), r.data.position(), r.data.stretch())
                : new Shown(style, 0f, 0f, YapConfig.DEFAULT_STRETCH);
    }
}
