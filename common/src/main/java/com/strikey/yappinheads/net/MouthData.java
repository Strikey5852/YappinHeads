package com.strikey.yappinheads.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.nio.ByteBuffer;

public record MouthData(String name, byte[] png, int topRows, int bottomRows, float offset,
                        float position, int stretch) {
    public static final String VERSION = "v1";
    public static final int MAX_WIDTH = 8;
    public static final int MAX_HEIGHT = 12;
    public static final int MAX_PNG_BYTES = 8192;
    public static final int MAX_NAME = 64;
    public static final int MIN_POSITION = -6;
    public static final int MAX_POSITION = 1;
    public static final int MAX_STRETCH = 12;
    public static final float MAX_OFFSET = 3.5f;

    private static final byte[] PNG_HEADER = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

    public static final StreamCodec<FriendlyByteBuf, MouthData> CODEC = StreamCodec.of(
            (buf, d) -> {
                buf.writeUtf(d.name, MAX_NAME);
                buf.writeByteArray(d.png);
                buf.writeVarInt(d.topRows);
                buf.writeVarInt(d.bottomRows);
                buf.writeFloat(d.offset);
                buf.writeFloat(d.position);
                buf.writeVarInt(d.stretch);
            },
            buf -> new MouthData(buf.readUtf(MAX_NAME), buf.readByteArray(MAX_PNG_BYTES), buf.readVarInt(),
                    buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readVarInt()));

    public boolean valid() {
        if (name.isEmpty() || name.length() > MAX_NAME || png.length < 24 || png.length > MAX_PNG_BYTES) return false;
        for (int i = 0; i < PNG_HEADER.length; i++) {
            if (png[i] != PNG_HEADER[i]) return false;
        }
        int w = ByteBuffer.wrap(png).getInt(16), h = ByteBuffer.wrap(png).getInt(20);
        return w >= 1 && w <= MAX_WIDTH && h >= 1 && h <= MAX_HEIGHT
                && topRows >= 0 && topRows < h && bottomRows >= 0 && bottomRows < h && topRows + bottomRows <= h - 1
                && Math.abs(offset) <= MAX_OFFSET && offset * 2f == Math.round(offset * 2f)
                && position >= MIN_POSITION && position <= MAX_POSITION && position * 2f == Math.round(position * 2f)
                && stretch >= 1 && stretch <= MAX_STRETCH;
    }
}
