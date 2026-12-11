package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import javax.annotation.Nullable;

/**
 * Camo piston panel block entity: stores the mimicked block id (NBT
 * {@code mimicState}) and exposes it to the client as {@link #MIMIC_STATE}
 * model data. Copying is restricted to safe static solids: blocks with a
 * block entity (or any custom ModelData dependency), the panel itself, and
 * non-solid-render blocks are rejected.
 */
public class CamoPistonPanelBlockEntity extends BlockEntity {
    public static final ModelProperty<Block> MIMIC_STATE = new ModelProperty<>();

    @Nullable
    private Block mimic;

    public CamoPistonPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAMO_PISTON_PANEL.get(), pos, state);
    }

    @Nullable
    public Block getMimic() {
        return mimic;
    }

    /** True when {@code candidate} may safely be mimicked by this panel. */
    public boolean isCopyable(Block candidate) {
        if (candidate == null || candidate == ModBlocks.CAMO_PISTON_PANEL.get()) {
            return false;
        }
        BlockState state = candidate.defaultBlockState();
        if (state.hasBlockEntity()) {
            return false;
        }
        if (candidate instanceof EntityBlock) {
            return false;
        }
        if (state.getRenderShape() != RenderShape.MODEL) {
            return false;
        }
        if (level != null && !state.isSolidRender(level, worldPosition)) {
            return false;
        }
        return true;
    }

    /** Attempts to mimic {@code candidate}; returns true when accepted. */
    public boolean tryCopy(Block candidate) {
        if (!isCopyable(candidate)) {
            return false;
        }
        this.mimic = candidate;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        return true;
    }

    /** Clears the mimicked block. */
    public void clearMimic() {
        this.mimic = null;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public ModelData getModelData() {
        if (mimic == null) {
            return ModelData.EMPTY;
        }
        return ModelData.builder().with(MIMIC_STATE, mimic).build();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (mimic != null) {
            tag.putString("mimicState", BuiltInRegistries.BLOCK.getKey(mimic).toString());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        mimic = null;
        if (tag.contains("mimicState")) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("mimicState"));
            if (id != null) {
                Block block = BuiltInRegistries.BLOCK.get(id);
                if (block != null) {
                    mimic = block;
                }
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener>
            getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** Static validation used by tests and interaction code. */
    public static boolean isCopyableBlock(Block candidate, net.minecraft.world.level.Level level,
            BlockPos pos) {
        if (candidate == null || candidate == ModBlocks.CAMO_PISTON_PANEL.get()) {
            return false;
        }
        BlockState state = candidate.defaultBlockState();
        if (state.hasBlockEntity() || candidate instanceof EntityBlock) {
            return false;
        }
        if (state.getRenderShape() != RenderShape.MODEL) {
            return false;
        }
        return level == null || state.isSolidRender(level, pos);
    }
}
