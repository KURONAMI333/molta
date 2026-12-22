package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.logic.HighPressureBoilerLogic;
import com.kuronami.molta.registry.block.HighPressureBoilerControllerBlock;
import com.kuronami.molta.registry.blockentity.HighPressureBoilerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoBlockRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

/**
 * High-pressure boiler monument renderer: one GeckoLib model spans the whole
 * formed 3xh x3 shell (h3/h4/h5 selected by the synced structure height)
 * while every shell cell renders invisibly. The model is centered on the
 * shell by translating in preRender BEFORE GeckoLib's own centering and
 * FACING rotation, so the internal rotateBlock pivots on the shell center
 * (no second rotation here). Light is sampled from the cell outside the
 * controller face so the monument never renders pitch black inside its own
 * light-blocking shell. The glowmask layer only shows while active.
 */
public class HighPressureBoilerMonumentRenderer
        extends AbstractMoltaBlockRenderer<HighPressureBoilerBlockEntity> {

    private static final DataTicket<BlockPos> ORIGIN_OFFSET =
            DataTickets.create("molta_monument_origin", BlockPos.class);

    private static final Identifier MODEL_H3 =
            Identifier.fromNamespaceAndPath(Molta.MODID, "high_pressure_boiler_monument_h3");
    private static final Identifier MODEL_H4 =
            Identifier.fromNamespaceAndPath(Molta.MODID, "high_pressure_boiler_monument_h4");
    private static final Identifier MODEL_H5 =
            Identifier.fromNamespaceAndPath(Molta.MODID, "high_pressure_boiler_monument_h5");
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/block/high_pressure_boiler_monument.png");
    private static final Identifier ANIM =
            Identifier.fromNamespaceAndPath(Molta.MODID, "high_pressure_boiler_monument");

    private static final GeoModel<HighPressureBoilerBlockEntity> GEO_MODEL =
            new GeoModel<>() {
                @Override
                public Identifier getModelResource(GeoRenderState renderState) {
                    int height = renderState instanceof MoltaBlockRenderState state ? state.customInt : 3;
                    return switch (height) {
                        case 4 -> MODEL_H4;
                        case 5 -> MODEL_H5;
                        default -> MODEL_H3;
                    };
                }

                @Override
                public Identifier getTextureResource(GeoRenderState renderState) {
                    return TEXTURE;
                }

                @Override
                public Identifier getAnimationResource(HighPressureBoilerBlockEntity animatable) {
                    return ANIM;
                }
            };

    /** Firebox glow only while the boiler is producing steam. */
    private static final class ActiveGlowLayer
            extends AutoGlowingGeoLayer<HighPressureBoilerBlockEntity, Void, MoltaBlockRenderState> {
        ActiveGlowLayer(GeoBlockRenderer<HighPressureBoilerBlockEntity, MoltaBlockRenderState> renderer) {
            super(renderer);
        }

        @Override
        protected RenderType getRenderType(MoltaBlockRenderState renderState) {
            return renderState.active ? super.getRenderType(renderState) : null;
        }
    }

    public HighPressureBoilerMonumentRenderer(BlockEntityRendererProvider.Context context) {
        super(context, GEO_MODEL, false, false, null);
        this.withRenderLayer(new ActiveGlowLayer(this));
    }

    @Override
    protected void extractExtra(HighPressureBoilerBlockEntity animatable, MoltaBlockRenderState state,
            float partialTick) {
        int height = animatable.getStructureHeight();
        state.customInt = height;
        state.active = animatable.isActive();
        state.addGeckolibData(ORIGIN_OFFSET,
                new BlockPos(animatable.getOriginDx(), animatable.getOriginDy(), animatable.getOriginDz()));
        int outsideLight = state.lightCoords;
        Level level = animatable.getLevel();
        if (level != null) {
            Direction facing = animatable.getBlockState().getValue(HighPressureBoilerControllerBlock.FACING);
            outsideLight = com.kuronami.molta.client.MoltaLighting.lightCoords(level, animatable.getBlockPos().relative(facing));
        }
        state.lightCoords = outsideLight;
        state.addGeckolibData(DataTickets.PACKED_LIGHT, outsideLight);
    }

    @Override
    public void preRenderPass(RenderPassInfo<MoltaBlockRenderState> info, SubmitNodeCollector collector) {
        // Move the pivot to the shell center (super adds the half-block
        // centering, so +1.0 here lands on origin + 1.5). GeckoLib's
        // blockstate rotation then rotates around the shell center.
        BlockPos offset = info.getGeckolibData(ORIGIN_OFFSET);
        if (offset != null) {
            info.poseStack().translate(offset.getX() + 1.0, offset.getY(), offset.getZ() + 1.0);
        }
        super.preRenderPass(info, collector);
    }

    @Override
    public void submit(MoltaBlockRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
            CameraRenderState camera) {
        if (state.customInt < HighPressureBoilerLogic.MIN_HEIGHT) {
            return;
        }
        super.submit(state, poseStack, collector, camera);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(HighPressureBoilerBlockEntity be) {
        int height = be.getStructureHeight();
        if (height < HighPressureBoilerLogic.MIN_HEIGHT) {
            return new AABB(be.getBlockPos()).inflate(0.5);
        }
        BlockPos origin = be.getStructureOriginPos();
        return new AABB(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + 3, origin.getY() + height, origin.getZ() + 3).inflate(0.5);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
