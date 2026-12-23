package com.ashrielv.drytwigs.block;

import com.ashrielv.drytwigs.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Remembers which leaves a twig bundle is dressed in, so the client can draw them over it. */
public class LeafyTwigBundleBlockEntity extends BlockEntity {
    private Block leaves = Blocks.OAK_LEAVES;

    public LeafyTwigBundleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LEAFY_TWIG_BUNDLE.get(), pos, state);
    }

    public void setLeaves(Block leaves) {
        this.leaves = leaves;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The leaves as they should be drawn: persistent, so they never look like they are about to decay. */
    public BlockState getLeavesState() {
        BlockState s = leaves.defaultBlockState();
        if (s.hasProperty(LeavesBlock.PERSISTENT)) s = s.setValue(LeavesBlock.PERSISTENT, true);
        return s;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("leaves", BuiltInRegistries.BLOCK.getKey(leaves).toString());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("leaves"));
        Block b = id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        leaves = b == null || b == Blocks.AIR ? Blocks.OAK_LEAVES : b;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
