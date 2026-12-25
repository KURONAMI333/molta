package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.machine.client.sound.MachineLoopSelection;
import com.kuronami.molta.machine.client.sound.MachineLoopSounds;
import com.kuronami.molta.registry.ModSounds;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.model.GeoModel;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;

/**
 * Steam harvester dock renderer: 1x1x1 GeckoLib model whose gate opens
 * while the bot is working, plus the quiet machine loop while active.
 */
public class SteamHarvesterDockRenderer extends AbstractMoltaBlockRenderer<SteamHarvesterDockBlockEntity> {
    private static final Identifier MODEL =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_harvester_dock");
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_harvester_dock.png");
    private static final Identifier ANIM =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_harvester_dock");

    private static final GeoModel<SteamHarvesterDockBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return MODEL;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return TEXTURE;
        }

        @Override
        public Identifier getAnimationResource(SteamHarvesterDockBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamHarvesterDockRenderer(BlockEntityRendererProvider.Context context) {
        super(context, GEO_MODEL, false, false, null);
    }

    /**
     * The placed dock always has a live HarvesterBotEntity bound to it, so the
     * model's parked {@code docked_bot} bones are hidden in the world to avoid
     * drawing a duplicate bot. Item rendering keeps them visible so the dock is
     * identifiable in inventory.
     */
    @Override
    public void adjustModelBonesForRender(RenderPassInfo<MoltaBlockRenderState> info,
            BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(info, snapshots);
        hideDockedBot(info.model().topLevelBones(), snapshots);
    }

    private static void hideDockedBot(GeoBone[] bones, BoneSnapshots snapshots) {
        for (GeoBone bone : bones) {
            if (bone.name().startsWith("docked_bot")) {
                BoneSnapshot snapshot = snapshots.get(bone);
                snapshot.skipRender(true).skipChildrenRender(true);
            } else {
                hideDockedBot(bone.children(), snapshots);
            }
        }
    }

    @Override
    protected void updateLoopSound(SteamHarvesterDockBlockEntity animatable) {
        MachineLoopSounds.updateMachine(animatable,
                MachineLoopSelection.of(animatable.isActive(), 0),
                new MachineLoopSounds.LoopSpec(ModSounds.STEAM_MACHINE_LOOP.get(), 0.14F), null);
    }

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamHarvesterDockBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos).inflate(1.0);
    }
}
