package com.strikey.yappinheads.net;

import com.strikey.yappinheads.YappinHeads;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SetMouthPayload(MouthData data) implements CustomPacketPayload {
    public static final Type<SetMouthPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(YappinHeads.MOD_ID, MouthData.VERSION + "/set_mouth"));
    public static final StreamCodec<FriendlyByteBuf, SetMouthPayload> CODEC =
            MouthData.CODEC.map(SetMouthPayload::new, SetMouthPayload::data);

    @Override
    public Type<SetMouthPayload> type() {
        return TYPE;
    }
}
