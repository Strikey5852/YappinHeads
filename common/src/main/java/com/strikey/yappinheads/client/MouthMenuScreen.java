package com.strikey.yappinheads.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.strikey.yappinheads.client.YapConfig.PlayerMouth;
import com.strikey.yappinheads.net.MouthData;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public class MouthMenuScreen extends Screen {
    private static final int COL_W = 150;
    private static final int GAP = 4;
    private static final int ROW_H = 24;
    private static final int TOP = 30;
    private static final long STATUS_MS = 3000;
    private static final ResourceLocation SCROLLER = ResourceLocation.withDefaultNamespace("widget/scroller");
    private static final ResourceLocation SCROLLER_BACKGROUND = ResourceLocation.withDefaultNamespace("widget/scroller_background");
    private static final ResourceLocation PANEL = ResourceLocation.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final ResourceLocation INWORLD_PANEL = ResourceLocation.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");

    private final @Nullable Screen parent;
    private int left, areaBottom;
    private boolean playersTab;
    private @Nullable UUID selected;
    private @Nullable CycleButton<PlayerMouth> modeButton;
    private @Nullable Button saveButton;
    private @Nullable IntSlider offsetSlider;
    private @Nullable Component status;
    private long statusUntil;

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
        int rows = playersTab ? 2 : 3;
        int optionsTop = height - rows * ROW_H - 4;
        areaBottom = optionsTop - 8;
        modeButton = null;
        saveButton = null;
        offsetSlider = null;

        Button mine = addRenderableWidget(Button.builder(Component.translatable("yappinheads.menu.tab.mine"),
                b -> switchTab(false)).bounds(left, 4, COL_W, 20).build());
        Button players = addRenderableWidget(Button.builder(Component.translatable("yappinheads.menu.tab.players"),
                b -> switchTab(true)).bounds(right, 4, COL_W, 20).build());
        mine.active = playersTab;
        players.active = !playersTab;

        if (playersTab) {
            initPlayers(cfg, right, optionsTop);
        } else {
            initMine(cfg, right, optionsTop);
        }

        int y = optionsTop + (rows - 1) * ROW_H;
        addRenderableWidget(CycleButton.onOffBuilder(cfg.enabled)
                .create(left, y, COL_W, 20, Component.translatable("yappinheads.menu.enabled"),
                        (b, v) -> cfg.enabled = v));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(right, y, COL_W, 20).build());
    }

    private void initMine(YapConfig cfg, int right, int optionsTop) {
        MouthList list = new MouthList(minecraft, COL_W, areaBottom - TOP, TOP);
        list.setX(right);
        addRenderableWidget(list);
        setInitialFocus(list);

        int bw = (COL_W - GAP) / 2;
        addRenderableWidget(Button.builder(Component.translatable("yappinheads.menu.open_folder"),
                b -> Util.getPlatform().openPath(MouthRegistry.folder())).bounds(right, optionsTop, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("yappinheads.menu.reload"), b -> {
            MouthRegistry.reload();
            rebuildWidgets();
        }).bounds(right + bw + GAP, optionsTop, bw, 20).build());

        addRenderableWidget(new IntSlider(left, optionsTop, COL_W, 20, MouthData.MIN_POSITION * 2, MouthData.MAX_POSITION * 2,
                Math.round(cfg.mouthPosition * 2), MouthMenuScreen::positionLabel, v -> cfg.mouthPosition = v / 2f));
        int max = Math.round(MouthData.MAX_OFFSET * 2);
        offsetSlider = addRenderableWidget(new IntSlider(left, optionsTop + ROW_H, COL_W, 20, -max, max, Math.round(cfg.mouthOffset * 2),
                MouthMenuScreen::offsetLabel, v -> cfg.mouthOffset = v / 2f));
        refreshOffsetSlider();
        addRenderableWidget(new IntSlider(right, optionsTop + ROW_H, COL_W, 20, 1, MouthData.MAX_STRETCH, cfg.maxStretch,
                v -> Component.translatable("yappinheads.menu.stretch", v),
                v -> cfg.maxStretch = v));
    }

    private void refreshOffsetSlider() {
        if (offsetSlider == null) return;
        YapConfig cfg = YapConfig.get();
        MouthStyle style = MouthRegistry.resolve(cfg.myMouth, RemoteMouths.ownId());
        float limit = style == null ? MouthData.MAX_OFFSET : style.clampOffset(MouthData.MAX_OFFSET);
        int max = Math.round(limit * 2);
        offsetSlider.setRange(-max, max, Math.round(cfg.mouthOffset * 2));
    }

    private void initPlayers(YapConfig cfg, int right, int optionsTop) {
        modeButton = addRenderableWidget(CycleButton.<PlayerMouth>builder(
                        m -> Component.translatable("yappinheads.menu.player_mouth." + m.name().toLowerCase(Locale.ROOT)))
                .withValues(PlayerMouth.values())
                .withInitialValue(PlayerMouth.THEIRS)
                .create(left, optionsTop, COL_W, 20, Component.translatable("yappinheads.menu.player_mouth"),
                        (b, v) -> {
                            if (selected == null) return;
                            if (v == PlayerMouth.THEIRS) cfg.playerMouths.remove(selected);
                            else cfg.playerMouths.put(selected, v);
                        }));
        saveButton = addRenderableWidget(Button.builder(Component.translatable("yappinheads.menu.save"), b -> {
            MouthData data = selected == null ? null : RemoteMouths.data(selected);
            if (data == null) return;
            status = MouthRegistry.save(data);
            statusUntil = Util.getMillis() + STATUS_MS;
        }).bounds(right, optionsTop, COL_W, 20).build());

        PlayerList list = new PlayerList(minecraft, COL_W, areaBottom - TOP, TOP);
        list.setX(right);
        addRenderableWidget(list);
        setInitialFocus(list);
        refreshPlayerButtons();
    }

    public void onReload() {
        rebuildWidgets();
    }

    private void switchTab(boolean players) {
        playersTab = players;
        rebuildWidgets();
    }

    private void refreshPlayerButtons() {
        if (modeButton == null || saveButton == null) return;
        modeButton.active = selected != null;
        modeButton.setValue(selected == null ? PlayerMouth.THEIRS : RemoteMouths.mode(selected));
        saveButton.active = selected != null && RemoteMouths.data(selected) != null;
    }

    @Override
    public void tick() {
        if (playersTab && saveButton != null) {
            saveButton.active = selected != null && RemoteMouths.data(selected) != null;
        }
    }

    private static String pixels(int halves) {
        int abs = Math.abs(halves);
        return abs % 2 == 0 ? String.valueOf(abs / 2) : String.valueOf(abs / 2f);
    }

    private static Component offsetLabel(int halves) {
        String px = pixels(halves);
        Component value = halves == 0 ? Component.translatable("yappinheads.menu.mouth_offset.default")
                : halves < 0 ? Component.translatable("yappinheads.menu.mouth_offset.left", px)
                : Component.translatable("yappinheads.menu.mouth_offset.right", px);
        return Component.translatable("yappinheads.menu.mouth_offset", value);
    }

    private static Component positionLabel(int halves) {
        String px = pixels(halves);
        Component value = halves == 0 ? Component.translatable("yappinheads.menu.mouth_position.default")
                : halves < 0 ? Component.translatable("yappinheads.menu.mouth_position.higher", px)
                : Component.translatable("yappinheads.menu.mouth_position.lower", px);
        return Component.translatable("yappinheads.menu.mouth_position", value);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        drawPanel(gfx);
        if (playersTab) {
            renderPlayer(gfx);
        } else {
            renderMine(gfx);
        }
    }

    private void renderMine(GuiGraphics gfx) {
        YapConfig cfg = YapConfig.get();
        MouthStyle style = MouthRegistry.resolve(cfg.myMouth, RemoteMouths.ownId());
        Component label = style == null ? null : Component.literal(style.id());
        int labelY = drawFigure(gfx, skin(), style, cfg.mouthOffset, cfg.mouthPosition, cfg.maxStretch);
        if (label == null) {
            gfx.drawWordWrap(font, Component.translatable("yappinheads.menu.empty"), left + 4, labelY, COL_W - 8, 0xFFAAAA);
        } else {
            gfx.drawCenteredString(font, label, left + COL_W / 2, labelY, 0xFFFFFF);
        }

        int skipped = MouthRegistry.skipped();
        if (skipped > 0) {
            drawFooter(gfx, Component.translatable("yappinheads.menu.skipped", skipped), 0xFFAA55);
        }
    }

    private void renderPlayer(GuiGraphics gfx) {
        ClientPacketListener connection = minecraft.getConnection();
        PlayerInfo info = selected == null || connection == null ? null : connection.getPlayerInfo(selected);
        if (info != null) {
            RemoteMouths.Shown shown = RemoteMouths.shown(selected);
            MouthStyle style = shown == null ? null : shown.style();
            int labelY = drawFigure(gfx, info.getSkin(), style,
                    shown == null ? 0f : shown.offset(), shown == null ? 0f : shown.position(),
                    shown == null ? 1 : shown.stretch());
            Component mouth = style == null ? Component.translatable("yappinheads.menu.player_mouth.none")
                    : Component.literal(style.id());
            gfx.drawCenteredString(font, Component.translatable("yappinheads.menu.player_label",
                    info.getProfile().getName(), mouth), left + COL_W / 2, labelY, 0xFFFFFF);
        }

        if (!RemoteMouths.canSync()) {
            drawFooter(gfx, Component.translatable("yappinheads.menu.no_sync"), 0xFFAA55);
        } else if (status != null && Util.getMillis() < statusUntil) {
            drawFooter(gfx, status, 0xAAFFAA);
        } else if (info != null && RemoteMouths.mode(selected) == PlayerMouth.THEIRS && RemoteMouths.data(selected) == null) {
            drawFooter(gfx, Component.translatable("yappinheads.menu.not_synced"), 0xFFAA55);
        }
    }

    private void drawFooter(GuiGraphics gfx, Component text, int color) {
        List<FormattedCharSequence> lines = font.split(text, COL_W - 8);
        int y = areaBottom - 3 - lines.size() * font.lineHeight;
        for (FormattedCharSequence line : lines) {
            gfx.drawCenteredString(font, line, left + COL_W / 2, y, color);
            y += font.lineHeight;
        }
    }

    private int drawFigure(GuiGraphics gfx, PlayerSkin skin, @Nullable MouthStyle style, float offset, float position, int stretch) {
        int arm = skin.model() == PlayerSkin.Model.SLIM ? 3 : 4;
        int availH = areaBottom - TOP - 8 - 12 - 2 * font.lineHeight;
        int rows = 8 + 12;
        int scale = Math.max(1, Math.min((COL_W - 8) / (8 + 2 * arm), availH / rows));
        int x = left + (COL_W - (8 + 2 * arm) * scale) / 2;
        int y = TOP + 4 + (availH - rows * scale) / 2;

        gfx.pose().pushPose();
        gfx.pose().translate(x, y, 0);
        gfx.pose().scale(scale, scale, 1);
        drawBody(gfx, skin, arm);
        PlayerFaceRenderer.draw(gfx, skin, arm, 0, 8);
        if (style != null) drawMouth(gfx, style, arm, stretch, offset, position);
        gfx.pose().popPose();
        return y + rows * scale + 4;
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
        gfx.blit(tex, 0, 8, 44f, 20f, arm, 12, 64, 64);
        gfx.blit(tex, arm, 8, 20f, 20f, 8, 12, 64, 64);
        gfx.blit(tex, arm + 8, 8, 36f, 52f, arm, 12, 64, 64);
        RenderSystem.enableBlend();
        gfx.blit(tex, 0, 8, 44f, 36f, arm, 12, 64, 64);
        gfx.blit(tex, arm, 8, 20f, 36f, 8, 12, 64, 64);
        gfx.blit(tex, arm + 8, 8, 52f, 52f, arm, 12, 64, 64);
        RenderSystem.disableBlend();
    }

    private static void drawMouth(GuiGraphics gfx, MouthStyle style, int arm, int maxStretch, float offset, float yOffset) {
        int h = MouthTracker.previewHeight(maxStretch);
        if (h == 0) return;

        gfx.pose().pushPose();
        gfx.pose().translate(arm + 4 + style.x0(offset), 6 + yOffset, 0);
        int w = style.width();
        for (MouthSlices.Slice sl : MouthSlices.of(style, h)) {
            gfx.blit(style.texture(), 0, sl.y0(), w, sl.y1() - sl.y0(),
                    0f, sl.row0(), w, sl.row1() - sl.row0(), w, style.height());
        }
        gfx.pose().popPose();
    }

    private PlayerSkin skin() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) return mc.player.getSkin();
        return mc.getSkinManager().getInsecureSkin(mc.getGameProfile());
    }

    @Override
    public void onClose() {
        YapConfig.save();
        RemoteMouths.sendMine();
        minecraft.setScreen(parent);
    }

    private class PlayerList extends PanelList<PlayerList.Entry> {
        PlayerList(Minecraft mc, int w, int h, int y) {
            super(mc, w, h, y);
            if (mc.getConnection() == null) return;
            UUID own = RemoteMouths.ownId();
            mc.getConnection().getOnlinePlayers().stream()
                    .filter(p -> !p.getProfile().getId().equals(own))
                    .sorted(Comparator.comparing(p -> p.getProfile().getName(), String.CASE_INSENSITIVE_ORDER))
                    .forEach(p -> {
                        Entry e = new Entry(p);
                        addEntry(e);
                        if (p.getProfile().getId().equals(selected)) setSelected(e);
                    });
            if (getSelected() == null && !children().isEmpty()) setSelected(children().getFirst());
            if (getSelected() != null) centerScrollOn(getSelected());
        }

        @Override
        public void setSelected(@Nullable Entry entry) {
            super.setSelected(entry);
            UUID id = entry == null ? null : entry.info.getProfile().getId();
            if (!Objects.equals(id, selected)) status = null;
            selected = id;
            refreshPlayerButtons();
        }

        @Override
        public void renderWidget(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(gfx, mouseX, mouseY, partialTick);
            if (children().isEmpty()) {
                gfx.drawCenteredString(font, Component.translatable("yappinheads.menu.no_players"),
                        getX() + width / 2, getY() + 8, 0xAAAAAA);
            }
        }

        private class Entry extends ObjectSelectionList.Entry<Entry> {
            private final PlayerInfo info;

            Entry(PlayerInfo info) {
                this.info = info;
            }

            @Override
            public void render(GuiGraphics gfx, int index, int top, int rowLeft, int rowWidth, int rowHeight,
                               int mouseX, int mouseY, boolean hovered, float partialTick) {
                int box = rowHeight - 4;
                int bx = rowLeft + 2, by = top + (rowHeight - box) / 2;
                PlayerFaceRenderer.draw(gfx, info.getSkin(), bx, by, box);

                PlayerMouth mode = RemoteMouths.mode(info.getProfile().getId());
                int rx = rowLeft + rowWidth - 7;
                if (mode != PlayerMouth.THEIRS) {
                    Component tag = Component.translatable("yappinheads.menu.player_mouth." + mode.name().toLowerCase(Locale.ROOT));
                    rx -= font.width(tag);
                    gfx.drawString(font, tag, rx, top + (rowHeight - 8) / 2, 0x808080);
                    rx -= 4;
                }

                int tx = bx + box + 5;
                String name = font.plainSubstrByWidth(info.getProfile().getName(), rx - tx);
                gfx.drawString(font, name, tx, top + (rowHeight - 8) / 2, 0xFFFFFF);
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                setSelected(this);
                return true;
            }

            @Override
            public Component getNarration() {
                return Component.literal(info.getProfile().getName());
            }
        }
    }

    private class MouthList extends PanelList<MouthList.Entry> {
        MouthList(Minecraft mc, int w, int h, int y) {
            super(mc, w, h, y);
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
            refreshOffsetSlider();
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

    private abstract static class PanelList<E extends ObjectSelectionList.Entry<E>> extends ObjectSelectionList<E> {
        PanelList(Minecraft mc, int w, int h, int y) {
            super(mc, w, h, y, 18);
        }

        @Override
        public void renderWidget(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(gfx, mouseX, mouseY, partialTick);
            if (scrollbarVisible()) return;
            int x = getScrollbarPosition();
            RenderSystem.enableBlend();
            gfx.blitSprite(SCROLLER_BACKGROUND, x, getY(), 6, height);
            gfx.setColor(0.5f, 0.5f, 0.5f, 1f);
            gfx.blitSprite(SCROLLER, x, getY(), 6, height);
            gfx.setColor(1f, 1f, 1f, 1f);
            RenderSystem.disableBlend();
        }

        @Override
        public int getRowWidth() {
            return width - 20;
        }

        @Override
        protected int getScrollbarPosition() {
            return getX() + width - 6;
        }
    }

    private static final class IntSlider extends AbstractSliderButton {
        private int min, max;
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

        void setRange(int min, int max, int value) {
            this.min = min;
            this.max = max;
            active = max > min;
            this.value = active ? (Mth.clamp(value, min, max) - min) / (double) (max - min) : 0.5;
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
