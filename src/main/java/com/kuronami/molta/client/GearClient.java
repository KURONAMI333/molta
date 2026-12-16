package com.kuronami.molta.client;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.item.DwarvenGreavesItem;
import com.kuronami.molta.item.OverpressureChestplateItem;
import com.kuronami.molta.logic.EndgameGearLogic;
import com.kuronami.molta.network.ModNetworking;
import com.kuronami.molta.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of the steam gear set: the dash key sends its request, and
 * while driving the steam buggy the vanilla sprint key boosts and a
 * bare-handed right-click sounds the horn. The boost state is mirrored onto
 * the driven buggy for local movement prediction and sent again as
 * {@code false} on dismount. Steam dash is the only Molta key binding.
 */
@EventBusSubscriber(modid = Molta.MODID, value = Dist.CLIENT)
public final class GearClient {

    private static boolean lastBoostSent;
    private static boolean lastHoverJumping;
    private static boolean lastHoverSneaking;
    private static int airborneJumpTicks;

    private GearClient() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (GearClientKeys.STEAM_DASH.consumeClick()) {
            ItemStack legs = minecraft.player.getItemBySlot(EquipmentSlot.LEGS);
            if (legs != null && legs.getItem() instanceof DwarvenGreavesItem) {
                PacketDistributor.sendToServer(new ModNetworking.SteamDashPayload());
            }
        }
        if (minecraft.player.getVehicle() instanceof SteamBuggyEntity buggy
                && buggy.getControllingPassenger() == minecraft.player) {
            boolean boosting = minecraft.options.keySprint.isDown();
            buggy.setBoostInput(boosting);
            if (boosting != lastBoostSent) {
                PacketDistributor.sendToServer(new ModNetworking.BuggyBoostInputPayload(boosting));
                lastBoostSent = boosting;
            }
        } else if (lastBoostSent) {
            PacketDistributor.sendToServer(new ModNetworking.BuggyBoostInputPayload(false));
            lastBoostSent = false;
        }
        tickChestplateFlight(minecraft);
    }

    /**
     * Overpressure chestplate flight: the vanilla jump / sneak keys drive the
     * hover and vertical boost (no extra key binding). Only changes are sent to
     * the server, and the local player sees a modest steam plume at the feet.
     */
    private static void tickChestplateFlight(Minecraft minecraft) {
        ItemStack chest = minecraft.player.getItemBySlot(EquipmentSlot.CHEST);
        boolean wearing = chest != null && chest.getItem() instanceof OverpressureChestplateItem;
        boolean jumping = wearing && minecraft.options.keyJump.isDown();
        boolean sneaking = wearing && minecraft.options.keyShift.isDown();
        boolean wasJumping = lastHoverJumping;
        airborneJumpTicks = EndgameGearLogic.nextAirborneJumpTicks(jumping, wasJumping,
                minecraft.player.onGround(), airborneJumpTicks);
        if (jumping != lastHoverJumping || sneaking != lastHoverSneaking) {
            PacketDistributor.sendToServer(new ModNetworking.HoverInputPayload(jumping, sneaking));
            lastHoverJumping = jumping;
            lastHoverSneaking = sneaking;
        }
        if (!wearing || minecraft.level == null) {
            return;
        }
        EndgameGearLogic.FlightContext context = new EndgameGearLogic.FlightContext(
                minecraft.player.onGround(), minecraft.player.isPassenger(), minecraft.player.isInWater(),
                minecraft.player.isInLava(), minecraft.player.onClimbable(),
                minecraft.player.getAbilities().flying, minecraft.player.isFallFlying());
        EndgameGearLogic.FlightMode mode = EndgameGearLogic.flightMode(jumping, sneaking,
                minecraft.player.getDeltaMovement().y, context, airborneJumpTicks);
        if (mode == EndgameGearLogic.FlightMode.NONE) {
            return;
        }
        double x = minecraft.player.getX();
        double y = minecraft.player.getY() + 0.15D;
        double z = minecraft.player.getZ();
        double jitter = 0.18D;
        if (mode == EndgameGearLogic.FlightMode.BOOST) {
            minecraft.level.addParticle(ModParticles.STEAM_JET.get(),
                    x + (minecraft.player.getRandom().nextDouble() - 0.5D) * jitter,
                    y, z + (minecraft.player.getRandom().nextDouble() - 0.5D) * jitter,
                    0.0D, -0.12D, 0.0D);
        }
        minecraft.level.addParticle(ModParticles.STEAM_WISP.get(),
                x + (minecraft.player.getRandom().nextDouble() - 0.5D) * jitter,
                y, z + (minecraft.player.getRandom().nextDouble() - 0.5D) * jitter,
                0.0D, -0.04D, 0.0D);
    }

    /** Bare-handed right-click into the air while riding the buggy blows its whistle. */
    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) {
            return;
        }
        if (event.getEntity().getVehicle() instanceof SteamBuggyEntity) {
            PacketDistributor.sendToServer(new ModNetworking.BuggyHornPayload());
        }
    }
}
