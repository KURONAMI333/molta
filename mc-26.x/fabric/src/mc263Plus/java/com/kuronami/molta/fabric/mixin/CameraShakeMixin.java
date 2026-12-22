package com.kuronami.molta.fabric.mixin;

import com.kuronami.molta.client.MoltaCameraShakeClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies damped camera trauma offsets (pitch, yaw, roll) to the extracted
 * camera render state, mirroring NeoForge's {@code ViewportEvent.ComputeCameraAngles}.
 * 26.3+ pass a {@link DeltaTracker} instead of a raw partial tick.
 */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {

    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("TAIL"))
    private void molta$applyCameraShake(CameraRenderState state, DeltaTracker delta, CallbackInfo ci) {
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        MoltaCameraShakeClient.CameraAngles adjusted = MoltaCameraShakeClient.computeCameraAngles(
                partialTick, state.xRot, state.yRot, 0.0F);
        if (adjusted == null) {
            return;
        }
        state.xRot = adjusted.pitch();
        state.yRot = adjusted.yaw();
        state.orientation.rotationYXZ(
                (float) Math.PI - state.yRot * ((float) Math.PI / 180.0F),
                -state.xRot * ((float) Math.PI / 180.0F),
                -adjusted.roll() * ((float) Math.PI / 180.0F));
        state.viewRotationMatrix.rotation(new Quaternionf(state.orientation).conjugate());
    }
}
