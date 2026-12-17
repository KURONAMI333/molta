package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.sound.MoltaSoundCues;
import com.kuronami.molta.logic.SteamPressureLogic;
import com.kuronami.molta.logic.WhistleLogic;
import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.network.steam.SteamNetworkManager;
import com.kuronami.molta.network.steam.SteamSegment;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModFluids;
import com.kuronami.molta.registry.ModParticles;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.MachinePartBlock;
import com.kuronami.molta.registry.block.SteamWhistleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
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
 * Steam whistle block entity: watches the machine behind it (back side, or
 * below when the back cell is air) and blasts {@code whistle_blast} with
 * steam particles when the WhistleLogic condition fires and the 40-tick
 * cooldown has elapsed. No chat output of any kind.
 */
public class SteamWhistleBlockEntity extends BlockEntity implements GeoBlockEntity, IMoltaMachine {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private WhistleLogic.Mode mode = WhistleLogic.Mode.FULL;
    private int semitone;
    private int cooldownTicks;
    private int blastCount;
    private boolean prevTargetActive;
    private int lastTargetPct;

    public SteamWhistleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_WHISTLE.get(), pos, state);
    }

    public WhistleLogic.Mode getMode() {
        return mode;
    }

    public int getSemitone() {
        return semitone;
    }

    public int getCooldownTicks() {
        return cooldownTicks;
    }

    public int getBlastCount() {
        return blastCount;
    }

    public int getTargetPct() {
        return lastTargetPct;
    }

    /** Cycles the monitor mode (hammer). */
    public WhistleLogic.Mode cycleMode() {
        mode = WhistleLogic.nextMode(mode);
        setChanged();
        return mode;
    }

    /** Cycles the semitone (shift+hammer) and plays a preview blast. */
    public int cycleSemitone() {
        semitone = WhistleLogic.nextSemitone(semitone);
        setChanged();
        if (level != null && !level.isClientSide()) {
            playBlastSound();
        }
        return semitone;
    }

    public void setMode(WhistleLogic.Mode mode) {
        this.mode = mode;
        setChanged();
    }

    public void setSemitone(int semitone) {
        this.semitone = Math.max(0, Math.min(WhistleLogic.SEMITONE_COUNT - 1, semitone));
        setChanged();
    }

    @Override
    public boolean isActive() {
        return cooldownTicks > 0;
    }

    @Override
    public float fillRatio() {
        return Math.max(0.0F, Math.min(1.0F, lastTargetPct / 100.0F));
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel)) {
            return;
        }
        if (cooldownTicks > 0) {
            cooldownTicks--;
        }
        int pct = computeTargetPct();
        lastTargetPct = pct;
        boolean complete = computeCompleteEdge();
        boolean redstone = level.hasNeighborSignal(worldPosition)
                || level.hasNeighborSignal(resolveTargetPos());
        if (cooldownTicks <= 0 && computeTargetBar() >= 8.5) {
            fireBlast();
        } else if (WhistleLogic.shouldBlast(mode, pct, complete, redstone, cooldownTicks)) {
            fireBlast();
        }
    }

    private void fireBlast() {
        playBlastSound();
        if (level instanceof ServerLevel server) {
            server.sendParticles(ModParticles.STEAM_JET.get(),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5,
                    12, 0.15, 0.25, 0.15, 0.05);
        }
        cooldownTicks = WhistleLogic.COOLDOWN_TICKS;
        blastCount++;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void playBlastSound() {
        if (level != null) {
            MoltaSoundCues.playWhistleBlast(level, worldPosition, SoundSource.BLOCKS, 0.65F,
                    WhistleLogic.semitoneToPitch(semitone));
        }
    }

    /** Back cell, falling back to the cell below when the back cell is air. */
    public BlockPos resolveTargetPos() {
        Direction facing = getBlockState().getValue(SteamWhistleBlock.FACING);
        BlockPos back = worldPosition.relative(facing.getOpposite());
        if (level != null && level.isLoaded(back) && !level.getBlockState(back).isAir()) {
            return back;
        }
        return worldPosition.below();
    }

    @Nullable
    private BlockEntity resolveTargetBlockEntity() {
        if (level == null) {
            return null;
        }
        BlockPos targetPos = resolveTargetPos();
        if (!level.isLoaded(targetPos)) {
            return null;
        }
        BlockEntity target = level.getBlockEntity(targetPos);
        if (target == null && level.getBlockState(targetPos).getBlock() instanceof MachinePartBlock) {
            BlockPos masterPos = MachineFootprint.masterPos(targetPos, level.getBlockState(targetPos));
            if (level.isLoaded(masterPos)) {
                target = level.getBlockEntity(masterPos);
            }
        }
        return target;
    }

    private int computeTargetPct() {
        BlockEntity target = resolveTargetBlockEntity();
        if (target instanceof IMoltaMachine machine) {
            return Math.round(Math.max(0.0F, Math.min(1.0F, machine.fillRatio())) * 100.0F);
        }
        if (level == null) {
            return 0;
        }
        BlockPos targetPos = resolveTargetPos();
        if (!level.isLoaded(targetPos)) {
            return 0;
        }
        Direction facing = getBlockState().getValue(SteamWhistleBlock.FACING);
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, facing);
        if (handler != null && handler.getTanks() > 0) {
            float max = 0.0F;
            for (int i = 0; i < handler.getTanks(); i++) {
                int capacity = handler.getTankCapacity(i);
                if (capacity > 0) {
                    max = Math.max(max, (float) handler.getFluidInTank(i).getAmount() / (float) capacity);
                }
            }
            return Math.round(Math.max(0.0F, Math.min(1.0F, max)) * 100.0F);
        }
        return 0;
    }

    /** Steam pressure in BAR behind the whistle (safety alarm threshold). */
    public double getTargetPressureBar() {
        return computeTargetBar();
    }

    private double computeTargetBar() {
        if (level instanceof ServerLevel serverLevel) {
            SteamSegment segment = SteamNetworkManager.get(serverLevel)
                    .segmentAtOrAdjacent(serverLevel, resolveTargetPos());
            if (segment != null) {
                return segment.pressureBar();
            }
        }
        BlockEntity target = resolveTargetBlockEntity();
        if (target instanceof AbstractSteamProcessingBlockEntity machine) {
            return machine.currentPressureBar();
        }
        if (target instanceof PressureRegulatorBlockEntity regulator) {
            return regulator.getCurrentBar();
        }
        if (level == null) {
            return 0.0;
        }
        BlockPos targetPos = resolveTargetPos();
        if (!level.isLoaded(targetPos)) {
            return 0.0;
        }
        Direction facing = getBlockState().getValue(SteamWhistleBlock.FACING);
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, facing);
        if (handler == null) {
            return 0.0;
        }
        double best = 0.0;
        for (int i = 0; i < handler.getTanks(); i++) {
            int capacity = handler.getTankCapacity(i);
            if (capacity <= 0) {
                continue;
            }
            FluidStack fluid = handler.getFluidInTank(i);
            boolean superheated = !fluid.isEmpty()
                    && fluid.getFluid() == ModFluids.SUPERHEATED_STEAM.get();
            best = Math.max(best, SteamPressureLogic.computeBar(fluid.getAmount(), capacity,
                    superheated, 0, 0.0));
        }
        return best;
    }

    private boolean computeCompleteEdge() {
        BlockEntity target = resolveTargetBlockEntity();
        boolean nowActive = target instanceof IMoltaMachine machine && machine.isActive();
        boolean edge = prevTargetActive && !nowActive;
        prevTargetActive = nowActive;
        return edge;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SteamWhistleBlockEntity> controller =
                new AnimationController<>(this, "controller", 0, this::handleAnimation);
        controller.setSoundKeyframeHandler(new AutoPlayingSoundKeyframeHandler<>());
        controllers.add(controller);
    }

    private PlayState handleAnimation(AnimationState<SteamWhistleBlockEntity> state) {
        return state.setAndContinue(RawAnimation.begin()
                .thenLoop("animation.steam_whistle.idle"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putString("Mode", mode.name());
        tag.putInt("Semitone", semitone);
        tag.putInt("Cooldown", cooldownTicks);
        tag.putInt("BlastCount", blastCount);
        tag.putInt("TargetPct", lastTargetPct);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        try {
            mode = WhistleLogic.Mode.valueOf(tag.getString("Mode"));
        } catch (IllegalArgumentException | NullPointerException ignored) {
            mode = WhistleLogic.Mode.FULL;
        }
        semitone = Math.max(0, Math.min(WhistleLogic.SEMITONE_COUNT - 1, tag.getInt("Semitone")));
        cooldownTicks = tag.getInt("Cooldown");
        blastCount = tag.getInt("BlastCount");
        lastTargetPct = tag.getInt("TargetPct");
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
}
