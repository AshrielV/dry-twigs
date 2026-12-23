package com.ashrielv.drytwigs.client;

import com.ashrielv.drytwigs.DryTwigs;
import com.ashrielv.drytwigs.entity.ThornShardEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Two crossed 2D quads along the flight direction, like a tiny arrow. */
public class ThornShardRenderer extends EntityRenderer<ThornShardEntity> {
    private static final ResourceLocation TEXTURE = DryTwigs.id("textures/entity/thorn_shard.png");
    private static final float LENGTH = 0.3F;
    private static final float WIDTH = 0.15F;

    public ThornShardRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0;
    }

    @Override
    public void render(ThornShardEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        // Tip of the texture (u = 1) points along +x, which the rotations turn into the direction of flight.
        for (int i = 0; i < 2; i++) {
            pose.mulPose(Axis.XP.rotationDegrees(90.0F));
            PoseStack.Pose p = pose.last();
            vertex(vc, p, -LENGTH / 2, -WIDTH / 2, 0, 1, light);
            vertex(vc, p, LENGTH / 2, -WIDTH / 2, 1, 1, light);
            vertex(vc, p, LENGTH / 2, WIDTH / 2, 1, 0, light);
            vertex(vc, p, -LENGTH / 2, WIDTH / 2, 0, 0, light);
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
        vc.addVertex(pose, x, y, 0).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(ThornShardEntity entity) {
        return TEXTURE;
    }
}
