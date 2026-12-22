package com.kuronami.molta.registry.blockentity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import com.kuronami.molta.machine.HammerPickupHelper;
import com.kuronami.molta.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Placeholder cell substituted for a bronze casing / lead block shell cell
 * while the high-pressure boiler is formed. Records the original block and
 * the offset back to the controller cell so the shell can be restored
 * exactly when formation breaks.
 */
public class HpBoilerPartBlockEntity extends BlockEntity {
    /**
     * Survival-drop verdict recorded by the block's {@code playerWillDestroy} per cell:
     * creative breaks (and wrong-tool survival breaks of cells whose original block
     * requires the correct tool) must not spawn a drop on removal. Cells removed without
     * a player (explosions, /setblock, gametests) have no entry and drop by default.
     */
    private static final Map<BlockPos, Boolean> PENDING_DROP_ALLOWED = new ConcurrentHashMap<>();

    private int controllerDx;
    private int controllerDy;
    private int controllerDz;
    private Identifier originalBlockId = Identifier.fromNamespaceAndPath("molta", "bronze_casing");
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

    public Identifier getOriginalBlockId() {
        return originalBlockId;
    }

    @Nullable
    public Block originalBlock() {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(originalBlockId)
                .map(holder -> holder.value()).orElse(null);
    }

    public void setOriginal(int dx, int dy, int dz, Identifier originalBlockId) {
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

    public static void putPendingDrop(BlockPos pos, boolean allowed) {
        PENDING_DROP_ALLOWED.put(pos, allowed);
    }

    public static void discardPendingDrop(BlockPos pos) {
        PENDING_DROP_ALLOWED.remove(pos);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        Boolean dropAllowed = PENDING_DROP_ALLOWED.remove(pos);
        if (level == null || restoring) {
            return;
        }
        Block original = originalBlock();
        // Restore every surviving cell first; this cell is already gone
        // (air or a replacement), so disassemble() skips it.
        BlockPos controllerPos = controllerPos();
        if (level.isLoaded(controllerPos)
                && level.getBlockEntity(controllerPos) instanceof HighPressureBoilerBlockEntity boiler) {
            boiler.disassembleSkipping(pos);
        }
        boolean allowed = (dropAllowed == null || dropAllowed)
                && !HammerPickupHelper.isSuppressingDrop(pos);
        if (allowed && original != null && level.getBlockState(pos).is(Blocks.AIR)) {
            ItemStack drop = new ItemStack(original.asItem());
            if (!drop.isEmpty()) {
                ItemEntity entity = new ItemEntity(level,
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
                entity.setDefaultPickUpDelay();
                level.addFreshEntity(entity);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("ControllerDx", controllerDx);
        output.putInt("ControllerDy", controllerDy);
        output.putInt("ControllerDz", controllerDz);
        output.putString("OriginalBlock", originalBlockId.toString());
        output.putBoolean("Restoring", restoring);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        controllerDx = input.getIntOr("ControllerDx", 0);
        controllerDy = input.getIntOr("ControllerDy", 0);
        controllerDz = input.getIntOr("ControllerDz", 0);
        input.getString("OriginalBlock").ifPresent(value -> {
            Identifier parsed = Identifier.tryParse(value);
            if (parsed != null) {
                originalBlockId = parsed;
            }
        });
        restoring = input.getBooleanOr("Restoring", false);
    }
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        CompoundTag tag = MoltaUpdateTags.saveCustomOnly(this, provider);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
