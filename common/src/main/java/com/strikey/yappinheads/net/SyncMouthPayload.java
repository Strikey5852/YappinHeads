package com.strikey.yappinheads.net;

import com.strikey.yappinheads.YappinHeads;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

public record SyncMouthPayload(UUID player, Optional<MouthData> data) implements CustomPacketPayload {
    public static final Type<SyncMouthPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(YappinHeads.MOD_ID, MouthData.VERSION + "/sync_mouth"));
    public static final StreamCodec<FriendlyByteBuf, SyncMouthPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SyncMouthPayload::player,
            ByteBufCodecs.optional(MouthData.CODEC), SyncMouthPayload::data,
            SyncMouthPayload::new);

    @Override
    public Type<SyncMouthPayload> type() {
        return TYPE;
    }
}
