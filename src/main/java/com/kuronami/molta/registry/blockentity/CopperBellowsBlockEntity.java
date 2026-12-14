package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.machine.IMoltaMachine;
import com.kuronami.molta.machine.MachineFootprint;
import com.kuronami.molta.registry.ModBlockEntities;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.CopperBellowsBlock;
import com.kuronami.molta.registry.block.MachinePartBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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
 * Bellows block entity: works (plays its work animation) while the machine
 * in its front cell is active.
 */
public class CopperBellowsBlockEntity extends BlockEntity implements GeoBlockEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private boolean working;
    private int puffCounter;

    public CopperBellowsBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COPPER_BELLOWS.get(), pos, state);
    }

    public boolean isWorking() {
        return working;
    }

    public void serverTick() {
        if (level == null || !(level instanceof ServerLevel)) {
            return;
        }
        boolean now = computeWorking();
        if (now != working) {
            working = now;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        if (working) {
            puffCounter++;
            if (puffCounter >= 36) {
                puffCounter = 0;
                float pitch = 0.95F + level.random.nextFloat() * 0.10F;
                level.playSound(null, worldPosition, ModSounds.BELLOWS_PUFF.get(), SoundSource.BLOCKS, 0.35F, pitch);
            }
        } else {
            puffCounter = 0;
        }
    }

    /** Recomputes the work state immediately (hammer rotation). */
    public void refreshTarget() {
        if (level == null || level.isClientSide()) {
            return;
        }
        boolean now = computeWorking();
        if (now != working) {
            working = now;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private boolean computeWorking() {
        Direction facing = getBlockState().getValue(CopperBellowsBlock.FACING);
        BlockPos targetPos = worldPosition.relative(facing);
        BlockEntity target = level.getBlockEntity(targetPos);
        if (target == null && level.getBlockState(targetPos).getBlock() instanceof MachinePartBlock) {
            BlockPos masterPos = MachineFootprint.masterPos(targetPos, level.getBlockState(targetPos));
            if (level.isLoaded(masterPos)) {
                target = level.getBlockEntity(masterPos);
            }
        }
        return target instanceof IMoltaMachine machine && machine.isActive();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<CopperBellowsBlockEntity> controller =
                new AnimationController<>(this, "bellows", 3, this::handleAnimation);
        controller.setSoundKeyframeHandler(new AutoPlayingSoundKeyframeHandler<>());
        controllers.add(controller);
    }

    private PlayState handleAnimation(AnimationState<CopperBellowsBlockEntity> state) {
        String anim = working ? "animation.copper_bellows.work" : "animation.copper_bellows.idle";
        return state.setAndContinue(RawAnimation.begin().thenLoop(anim));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putBoolean("Working", working);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        working = tag.getBoolean("Working");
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
