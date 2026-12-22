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
 * Minimal Fabric client mixin #2: applies damped camera trauma offsets (pitch,
 * yaw, roll) at the end of {@link Camera#setup} matching NeoForge's
 * {@code ViewportEvent.ComputeCameraAngles}.
 */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {

    @Shadow
    @Final
    private static Vector3f FORWARDS;
    @Shadow
    @Final
    private static Vector3f UP;
    @Shadow
    @Final
    private static Vector3f LEFT;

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
                (float) Math.PI - this.yRot * ((float) Math.PI / 180.0F),
                -this.xRot * ((float) Math.PI / 180.0F),
                -adjusted.roll() * ((float) Math.PI / 180.0F));
        FORWARDS.rotate(this.rotation, this.forwards);
        UP.rotate(this.rotation, this.up);
        LEFT.rotate(this.rotation, this.left);
    }
}
