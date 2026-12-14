package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.block.GaugeDialBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.keyframe.event.builtin.AutoPlayingSoundKeyframeHandler;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;

/**
 * Gauge dial block entity: reads the fill ratio of the block behind itself
 * (an {@link IMoltaMachine} fill or the fullest fluid tank) and exposes it
 * as a comparator signal 0..15 plus the needle angle for the renderer.
 */
public class GaugeDialBlockEntity extends BlockEntity implements GeoBlockEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private float fillRatio;
    private int analogSignal;

    public GaugeDialBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GAUGE_DIAL.get(), pos, state);
    }

    public float getFillRatio() {
        return fillRatio;
    }

    public int getAnalogSignal() {
        return analogSignal;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel)) {
            return;
        }
        refresh();
    }

    /** Recomputes fill and signal immediately (hammer rotation). */
    public void refresh() {
        if (level == null || level.isClientSide()) {
            return;
        }
        float now = computeFill();
        int signal = clampSignal((int) Math.round(now * 15.0));
        if (Math.abs(now - fillRatio) > 0.001F || signal != analogSignal) {
            fillRatio = now;
            analogSignal = signal;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    private float computeFill() {
        Direction facing = getBlockState().getValue(GaugeDialBlock.FACING);
        BlockPos behindPos = worldPosition.relative(facing.getOpposite());
        if (!level.isLoaded(behindPos)) {
            return 0.0F;
        }
        if (level instanceof ServerLevel serverLevel) {
            SteamSegment segment = SteamNetworkManager.get(serverLevel)
                    .segmentAtOrAdjacent(serverLevel, behindPos);
            if (segment != null && segment.amountMb() > 0) {
                return clamp01((float) (segment.pressureBar() / 12.0));
            }
        }
        BlockEntity behind = level.getBlockEntity(behindPos);
        if (behind == null && level.getBlockState(behindPos).getBlock() instanceof MachinePartBlock) {
            BlockPos masterPos = MachineFootprint.masterPos(behindPos, level.getBlockState(behindPos));
            if (level.isLoaded(masterPos)) {
                behind = level.getBlockEntity(masterPos);
            }
        }
        if (behind instanceof IMoltaMachine machine) {
            return clamp01(machine.fillRatio());
        }
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, behindPos, facing);
        if (handler != null && handler.getTanks() > 0) {
            float max = 0.0F;
            for (int i = 0; i < handler.getTanks(); i++) {
                int capacity = handler.getTankCapacity(i);
                if (capacity > 0) {
                    max = Math.max(max, (float) handler.getFluidInTank(i).getAmount() / (float) capacity);
                }
            }
            return clamp01(max);
        }
        return 0.0F;
    }

    static float clamp01(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    static int clampSignal(int v) {
        return Math.max(0, Math.min(15, v));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<GaugeDialBlockEntity> controller =
                new AnimationController<>(this, "gauge", 0, this::handleAnimation);
        controller.setSoundKeyframeHandler(new AutoPlayingSoundKeyframeHandler<>());
        controllers.add(controller);
    }

    private PlayState handleAnimation(AnimationState<GaugeDialBlockEntity> state) {
        return state.setAndContinue(RawAnimation.begin().thenLoop("animation.gauge_dial.idle"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putFloat("Fill", fillRatio);
        tag.putInt("Signal", analogSignal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        fillRatio = tag.getFloat("Fill");
        analogSignal = tag.getInt("Signal");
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
