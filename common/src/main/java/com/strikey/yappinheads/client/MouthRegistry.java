package com.strikey.yappinheads.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.strikey.yappinheads.YappinHeads;
import com.strikey.yappinheads.net.MouthData;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

public final class MouthRegistry {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final String[] DEFAULTS = {"void", "chompers", "buck", "gob", "snaggle",
            "grin", "goldie", "yawn", "chasm", "tongue"};

    private static final Map<String, MouthStyle> STYLES = new TreeMap<>();
    private static final Map<String, byte[]> PNGS = new HashMap<>();
    private static final List<ResourceLocation> REGISTERED = new ArrayList<>();
    private static List<MouthStyle> ordered = List.of();
    private static int skipped;

    public static Path folder() {
        return Platform.getConfigFolder().resolve(YappinHeads.MOD_ID).resolve("mouths");
    }

    public static Collection<MouthStyle> all() {
        return Collections.unmodifiableCollection(STYLES.values());
    }

    public static byte[] png(String id) {
        return PNGS.get(id);
    }

    public static int skipped() {
        return skipped;
    }

    public static MouthStyle resolve(String id, UUID player) {
        MouthStyle s = id == null ? null : STYLES.get(id);
        if (s != null || ordered.isEmpty()) return s;
        return ordered.get(Math.floorMod(player.hashCode(), ordered.size()));
    }

    private static String sanitize(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
    }

    public static void reload() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        for (ResourceLocation rl : REGISTERED) textures.release(rl);
        REGISTERED.clear();
        STYLES.clear();
        PNGS.clear();
        ordered = List.of();
        skipped = 0;

        Path dir = folder();
        ensureDefaults(dir);
        Path textureDir = dir.resolve("textures");

