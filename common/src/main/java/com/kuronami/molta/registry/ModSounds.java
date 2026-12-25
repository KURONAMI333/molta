package com.kuronami.molta.registry;

import com.kuronami.molta.Molta;
import com.kuronami.molta.registry.bridge.MoltaReg;
import com.kuronami.molta.registry.bridge.MoltaRegistrar;
import com.kuronami.molta.registry.bridge.MoltaRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
    public static final MoltaRegistry<SoundEvent> SOUND_EVENTS =
            MoltaRegistry.create(Molta.MODID);

    public static final MoltaReg<SoundEvent> HAMMER_STRIKE =
            SOUND_EVENTS.register("hammer_strike", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "hammer_strike")));
    public static final MoltaReg<SoundEvent> VALVE_TURN =
            SOUND_EVENTS.register("valve_turn", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "valve_turn")));
    public static final MoltaReg<SoundEvent> STEAM_PUFF =
            SOUND_EVENTS.register("steam_puff", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_puff")));
    public static final MoltaReg<SoundEvent> BOILER_BURN_LOOP =
            SOUND_EVENTS.register("boiler_burn_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "boiler_burn_loop")));
    public static final MoltaReg<SoundEvent> STEAM_MACHINE_LOOP =
            SOUND_EVENTS.register("steam_machine_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "steam_machine_loop")));
    public static final MoltaReg<SoundEvent> BLAST_DOOR_SLIDE =
            SOUND_EVENTS.register("blast_door_slide", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "blast_door_slide")));
    public static final MoltaReg<SoundEvent> MOLTEN_POUR =
            SOUND_EVENTS.register("molten_pour", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "molten_pour")));
    public static final MoltaReg<SoundEvent> STAMPER_CLANG =
            SOUND_EVENTS.register("stamper_clang", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "stamper_clang")));
    public static final MoltaReg<SoundEvent> SONAR_PING =
            SOUND_EVENTS.register("sonar_ping", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "sonar_ping")));
    public static final MoltaReg<SoundEvent> GRAPPLE_LAUNCH =
            SOUND_EVENTS.register("grapple_launch", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "grapple_launch")));
    public static final MoltaReg<SoundEvent> BUGGY_ENGINE_LOOP =
            SOUND_EVENTS.register("buggy_engine_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "buggy_engine_loop")));
    public static final MoltaReg<SoundEvent> WHISTLE_BLAST =
            SOUND_EVENTS.register("whistle_blast", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "whistle_blast")));
    public static final MoltaReg<SoundEvent> DEPLOY_ANCHOR =
            SOUND_EVENTS.register("deploy_anchor", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "deploy_anchor")));
    public static final MoltaReg<SoundEvent> DEPLOY_EXTEND =
            SOUND_EVENTS.register("deploy_extend", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "deploy_extend")));
    public static final MoltaReg<SoundEvent> DEPLOY_LOCK =
            SOUND_EVENTS.register("deploy_lock", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "deploy_lock")));
    public static final MoltaReg<SoundEvent> CRUSHER_GRIND_LOOP =
            SOUND_EVENTS.register("crusher_grind_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "crusher_grind_loop")));
    public static final MoltaReg<SoundEvent> SAW_SPIN_LOOP =
            SOUND_EVENTS.register("saw_spin_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "saw_spin_loop")));
    public static final MoltaReg<SoundEvent> WASHER_SLOSH_LOOP =
            SOUND_EVENTS.register("washer_slosh_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "washer_slosh_loop")));
    public static final MoltaReg<SoundEvent> ALEMBIC_BUBBLE_LOOP =
            SOUND_EVENTS.register("alembic_bubble_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alembic_bubble_loop")));
    public static final MoltaReg<SoundEvent> ALLOY_CHURN_LOOP =
            SOUND_EVENTS.register("alloy_churn_loop", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "alloy_churn_loop")));
    public static final MoltaReg<SoundEvent> BELLOWS_PUFF =
            SOUND_EVENTS.register("bellows_puff", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "bellows_puff")));
    public static final MoltaReg<SoundEvent> ROLLER_PRESS_THUD =
            SOUND_EVENTS.register("roller_press_thud", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "roller_press_thud")));
    public static final MoltaReg<SoundEvent> TUBE_WHOOSH =
            SOUND_EVENTS.register("tube_whoosh", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "tube_whoosh")));
    public static final MoltaReg<SoundEvent> RELIEF_HISS =
            SOUND_EVENTS.register("relief_hiss", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "relief_hiss")));
    public static final MoltaReg<SoundEvent> AUTOMATON_CHARGE =
            SOUND_EVENTS.register("automaton_charge", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "automaton_charge")));
    public static final MoltaReg<SoundEvent> AUTOMATON_SHOVEL =
            SOUND_EVENTS.register("automaton_shovel", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "automaton_shovel")));
    public static final MoltaReg<SoundEvent> OVERPRESSURE_VENT =
            SOUND_EVENTS.register("overpressure_vent", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "overpressure_vent")));
    public static final MoltaReg<SoundEvent> SHOCKWAVE_BLAST =
            SOUND_EVENTS.register("shockwave_blast", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "shockwave_blast")));
    public static final MoltaReg<SoundEvent> VALVE_TURN_LAYER =
            SOUND_EVENTS.register("valve_turn_layer", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "valve_turn_layer")));
    public static final MoltaReg<SoundEvent> VALVE_TURN_LAYER2 =
            SOUND_EVENTS.register("valve_turn_layer2", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "valve_turn_layer2")));
    public static final MoltaReg<SoundEvent> DEPLOY_EXTEND_LAYER =
            SOUND_EVENTS.register("deploy_extend_layer", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "deploy_extend_layer")));
    public static final MoltaReg<SoundEvent> DEPLOY_LOCK_LAYER =
            SOUND_EVENTS.register("deploy_lock_layer", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "deploy_lock_layer")));
    public static final MoltaReg<SoundEvent> AUTOMATON_SHOVEL_LAYER =
            SOUND_EVENTS.register("automaton_shovel_layer", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "automaton_shovel_layer")));
    public static final MoltaReg<SoundEvent> AUTOMATON_CHARGE_LAYER =
            SOUND_EVENTS.register("automaton_charge_layer", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "automaton_charge_layer")));
    public static final MoltaReg<SoundEvent> TUBE_WHOOSH_LAYER =
            SOUND_EVENTS.register("tube_whoosh_layer", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "tube_whoosh_layer")));
    public static final MoltaReg<SoundEvent> BELLOWS_PUFF_LAYER =
            SOUND_EVENTS.register("bellows_puff_layer", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "bellows_puff_layer")));
    public static final MoltaReg<SoundEvent> DIGESTER_BLOWDOWN =
            SOUND_EVENTS.register("digester_blowdown", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(Molta.MODID, "digester_blowdown")));

    private ModSounds() {
    }

    public static void registerAll(MoltaRegistrar<SoundEvent> registrar) {
        SOUND_EVENTS.registerAll(registrar);
    }
}
