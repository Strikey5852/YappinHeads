package com.strikey.yappinheads.client;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
import com.mojang.logging.LogUtils;
import com.strikey.yappinheads.YappinHeads;
import com.strikey.yappinheads.net.MouthData;
import dev.architectury.platform.Platform;
import net.minecraft.util.Mth;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class YapConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .setPrettyPrinting()
            .create();
    public static final int DEFAULT_STRETCH = 4;
    private static YapConfig instance = new YapConfig();

    public boolean enabled = true;
    public String myMouth = "void";
    public float mouthPosition = 0f;
    public float mouthOffset = 0f;
    public int maxStretch = DEFAULT_STRETCH;
    public Map<UUID, PlayerMouth> playerMouths = new HashMap<>();

    public static YapConfig get() {
        return instance;
    }

    private static Path file() {
        return Platform.getConfigFolder().resolve(YappinHeads.MOD_ID).resolve("yappinheads.json");
    }

    public static void load() {
        Path path = file();
        if (Files.isRegularFile(path)) {
            try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                YapConfig loaded = GSON.fromJson(r, YapConfig.class);
                if (loaded != null) instance = loaded;
            } catch (Exception e) {
                LOGGER.warn("[Yappin' Heads] Couldn't read {}, using defaults: {}", path, e.getMessage());
            }
        }
        instance.clamp();
        save();
    }

    public static void save() {
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, w);
            }
        } catch (IOException e) {
            LOGGER.error("[Yappin' Heads] Couldn't save {}", path, e);
        }
    }

    private void clamp() {
        if (myMouth == null) myMouth = "void";
        mouthPosition = Mth.clamp(Math.round(mouthPosition * 2f) / 2f, MouthData.MIN_POSITION, MouthData.MAX_POSITION);
        mouthOffset = Mth.clamp(Math.round(mouthOffset * 2f) / 2f, -MouthData.MAX_OFFSET, MouthData.MAX_OFFSET);
        maxStretch = Mth.clamp(maxStretch, 1, MouthData.MAX_STRETCH);
        if (playerMouths == null) playerMouths = new HashMap<>();
        playerMouths.values().removeIf(m -> m == null || m == PlayerMouth.THEIRS);
    }

    public enum PlayerMouth {
        @SerializedName("theirs") THEIRS,
        @SerializedName("random") RANDOM,
        @SerializedName("none") NONE
    }
}
