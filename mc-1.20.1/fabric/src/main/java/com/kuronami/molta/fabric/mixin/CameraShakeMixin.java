package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.client.MoltaCameraShakeClient;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minimal Fabric client mixin: applies damped camera trauma offsets (pitch,
 * yaw, roll) at the end of {@link Camera#setup} matching Forge's
 * {@code ViewportEvent.ComputeCameraAngles}.
 */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {

    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    @Final
    private Quaternionf rotation;
    @Shadow
    @Final
    private Vector3f forwards;
    @Shadow
    @Final
    private Vector3f up;
    @Shadow
    @Final
    private Vector3f left;

    @Inject(method = "setup", at = @At("TAIL"))
    private void molta$applyCameraShake(BlockGetter level, Entity entity, boolean detached,
            boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        MoltaCameraShakeClient.CameraAngles adjusted = MoltaCameraShakeClient.computeCameraAngles(
                partialTick, this.xRot, this.yRot, 0.0F);
        if (adjusted == null) {
            return;
        }
        this.xRot = adjusted.pitch();
        this.yRot = adjusted.yaw();
        this.rotation.rotationYXZ(
                -this.yRot * ((float) Math.PI / 180.0F),
                this.xRot * ((float) Math.PI / 180.0F),
                adjusted.roll() * ((float) Math.PI / 180.0F));
        this.forwards.set(0.0F, 0.0F, 1.0F).rotate(this.rotation);
        this.up.set(0.0F, 1.0F, 0.0F).rotate(this.rotation);
        this.left.set(1.0F, 0.0F, 0.0F).rotate(this.rotation);
    }
}
