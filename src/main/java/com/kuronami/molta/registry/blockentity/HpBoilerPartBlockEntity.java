package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/**
 * Placeholder cell substituted for a bronze casing / lead block shell cell
 * while the high-pressure boiler is formed. Records the original block and
 * the offset back to the controller cell so the shell can be restored
 * exactly when formation breaks.
 */
public class HpBoilerPartBlockEntity extends BlockEntity {
    private int controllerDx;
    private int controllerDy;
    private int controllerDz;
    private ResourceLocation originalBlockId = ResourceLocation.fromNamespaceAndPath("molta", "bronze_casing");
    private boolean restoring;

    public HpBoilerPartBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HP_BOILER_PART.get(), pos, state);
    }

    public int getControllerDx() {
        return controllerDx;
    }

    public int getControllerDy() {
        return controllerDy;
    }

    public int getControllerDz() {
        return controllerDz;
    }

    /** Offset from this cell to the controller cell. */
    public BlockPos controllerPos() {
        return worldPosition.offset(controllerDx, controllerDy, controllerDz);
    }

    public ResourceLocation getOriginalBlockId() {
        return originalBlockId;
    }

    @Nullable
    public Block originalBlock() {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(originalBlockId);
    }

    public void setOriginal(int dx, int dy, int dz, ResourceLocation originalBlockId) {
        this.controllerDx = dx;
        this.controllerDy = dy;
        this.controllerDz = dz;
        this.originalBlockId = originalBlockId;
        setChanged();
    }

    public boolean isRestoring() {
        return restoring;
    }

    public void setRestoring(boolean restoring) {
        this.restoring = restoring;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("ControllerDx", controllerDx);
        tag.putInt("ControllerDy", controllerDy);
        tag.putInt("ControllerDz", controllerDz);
        tag.putString("OriginalBlock", originalBlockId.toString());
        tag.putBoolean("Restoring", restoring);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        controllerDx = tag.getInt("ControllerDx");
        controllerDy = tag.getInt("ControllerDy");
        controllerDz = tag.getInt("ControllerDz");
        if (tag.contains("OriginalBlock")) {
            ResourceLocation parsed = ResourceLocation.tryParse(tag.getString("OriginalBlock"));
            if (parsed != null) {
                originalBlockId = parsed;
            }
        }
        restoring = tag.getBoolean("Restoring");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
