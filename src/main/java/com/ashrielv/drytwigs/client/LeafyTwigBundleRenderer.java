package com.ashrielv.drytwigs.client;

import com.ashrielv.drytwigs.block.LeafyTwigBundleBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws the chosen leaves block as a skin over the twig bundle: the leaf model squashed to the bundle's
 * half height and a hair larger, so its see-through leaf texture lies over the sticks. Tinted per biome.
 */
public class LeafyTwigBundleRenderer implements BlockEntityRenderer<LeafyTwigBundleBlockEntity> {
    private final BlockRenderDispatcher blocks;

    public LeafyTwigBundleRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(LeafyTwigBundleBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState leaves = be.getLeavesState();
        BakedModel model = blocks.getBlockModel(leaves);
        int color = Minecraft.getInstance().getBlockColors().getColor(leaves, be.getLevel(), be.getBlockPos(), 0);
        float r = color == -1 ? 1F : ((color >> 16) & 0xFF) / 255F;
        float g = color == -1 ? 1F : ((color >> 8) & 0xFF) / 255F;
        float b = color == -1 ? 1F : (color & 0xFF) / 255F;
        pose.pushPose();
        pose.translate(-0.002, -0.001, -0.002);
        pose.scale(1.004F, 0.506F, 1.004F);
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), leaves, model,
                r, g, b, light, overlay, ModelData.EMPTY, RenderType.cutoutMipped());
        pose.popPose();
    }
}
