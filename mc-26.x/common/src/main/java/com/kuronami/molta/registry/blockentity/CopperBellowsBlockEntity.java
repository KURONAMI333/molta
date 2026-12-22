package com.kuronami.molta.registry.blockentity;

import com.kuronami.molta.sound.SoundKit;
import com.kuronami.molta.sound.MoltaSoundCues;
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
import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.state.AnimationTest;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animation.RawAnimation;
import com.kuronami.molta.machine.MachineVisualState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import com.geckolib.animation.state.KeyFrameEvent;
import com.geckolib.cache.animation.keyframeevent.SoundKeyframeData;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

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
                MoltaSoundCues.playBellowsPuff(level, worldPosition, SoundSource.BLOCKS, 0.35F, 1.0F);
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
                new AnimationController<>("bellows", 3, this::handleAnimation);
        controller.setSoundKeyframeHandler(this::handleSoundKeyframe);
        controllers.add(controller);
    }

    private void handleSoundKeyframe(KeyFrameEvent<CopperBellowsBlockEntity, SoundKeyframeData> event) {
        if (level == null || !level.isClientSide()) {
            return;
        }
        long now = level.getGameTime();
        if (now - lastSoundTick < 35L) {
            return;
        }
        String effect = event.keyframeData().getSound();
        Identifier id = effect == null ? null : Identifier.tryParse(effect);
        SoundEvent sound = id == null ? null : BuiltInRegistries.SOUND_EVENT.get(id)
                .map(holder -> holder.value()).orElse(null);
        if (sound == null) {
            return;
        }
        lastSoundTick = now;
        float volume = 0.14F * MachineVisualState.factoryMixGain();
        SoundKit.playLocal(level, worldPosition, sound, SoundSource.BLOCKS, volume, 1.0F,
                SoundKit.SPREAD_MECHANISM);
    }

    private PlayState handleAnimation(AnimationTest<CopperBellowsBlockEntity> state) {
        String anim = working ? "animation.copper_bellows.work" : "animation.copper_bellows.idle";
        return state.setAndContinue(RawAnimation.begin().thenLoop(anim));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("Working", working);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        working = input.getBooleanOr("Working", false);
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        return getUpdateTag((net.minecraft.core.HolderGetter.Provider) provider);
    }

    public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider provider) {
        return MoltaUpdateTags.saveCustomOnly(this, provider);
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
