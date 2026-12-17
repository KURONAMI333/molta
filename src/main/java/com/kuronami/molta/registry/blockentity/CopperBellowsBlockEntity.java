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
import com.kuronami.molta.machine.MachineVisualState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import software.bernie.geckolib.animation.keyframe.event.SoundKeyframeEvent;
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

    private long lastSoundTick = Long.MIN_VALUE;

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<CopperBellowsBlockEntity> controller =
                new AnimationController<>(this, "bellows", 3, this::handleAnimation);
        controller.setSoundKeyframeHandler(this::handleSoundKeyframe);
        controllers.add(controller);
    }

    private void handleSoundKeyframe(SoundKeyframeEvent<CopperBellowsBlockEntity> event) {
        if (level == null || !level.isClientSide) {
            return;
        }
        long now = level.getGameTime();
        if (now - lastSoundTick < 35L) {
            return;
        }
        String effect = event.getKeyframeData().getSound();
        ResourceLocation id = effect == null ? null : ResourceLocation.tryParse(effect);
        SoundEvent sound = id == null ? null : BuiltInRegistries.SOUND_EVENT.get(id);
        if (sound == null) {
            return;
        }
        lastSoundTick = now;
        float volume = 0.14F * MachineVisualState.factoryMixGain();
        float pitch = 0.95F + level.getRandom().nextFloat() * 0.10F;
        level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                sound, SoundSource.BLOCKS, volume, pitch, false);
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
