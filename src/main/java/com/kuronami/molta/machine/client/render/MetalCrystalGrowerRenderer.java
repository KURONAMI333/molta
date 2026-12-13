package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.neoforge.MachineClientNeoForge;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.block.MetalCrystalGrowerBlock;
import com.kuronami.molta.client.MachineFluidRenderer;
import com.kuronami.molta.client.MachineItemRenderer;
import com.kuronami.molta.registry.blockentity.MetalCrystalGrowerBlockEntity;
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
 * Metal crystal grower renderer: GeckoLib model, pipe sockets, and the steam
 * machine loop while active.
 */
public class MetalCrystalGrowerRenderer extends GeoBlockRenderer<MetalCrystalGrowerBlockEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "geo/metal_crystal_grower.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "textures/block/metal_crystal_grower.png");
    private static final ResourceLocation ANIM =
            ResourceLocation.fromNamespaceAndPath(Molta.MODID, "animations/metal_crystal_grower.animation.json");
    private static final MachinePipeDetector DETECTOR = new MoltaPipeDetector();

    private static final GeoModel<MetalCrystalGrowerBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public ResourceLocation getModelResource(MetalCrystalGrowerBlockEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(MetalCrystalGrowerBlockEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(MetalCrystalGrowerBlockEntity animatable) {
            return ANIM;
        }
    };

    public MetalCrystalGrowerRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(GEO_MODEL);
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(MetalCrystalGrowerBlockEntity animatable, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        Direction facing = animatable.getBlockState().getValue(MetalCrystalGrowerBlock.FACING);
        MachineFluidRenderer.renderFluidBoxRotated(poseStack, bufferSource,
                animatable.getMoltenMetalTank().getFluidInTank(0), MetalCrystalGrowerBlockEntity.TANK_CAPACITY_MB,
                4.5F / 16.0F, 11.0F / 16.0F, 13.8F / 16.0F, 4.5F / 16.0F, 11.5F / 16.0F, 11.5F / 16.0F, packedLight,
                facing);
        float timeTicks = animatable.getLevel() != null
                ? animatable.getLevel().getGameTime() + partialTick : partialTick;
        MachineItemRenderer.renderFloatingWorkpiece(poseStack, bufferSource,
                animatable.getInventory().getStackInSlot(0), animatable.getLevel(),
                8.0F / 16.0F, 14.6F / 16.0F, 5.0F / 16.0F, 0.38F, timeTicks,
                facing, packedLight, packedOverlay);
        renderSockets(animatable, poseStack, bufferSource);
        updateLoopSound(animatable);
    }

    private void renderSockets(MetalCrystalGrowerBlockEntity animatable, PoseStack poseStack,
            MultiBufferSource bufferSource) {
        Direction facing = animatable.getBlockState().getValue(MetalCrystalGrowerBlock.FACING);
        poseStack.pushPose();
        MachineSocketRenderer.render(MachineClientNeoForge.socketStore(), DETECTOR, "metal_crystal_grower",
                animatable.getBlockPos(), facing, animatable.getLevel(), poseStack, bufferSource);
        poseStack.popPose();
    }

    private void updateLoopSound(MetalCrystalGrowerBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), animatable.getBellowsCount()),
                new MachineLoopSounds.LoopSpec(ModSounds.ALEMBIC_BUBBLE_LOOP.get(), 0.30F), null);
    }

    @Override
    public AABB getRenderBoundingBox(MetalCrystalGrowerBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        Direction facing = be.getBlockState().getValue(MetalCrystalGrowerBlock.FACING);
        int minX = pos.getX();
        int minY = pos.getY();
        int minZ = pos.getZ();
        int maxX = pos.getX();
        int maxY = pos.getY();
        int maxZ = pos.getZ();
        for (Vec3i offset : MetalCrystalGrowerBlock.FOOTPRINT.worldOffsets(facing)) {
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
