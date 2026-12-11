package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, Molta.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> HAMMER_STRIKE =
            SOUND_EVENTS.register("hammer_strike", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "hammer_strike")));
    public static final DeferredHolder<SoundEvent, SoundEvent> VALVE_TURN =
            SOUND_EVENTS.register("valve_turn", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "valve_turn")));
    public static final DeferredHolder<SoundEvent, SoundEvent> STEAM_PUFF =
            SOUND_EVENTS.register("steam_puff", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_puff")));
    public static final DeferredHolder<SoundEvent, SoundEvent> BOILER_BURN_LOOP =
            SOUND_EVENTS.register("boiler_burn_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "boiler_burn_loop")));
    public static final DeferredHolder<SoundEvent, SoundEvent> STEAM_MACHINE_LOOP =
            SOUND_EVENTS.register("steam_machine_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_machine_loop")));
    public static final DeferredHolder<SoundEvent, SoundEvent> BLAST_DOOR_SLIDE =
            SOUND_EVENTS.register("blast_door_slide", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "blast_door_slide")));
    public static final DeferredHolder<SoundEvent, SoundEvent> MOLTEN_POUR =
            SOUND_EVENTS.register("molten_pour", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "molten_pour")));
    public static final DeferredHolder<SoundEvent, SoundEvent> STAMPER_CLANG =
            SOUND_EVENTS.register("stamper_clang", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "stamper_clang")));
    public static final DeferredHolder<SoundEvent, SoundEvent> SONAR_PING =
            SOUND_EVENTS.register("sonar_ping", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "sonar_ping")));
    public static final DeferredHolder<SoundEvent, SoundEvent> GRAPPLE_LAUNCH =
            SOUND_EVENTS.register("grapple_launch", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "grapple_launch")));
    public static final DeferredHolder<SoundEvent, SoundEvent> BUGGY_ENGINE_LOOP =
            SOUND_EVENTS.register("buggy_engine_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "buggy_engine_loop")));
    public static final DeferredHolder<SoundEvent, SoundEvent> WHISTLE_BLAST =
            SOUND_EVENTS.register("whistle_blast", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "whistle_blast")));
    public static final DeferredHolder<SoundEvent, SoundEvent> DEPLOY_ANCHOR =
            SOUND_EVENTS.register("deploy_anchor", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "deploy_anchor")));
    public static final DeferredHolder<SoundEvent, SoundEvent> DEPLOY_EXTEND =
            SOUND_EVENTS.register("deploy_extend", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "deploy_extend")));
    public static final DeferredHolder<SoundEvent, SoundEvent> DEPLOY_LOCK =
            SOUND_EVENTS.register("deploy_lock", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "deploy_lock")));

    private ModSounds() {
    }

    public static void register(IEventBus modEventBus) {
        SOUND_EVENTS.register(modEventBus);
    }
}
