package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.neoforge.MachineClientNeoForge;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.SteamDynamoBlock;
import com.kuronami.molta.registry.blockentity.SteamDynamoBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Steam dynamo renderer: the model is centred on the 2-wide footprint, so it
 * is translated by half a block to the right around the GeckoLib render;
 * pipe sockets render outside that pose. Uses AutoGlowingGeoLayer for coil accents.
 */
public class SteamDynamoRenderer extends GeoBlockRenderer<SteamDynamoBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/steam_dynamo.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_dynamo.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/steam_dynamo.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<SteamDynamoBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(SteamDynamoBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SteamDynamoBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SteamDynamoBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamDynamoRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(SteamDynamoBlockEntity animatable, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        Direction facing = animatable.getBlockState().getValue(SteamDynamoBlock.FACING);
        Direction rightDir = facing.getClockWise();
        poseStack.pushPose();
        poseStack.translate(0.5 * rightDir.getStepX(), 0.0, 0.5 * rightDir.getStepZ());
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
        renderSockets(animatable, poseStack, bufferSource);
        updateLoopSound(animatable);
    }

    private void renderSockets(SteamDynamoBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(SteamDynamoBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientNeoForge.socketStore(), DETECTOR, "steam_dynamo",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    private void updateLoopSound(SteamDynamoBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.DYNAMO_HUM_LOOP.get(), 0.36F), null);
    }

    @Override
    public AABB getRenderBoundingBox(SteamDynamoBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        Direction facing = be.getBlockState().getValue(SteamDynamoBlock.FACING);
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Vec3i offset : SteamDynamoBlock.FOOTPRINT.worldOffsets(facing)) {
            minX = Math.min(minX, pos.getX() + offset.getX());
            minY = Math.min(minY, pos.getY() + offset.getY());
            minZ = Math.min(minZ, pos.getZ() + offset.getZ());
            maxX = Math.max(maxX, pos.getX() + offset.getX());
            maxY = Math.max(maxY, pos.getY() + offset.getY());
            maxZ = Math.max(maxZ, pos.getZ() + offset.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(0.5);
    }
}
