package com.kuronami.molta.machine.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoBlockRenderer;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Base GeckoLib 5.x {@link GeoBlockRenderer} for Molta machines on MC 26.x.
 * Bridges the extract/submit pipeline with {@link MoltaBlockRenderState} so
 * subclasses override lightweight {@code extractExtra}/{@code submitExtra} hooks.
 */
public abstract class AbstractMoltaBlockRenderer<T extends BlockEntity & GeoAnimatable>
        extends GeoBlockRenderer<T, MoltaBlockRenderState> {

    protected static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    protected final ItemModelResolver itemModelResolver;
    private final boolean halfBlockRightShift;
    @Nullable
    private final EnumProperty<Direction> facingProperty;

    protected AbstractMoltaBlockRenderer(
            BlockEntityRendererProvider.Context context,
            GeoModel<T> model,
            boolean autoGlow,
            boolean halfBlockRightShift,
            @Nullable EnumProperty<Direction> facingProperty) {
        super(context, model);
        this.itemModelResolver = context.itemModelResolver();
        this.halfBlockRightShift = halfBlockRightShift;
        this.facingProperty = facingProperty;
        if (autoGlow) {
            this.withRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    protected AbstractMoltaBlockRenderer(
            BlockEntityRendererProvider.Context context,
            String assetId,
            boolean autoGlow,
            boolean halfBlockRightShift,
            @Nullable EnumProperty<Direction> facingProperty) {
        this(context, new MoltaGeoModel<>("block", assetId), autoGlow, halfBlockRightShift, facingProperty);
    }

    @Override
    public MoltaBlockRenderState createRenderState() {
        return new MoltaBlockRenderState();
    }

    @Override
    public void extractRenderState(
            T animatable,
            MoltaBlockRenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        super.extractRenderState(animatable, state, partialTick, cameraPos, breakProgress);
        state.level = animatable.getLevel();
        if (facingProperty != null && animatable.getBlockState().hasProperty(facingProperty)) {
            state.facing = animatable.getBlockState().getValue(facingProperty);
        } else {
            state.facing = Direction.NORTH;
        }
        state.displayFluid = com.kuronami.molta.transfer.MoltaFluidStack.EMPTY;
        state.fluidCapacityMb = 0;
        state.hasWorkpiece = false;
        state.hasSecondaryWorkpiece = false;
        extractExtra(animatable, state, partialTick);
        updateLoopSound(animatable);
    }

    /** Subclasses populate fluids, item render states, or custom state flags here. */
    protected void extractExtra(T animatable, MoltaBlockRenderState state, float partialTick) {
    }

    /** Subclasses update client loop audio here during extraction. */
    protected void updateLoopSound(T animatable) {
    }

    protected void extractWorkpiece(ItemStack stack, @Nullable Level level,
            net.minecraft.client.renderer.item.ItemStackRenderState target) {
        if (stack == null || stack.isEmpty()) {
            target.clear();
            return;
        }
        itemModelResolver.updateForTopItem(target, stack, ItemDisplayContext.FIXED, level, null, 0);
    }

    @Override
    public void submit(
            MoltaBlockRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera) {
        if (halfBlockRightShift) {
            Direction rightDir = state.facing.getClockWise();
            poseStack.pushPose();
            poseStack.translate(0.5 * rightDir.getStepX(), 0.0, 0.5 * rightDir.getStepZ());
            super.submit(state, poseStack, collector, camera);
            poseStack.popPose();
        } else {
            super.submit(state, poseStack, collector, camera);
        }
        submitExtra(state, poseStack, collector, camera);
    }

    /** Subclasses submit extra fluid boxes, workpieces, or pipe sockets here. */
    protected void submitExtra(
            MoltaBlockRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera) {
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
}
