package com.ashrielv.drytwigs.client;

import com.ashrielv.drytwigs.entity.EmberEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Draws an ember exactly like a vanilla lava particle: a full-bright, camera-facing lava sprite. */
public class EmberRenderer extends EntityRenderer<EmberEntity> {
    private static final ResourceLocation LAVA = ResourceLocation.withDefaultNamespace("textures/particle/lava.png");
    private static final RenderType RENDER_TYPE = RenderType.entityCutoutNoCull(LAVA);

    public EmberRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0;
    }

    @Override
    protected int getBlockLightLevel(EmberEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public void render(EmberEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        // Same size range as LavaParticle, with a little per-ember variety and flicker.
        float base = 0.16F + (entity.getId() % 7) * 0.025F;
        float size = base * (0.9F + 0.1F * (float) Math.sin((entity.tickCount + partialTick) * 1.7F + entity.getId()));
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.scale(size, size, size);
        PoseStack.Pose last = pose.last();
        VertexConsumer vc = buffers.getBuffer(RENDER_TYPE);
        vertex(vc, last, -0.5F, -0.5F, 0, 1);
        vertex(vc, last, 0.5F, -0.5F, 1, 1);
        vertex(vc, last, 0.5F, 0.5F, 1, 0);
        vertex(vc, last, -0.5F, 0.5F, 0, 0);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float u, float v) {
        vc.addVertex(pose, x, y, 0.0F)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(EmberEntity entity) {
        return LAVA;
    }
}
