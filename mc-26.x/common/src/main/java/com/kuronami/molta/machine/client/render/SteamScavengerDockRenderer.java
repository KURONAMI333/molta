package com.kuronami.molta.machine.client.render;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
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
 * Steam scavenger dock renderer: centered 1x1x1 GeckoLib model with the
 * deploy/idle/working/overclock animation set.
 */
public class SteamScavengerDockRenderer extends AbstractMoltaBlockRenderer<SteamScavengerDockBlockEntity> {
    private static final Identifier MODEL =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_scavenger_dock");
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Molta.MODID, "textures/block/steam_scavenger_dock.png");
    private static final Identifier ANIM =
            Identifier.fromNamespaceAndPath(Molta.MODID, "steam_scavenger_dock");

    private static final GeoModel<SteamScavengerDockBlockEntity> GEO_MODEL = new GeoModel<>() {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return MODEL;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return TEXTURE;
        }

        @Override
        public Identifier getAnimationResource(SteamScavengerDockBlockEntity animatable) {
            return ANIM;
        }
    };

    public SteamScavengerDockRenderer(BlockEntityRendererProvider.Context context) {
        super(context, GEO_MODEL, false, false, null);
    }

    /**
     * The placed dock always has a live ScavengerBotEntity bound to it, so the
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

    // NeoForge IBlockEntityRendererExtension hook (no @Override for pure-vanilla common compile).
    public AABB getRenderBoundingBox(SteamScavengerDockBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        return new AABB(pos).inflate(1.0);
    }
}
