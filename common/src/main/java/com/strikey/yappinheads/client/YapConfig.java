package com.strikey.yappinheads.client;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import com.strikey.yappinheads.YappinHeads;
import dev.architectury.platform.Platform;
import net.minecraft.util.Mth;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class YapConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .setPrettyPrinting()
            .create();
    private static YapConfig instance = new YapConfig();

    public boolean enabled = true;
    public String myMouth = "void";
    public int mouthPosition = 0;
    public int maxStretch = 4;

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
        mouthPosition = Mth.clamp(mouthPosition, -6, 1);
        maxStretch = Mth.clamp(maxStretch, 1, 12);
    }
}