        List<Path> pngs;
        try (Stream<Path> files = Files.list(textureDir)) {
            pngs = files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    // on a name clash, void.png wins over VOID.png
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString().toLowerCase(Locale.ROOT))
                            .thenComparing(p -> p.getFileName().toString(), Comparator.reverseOrder()))
                    .toList();
        } catch (IOException e) {
            LOGGER.error("[Yappin' Heads] Couldn't list {}", textureDir, e);
            return;
        }

        for (Path png : pngs) {
            String file = png.getFileName().toString();
            String baseName = file.substring(0, file.length() - 4);
            String id = sanitize(baseName);
            if (STYLES.containsKey(id)) {
                LOGGER.warn("[Yappin' Heads] Skipping {}: another mouth already uses the name '{}'", file, id);
                skipped++;
                continue;
            }
            MouthStyle style = load(textures, png, dir.resolve("settings").resolve(baseName + ".json"), id);
            if (style == null) {
                skipped++;
            } else {
                STYLES.put(id, style);
            }
        }
        ordered = List.copyOf(STYLES.values());
        LOGGER.info("[Yappin' Heads] Loaded {} mouth(s) from {} ({} skipped)", STYLES.size(), textureDir, skipped);
    }

    private static MouthStyle load(TextureManager textures, Path png, Path settings, String id) {
        byte[] bytes;
        NativeImage image;
        try {
            bytes = Files.readAllBytes(png);
            if (bytes.length > MouthData.MAX_PNG_BYTES) {
                LOGGER.warn("[Yappin' Heads] Skipping {}: file is over {} bytes", png.getFileName(), MouthData.MAX_PNG_BYTES);
                return null;
            }
            image = NativeImage.read(bytes);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("[Yappin' Heads] Skipping {}: not a readable PNG ({})", png.getFileName(), e.getMessage());
            return null;
        }

        int w = image.getWidth(), h = image.getHeight();
        if (w > MouthData.MAX_WIDTH || h > MouthData.MAX_HEIGHT) {
            LOGGER.warn("[Yappin' Heads] Skipping {}: {}x{} is too big (max {}x{})",
                    png.getFileName(), w, h, MouthData.MAX_WIDTH, MouthData.MAX_HEIGHT);
            image.close();
            return null;
        }

        int top = h >= 3 ? 1 : 0, bottom = h >= 3 ? 1 : 0;
        float xOffset = 0f;

        if (!Files.isRegularFile(settings)) {
            try (InputStream bundled = YappinHeads.class.getResourceAsStream(
                    "/assets/" + YappinHeads.MOD_ID + "/default_mouths/" + settings.getFileName())) {
                if (bundled != null) Files.copy(bundled, settings);
                else writeSettings(settings, top, bottom, 0f);
            } catch (IOException e) {
                LOGGER.warn("[Yappin' Heads] Couldn't write {}: {}", settings.getFileName(), e.getMessage());
            }
        }
        if (Files.isRegularFile(settings)) {
            try (Reader r = Files.newBufferedReader(settings, StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
                if (json.has("fixed_top_rows")) top = json.get("fixed_top_rows").getAsInt();
                if (json.has("fixed_bottom_rows")) bottom = json.get("fixed_bottom_rows").getAsInt();
                if (json.has("offset")) xOffset = json.get("offset").getAsFloat();
            } catch (Exception e) {
                LOGGER.warn("[Yappin' Heads] Ignoring {}: {}", settings.getFileName(), e.getMessage());
            }
        }

        if (top < 0 || bottom < 0 || top + bottom > h - 1) {
            LOGGER.warn("[Yappin' Heads] {}: caps {}+{} leave no row to stretch in a {}-row texture; disabling caps",
                    png.getFileName(), top, bottom, h);
            top = 0;
            bottom = 0;
        }

        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(YappinHeads.MOD_ID, "mouth/" + id);
        REGISTERED.add(rl);
        PNGS.put(id, bytes);
        return create(textures, rl, id, image, top, bottom, xOffset);
    }

    static MouthStyle create(TextureManager textures, ResourceLocation rl, String id, NativeImage image,
                             int top, int bottom, float xOffset) {
        int w = image.getWidth();
        // half-pixel steps, kept inside the 8 px face
        xOffset = Mth.clamp(Math.round(xOffset * 2f) / 2f, -4f + w / 2f, 4f - w / 2f);
        textures.register(rl, new DynamicTexture(image));
        return new MouthStyle(id, rl, w, image.getHeight(), top, bottom, xOffset);
    }

    private static void writeSettings(Path settings, int top, int bottom, float xOffset) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("fixed_top_rows", top);
        json.addProperty("fixed_bottom_rows", bottom);
        if (xOffset == (int) xOffset) json.addProperty("offset", (int) xOffset);
        else json.addProperty("offset", xOffset);
        Files.writeString(settings, GSON.toJson(json) + "\n");
    }

    public static Component save(MouthData data) {
        Path dir = folder();
        String base = sanitize(data.name());
        try {
            Files.createDirectories(dir.resolve("textures"));
            Files.createDirectories(dir.resolve("settings"));
            for (int i = 1; ; i++) {
                String name = i == 1 ? base : base + "_" + i;
                Path png = dir.resolve("textures").resolve(name + ".png");
                if (Files.exists(png)) {
                    MouthStyle existing = STYLES.get(name);
                    if (existing != null && existing.topCap() == data.topRows()
                            && existing.bottomCap() == data.bottomRows() && existing.xOffset() == data.shift()
                            && Arrays.equals(Files.readAllBytes(png), data.png())) {
                        return Component.translatable("yappinheads.menu.save.exists", name);
                    }
                    continue;
                }
                Files.write(png, data.png());
                writeSettings(dir.resolve("settings").resolve(name + ".json"), data.topRows(), data.bottomRows(), data.shift());
                reload();
                return Component.translatable("yappinheads.menu.save.done", name);
            }
        } catch (IOException e) {
            LOGGER.error("[Yappin' Heads] Couldn't save mouth {}", data.name(), e);
            return Component.translatable("yappinheads.menu.save.failed");
        }
    }

    private static void ensureDefaults(Path dir) {
        Path marker = dir.resolveSibling(".installed_mouths");
        try {
            Set<String> installed = Files.isDirectory(dir) && Files.exists(marker)
                    ? new HashSet<>(Files.readAllLines(marker)) : new HashSet<>();
            Path textureDir = dir.resolve("textures");
            Files.createDirectories(textureDir);
            Files.createDirectories(dir.resolve("settings"));
            boolean changed = false;
            for (String name : DEFAULTS) {
                if (!installed.add(name)) continue;
                changed = true;
                Path target = textureDir.resolve(name + ".png");
                if (Files.exists(target)) continue;
                try (InputStream in = YappinHeads.class.getResourceAsStream(
                        "/assets/" + YappinHeads.MOD_ID + "/default_mouths/" + name + ".png")) {
                    if (in != null) Files.copy(in, target);
                    else LOGGER.warn("[Yappin' Heads] Missing bundled file {}.png", name);
                }
            }
            if (changed) Files.write(marker, installed);
        } catch (IOException e) {
            LOGGER.error("[Yappin' Heads] Couldn't set up {}", dir, e);
        }
    }
}
