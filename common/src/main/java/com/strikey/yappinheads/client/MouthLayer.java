package com.strikey.yappinheads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

public class MouthLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    // In head-model pixels: the face spans y -8..0 and sits at z -4, with the hat layer at -4.5
    private static final int MOUTH_ROW = 6;
    private static final float FACE_Z = -4.52f;
    private static final float PX = 1f / 16f;
    private static final float SHOW_THRESHOLD = 0.04f;

    public MouthLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        YapConfig cfg = YapConfig.get();
        if (!cfg.enabled || player.isInvisible()) return;

        boolean self = player == Minecraft.getInstance().player;
        MouthStyle style = MouthRegistry.resolve(self ? cfg.myMouth : null, player.getUUID());
        if (style == null) return;

        float level = MouthTracker.getLevel(player.getUUID());
        if (level < SHOW_THRESHOLD) return;

        int h = 1 + Math.round(level * (cfg.maxStretch - 1));
        float top = -8 + MOUTH_ROW + (self ? cfg.mouthPosition : 0);
        float x0 = style.x0();
        float x1 = x0 + style.width();

        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        poseStack.scale(PX, PX, PX);

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(style.texture()));
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0f);
        PoseStack.Pose pose = poseStack.last();
        float rows = style.height();
        for (MouthSlices.Slice sl : MouthSlices.of(style, h)) {
            quad(vc, pose, packedLight, overlay, x0, x1, top + sl.y0(), top + sl.y1(),
                    sl.row0() / rows, sl.row1() / rows);
        }

        poseStack.popPose();
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, int light, int overlay,
                             float x0, float x1, float y0, float y1, float v0, float v1) {
        vertex(vc, pose, light, overlay, x0, y0, 0f, v0);
        vertex(vc, pose, light, overlay, x0, y1, 0f, v1);
        vertex(vc, pose, light, overlay, x1, y1, 1f, v1);
        vertex(vc, pose, light, overlay, x1, y0, 1f, v0);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, int light, int overlay,
                               float x, float y, float u, float v) {
        vc.addVertex(pose, x, y, FACE_Z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(overlay)
                .setLight(light).setNormal(pose, 0f, 0f, -1f);
    }
}
