package com.strikey.yappinheads.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public record MouthStyle(String id, ResourceLocation texture,
                         int width, int height, int topCap, int bottomCap) {

    public float clampOffset(float offset) {
        float max = 4f - width / 2f;
        return Mth.clamp(offset, -max, max);
    }

    public float x0(float offset) {
        return -width / 2f + clampOffset(offset);
    }
}
