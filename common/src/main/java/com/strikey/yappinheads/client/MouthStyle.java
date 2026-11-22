package com.strikey.yappinheads.client;

import net.minecraft.resources.ResourceLocation;

public record MouthStyle(String id, ResourceLocation texture,
                         int width, int height, int topCap, int bottomCap, float xOffset) {

    public float x0() {
        return -width / 2f + xOffset;
    }
}
