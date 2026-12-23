package com.ashrielv.drytwigs.client;

import com.ashrielv.drytwigs.block.LeafyTwigBundleBlockEntity;
import com.ashrielv.drytwigs.block.TwigBundleBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws the chosen leaves as a skin over the twig bundle: a box a hair larger than the half-height bundle,
 * using each face's own leaf sprite. The top shows the whole texture; the sides show only its bottom half,
 * cut like a slab's, not squashed. Tinted per biome. Only drawn while the bundle is intact and leafy.
 */
public class LeafyTwigBundleRenderer implements BlockEntityRenderer<LeafyTwigBundleBlockEntity> {
    private static final float E = 0.002F;      // overhang, so the leaves sit just outside the sticks
    private static final float TOP = 0.5F + E;
    private final BlockRenderDispatcher blocks;
    private final RandomSource random = RandomSource.create();

    public LeafyTwigBundleRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(LeafyTwigBundleBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        // The client keeps its copy of the block entity after a collapse (the server never tells it to drop it),
        // so go by the live block state rather than the block entity's existence.
        if (be.getLevel() == null) return;
        BlockState here = be.getLevel().getBlockState(be.getBlockPos());
        if (!(here.getBlock() instanceof TwigBundleBlock) || !here.getValue(TwigBundleBlock.LEAFY) || here.getValue(TwigBundleBlock.CRUNCHED)) {
            return;
        }

        BlockState leaves = be.getLeavesState();
        BakedModel model = blocks.getBlockModel(leaves);
        int color = Minecraft.getInstance().getBlockColors().getColor(leaves, be.getLevel(), be.getBlockPos(), 0);
        VertexConsumer vc = buffers.getBuffer(Sheets.cutoutBlockSheet());
        PoseStack.Pose p = pose.last();

        for (Direction dir : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            random.setSeed(42L);
            List<BakedQuad> quads = model.getQuads(leaves, dir, random, ModelData.EMPTY, RenderType.cutoutMipped());
            TextureAtlasSprite sprite = quads.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : quads.get(0).getSprite();
            boolean tinted = !quads.isEmpty() && quads.get(0).isTinted();
            int rgb = tinted && color != -1 ? color : 0xFFFFFF;
            face(vc, p, dir, sprite, rgb, light, overlay);
        }
    }

    private static void face(VertexConsumer vc, PoseStack.Pose p, Direction dir, TextureAtlasSprite s, int rgb, int light, int overlay) {
        float u0 = s.getU(0), u1 = s.getU(1);
        float lo = -E, hi = 1 + E;
        if (dir == Direction.UP) {
            float v0 = s.getV(0), v1 = s.getV(1);
            vertex(vc, p, lo, TOP, lo, u0, v0, rgb, light, overlay, dir);
            vertex(vc, p, lo, TOP, hi, u0, v1, rgb, light, overlay, dir);
            vertex(vc, p, hi, TOP, hi, u1, v1, rgb, light, overlay, dir);
            vertex(vc, p, hi, TOP, lo, u1, v0, rgb, light, overlay, dir);
            return;
        }
        // Sides: the lower half of the texture (v 0.5 -> 1), mapped onto the lower half of the block.
        float vTop = s.getV(0.5F), vBot = s.getV(1);
        float y0 = 0, y1 = TOP;
        switch (dir) {
            case NORTH -> { // z = lo, seen from -z: left is +x
                vertex(vc, p, hi, y1, lo, u0, vTop, rgb, light, overlay, dir);
                vertex(vc, p, hi, y0, lo, u0, vBot, rgb, light, overlay, dir);
                vertex(vc, p, lo, y0, lo, u1, vBot, rgb, light, overlay, dir);
                vertex(vc, p, lo, y1, lo, u1, vTop, rgb, light, overlay, dir);
            }
            case SOUTH -> { // z = hi, seen from +z: left is -x
                vertex(vc, p, lo, y1, hi, u0, vTop, rgb, light, overlay, dir);
                vertex(vc, p, lo, y0, hi, u0, vBot, rgb, light, overlay, dir);
                vertex(vc, p, hi, y0, hi, u1, vBot, rgb, light, overlay, dir);
                vertex(vc, p, hi, y1, hi, u1, vTop, rgb, light, overlay, dir);
            }
            case WEST -> { // x = lo, seen from -x: left is -z
                vertex(vc, p, lo, y1, lo, u0, vTop, rgb, light, overlay, dir);
                vertex(vc, p, lo, y0, lo, u0, vBot, rgb, light, overlay, dir);
                vertex(vc, p, lo, y0, hi, u1, vBot, rgb, light, overlay, dir);
                vertex(vc, p, lo, y1, hi, u1, vTop, rgb, light, overlay, dir);
            }
            case EAST -> { // x = hi, seen from +x: left is +z
                vertex(vc, p, hi, y1, hi, u0, vTop, rgb, light, overlay, dir);
                vertex(vc, p, hi, y0, hi, u0, vBot, rgb, light, overlay, dir);
                vertex(vc, p, hi, y0, lo, u1, vBot, rgb, light, overlay, dir);
                vertex(vc, p, hi, y1, lo, u1, vTop, rgb, light, overlay, dir);
            }
            default -> {}
        }
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v,
                               int rgb, int light, int overlay, Direction n) {
        vc.addVertex(p, x, y, z)
                .setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(p, n.getStepX(), n.getStepY(), n.getStepZ());
    }
}
