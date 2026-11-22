package com.strikey.yappinheads.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public class MouthMenuScreen extends Screen {
    private static final int COL_W = 150;
    private static final int GAP = 4;
    private static final int ROW_H = 24;
    private static final int OPTION_ROWS = 2;
    private static final int TOP = 24;
    private static final long LOOP_MS = 1200;
    private static final int MAX_STRETCH = 12;
    private static final ResourceLocation PANEL = ResourceLocation.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final ResourceLocation INWORLD_PANEL = ResourceLocation.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");

    private final @Nullable Screen parent;
    private int left, areaBottom;

    public MouthMenuScreen(@Nullable Screen parent) {
        super(Component.translatable("yappinheads.menu.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        YapConfig cfg = YapConfig.get();
        int cx = width / 2;
        left = cx - COL_W - GAP / 2;
        int right = cx + GAP / 2;
        int optionsTop = height - OPTION_ROWS * ROW_H - 4;
        areaBottom = optionsTop - 8;

        MouthList list = new MouthList(minecraft, COL_W, areaBottom - TOP - ROW_H, TOP);
        list.setX(right);
        addRenderableWidget(list);
        setInitialFocus(list);

        int bw = (COL_W - GAP) / 2;
        addRenderableWidget(Button.builder(Component.translatable("yappinheads.menu.open_folder"),
                b -> Util.getPlatform().openPath(MouthRegistry.folder())).bounds(right, areaBottom - 18, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("yappinheads.menu.reload"), b -> {
            MouthRegistry.reload();
            rebuildWidgets();
        }).bounds(right + bw + GAP, areaBottom - 18, bw, 20).build());

        int y = optionsTop;
        addRenderableWidget(new IntSlider(left, y, COL_W, 20, -6, 1, cfg.mouthPosition,
                MouthMenuScreen::positionLabel, v -> cfg.mouthPosition = v));
        addRenderableWidget(new IntSlider(right, y, COL_W, 20, 1, MAX_STRETCH, cfg.maxStretch,
                v -> Component.translatable("yappinheads.menu.stretch", v),
                v -> cfg.maxStretch = v));
        y += ROW_H;

        addRenderableWidget(CycleButton.onOffBuilder(cfg.enabled)
                .create(left, y, COL_W, 20, Component.translatable("yappinheads.menu.enabled"),
                        (b, v) -> cfg.enabled = v));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(right, y, COL_W, 20).build());
    }

    private static Component positionLabel(int v) {
        Component value = v == 0 ? Component.translatable("yappinheads.menu.mouth_position.default")
                : v < 0 ? Component.translatable("yappinheads.menu.mouth_position.higher", -v)
                : Component.translatable("yappinheads.menu.mouth_position.lower", v);
        return Component.translatable("yappinheads.menu.mouth_position", value);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        gfx.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        drawPanel(gfx);

        YapConfig cfg = YapConfig.get();
        MouthStyle style = MouthRegistry.resolve(cfg.myMouth, ownId());
        PlayerSkin skin = skin();
        int arm = skin.model() == PlayerSkin.Model.SLIM ? 3 : 4;

        int skipped = MouthRegistry.skipped();
        int availH = areaBottom - TOP - 8 - 12 - (skipped > 0 ? 10 : 0);
        int rows = 8 + 12;
        int scale = Math.max(1, Math.min((COL_W - 8) / (8 + 2 * arm), availH / rows));
        int x = left + (COL_W - (8 + 2 * arm) * scale) / 2;
        int y = TOP + 4 + (availH - rows * scale) / 2;

        gfx.pose().pushPose();
        gfx.pose().translate(x, y, 0);
        gfx.pose().scale(scale, scale, 1);
        drawBody(gfx, skin, arm);
        PlayerFaceRenderer.draw(gfx, skin, arm, 0, 8);
        if (style != null) drawMouth(gfx, style, arm, cfg.maxStretch, cfg.mouthPosition);
        gfx.pose().popPose();

        int labelY = y + rows * scale + 4;
        if (style == null) {
            gfx.drawWordWrap(font, Component.translatable("yappinheads.menu.empty"), left + 4, labelY, COL_W - 8, 0xFFAAAA);
        } else {
            gfx.drawCenteredString(font, style.id(), left + COL_W / 2, labelY, 0xFFFFFF);
        }

        if (skipped > 0) {
            gfx.drawCenteredString(font, Component.translatable("yappinheads.menu.skipped", skipped),
                    left + COL_W / 2, areaBottom - 12, 0xFFAA55);
        }
    }

    private void drawPanel(GuiGraphics gfx) {
        boolean inWorld = minecraft.level != null;
        int h = areaBottom - TOP;
        RenderSystem.enableBlend();
        gfx.blit(inWorld ? INWORLD_PANEL : PANEL, left, TOP, (float) (left + COL_W), (float) areaBottom, COL_W, h, 32, 32);
        gfx.blit(inWorld ? INWORLD_HEADER_SEPARATOR : HEADER_SEPARATOR, left, TOP - 2, 0f, 0f, COL_W, 2, 32, 2);
        gfx.blit(inWorld ? INWORLD_FOOTER_SEPARATOR : FOOTER_SEPARATOR, left, areaBottom, 0f, 0f, COL_W, 2, 32, 2);
        RenderSystem.disableBlend();
    }

    private static void drawBody(GuiGraphics gfx, PlayerSkin skin, int arm) {
        ResourceLocation tex = skin.texture();
        gfx.blit(tex, 0, 8, 0f, 20f, arm, 12, 64, 64);
        gfx.blit(tex, arm, 8, 20f, 20f, 8, 12, 64, 64);
        gfx.blit(tex, arm + 8, 8, 36f, 52f, arm, 12, 64, 64);
        RenderSystem.enableBlend();
        gfx.blit(tex, 0, 8, 44f, 36f, arm, 12, 64, 64);
        gfx.blit(tex, arm, 8, 20f, 36f, 8, 12, 64, 64);
        gfx.blit(tex, arm + 8, 8, 52f, 52f, arm, 12, 64, 64);
        RenderSystem.disableBlend();
    }

    private static void drawMouth(GuiGraphics gfx, MouthStyle style, int arm, int maxStretch, int yOffset) {
        float t = (Util.getMillis() % LOOP_MS) / (float) LOOP_MS;
        float level = 0.5f - 0.5f * Mth.cos(t * Mth.TWO_PI);
        int h = 1 + Math.round(level * (maxStretch - 1));

        gfx.pose().pushPose();
        gfx.pose().translate(arm + 4 + style.x0(), 6 + yOffset, 0);
        int w = style.width();
        for (MouthSlices.Slice sl : MouthSlices.of(style, h)) {
            gfx.blit(style.texture(), 0, sl.y0(), w, sl.y1() - sl.y0(),
                    0f, sl.row0(), w, sl.row1() - sl.row0(), w, style.height());
        }
        gfx.pose().popPose();
    }

    private UUID ownId() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null ? mc.player.getUUID() : mc.getGameProfile().getId();
    }

    private PlayerSkin skin() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) return mc.player.getSkin();
        return mc.getSkinManager().getInsecureSkin(mc.getGameProfile());
    }

    @Override
    public void onClose() {
        YapConfig.save();
        minecraft.setScreen(parent);
    }

    private class MouthList extends ObjectSelectionList<MouthList.Entry> {
        MouthList(Minecraft mc, int w, int h, int y) {
            super(mc, w, h, y, 18);
            String current = YapConfig.get().myMouth;
            for (MouthStyle s : MouthRegistry.all()) {
                Entry e = new Entry(s);
                addEntry(e);
                if (s.id().equals(current)) setSelected(e);
            }
            if (getSelected() != null) centerScrollOn(getSelected());
        }

        @Override
        public void setSelected(@Nullable Entry entry) {
            super.setSelected(entry);
            if (entry != null) YapConfig.get().myMouth = entry.style.id();
        }

        @Override
        public int getRowWidth() {
            return width - 20;
        }

        @Override
        protected int getScrollbarPosition() {
            return getX() + width - 6;
        }

        private class Entry extends ObjectSelectionList.Entry<Entry> {
            private final MouthStyle style;

            Entry(MouthStyle style) {
                this.style = style;
            }

            @Override
            public void render(GuiGraphics gfx, int index, int top, int rowLeft, int rowWidth, int rowHeight,
                               int mouseX, int mouseY, boolean hovered, float partialTick) {
                int box = rowHeight - 4;
                int bx = rowLeft + 2, by = top + (rowHeight - box) / 2;
                gfx.fill(bx - 1, by - 1, bx + box + 1, by + box + 1, 0xFF373737);
                gfx.fill(bx, by, bx + box, by + box, 0xFF8B8B8B);
                int s = Math.max(1, Math.min(box / style.width(), box / style.height()));
                int pw = style.width(), ph = style.height();
                gfx.pose().pushPose();
                gfx.pose().translate(bx + (box - pw * s) / 2f, by + (box - ph * s) / 2f, 0);
                gfx.pose().scale(s, s, 1);
                gfx.blit(style.texture(), 0, 0, 0f, 0f, pw, ph, pw, ph);
                gfx.pose().popPose();

                int tx = bx + box + 5;
                String name = font.plainSubstrByWidth(style.id(), rowLeft + rowWidth - tx - 3);
                gfx.drawString(font, name, tx, top + (rowHeight - 8) / 2, 0xFFFFFF);
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                setSelected(this);
                return true;
            }

            @Override
            public Component getNarration() {
                return Component.literal(style.id());
            }
        }
    }

    private static final class IntSlider extends AbstractSliderButton {
        private final int min, max;
        private final IntFunction<Component> label;
        private final IntConsumer setter;

        IntSlider(int x, int y, int w, int h, int min, int max, int value,
                  IntFunction<Component> label, IntConsumer setter) {
            super(x, y, w, h, Component.empty(), (Mth.clamp(value, min, max) - min) / (double) (max - min));
            this.min = min;
            this.max = max;
            this.label = label;
            this.setter = setter;
            updateMessage();
        }

        private int current() {
            return min + (int) Math.round(value * (max - min));
        }

        @Override
        protected void updateMessage() {
            if (label != null) setMessage(label.apply(current()));
        }

        @Override
        protected void applyValue() {
            setter.accept(current());
        }
    }
}
