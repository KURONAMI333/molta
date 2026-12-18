package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.logic.BuggyPhysicsLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IServerDataProvider;

import java.util.Locale;

/** Server-side data for Molta entity tooltips (steam automatons and the steam buggy). */
public class MoltaEntityServerDataProvider implements IServerDataProvider<EntityAccessor> {

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Molta.MODID, "entity_server_data");
    }

    @Override
    public void appendServerData(CompoundTag tag, EntityAccessor accessor) {
        Entity entity = accessor.getEntity();
        if (entity instanceof SteamAutomatonEntity automaton) {
            tag.putString("kind", "automaton");
            tag.putInt("steam", automaton.getSteamMb());
            tag.putInt("steam_capacity", automaton.getMaxSteamMb());
            tag.putString("role", automaton.getAttachment().name().toLowerCase(Locale.ROOT));
            tag.putString("behavior", automaton.getBehaviorMode().name().toLowerCase(Locale.ROOT));
            tag.putBoolean("dormant", automaton.isDormant());
            tag.putBoolean("broken_dormant", automaton.isBrokenDormant());
            tag.putBoolean("waiting", automaton.isWaiting());
        } else if (entity instanceof SteamBuggyEntity buggy) {
            tag.putString("kind", "buggy");
            tag.putInt("steam", buggy.getSteamMb());
            tag.putInt("steam_capacity", BuggyPhysicsLogic.BOILER_CAPACITY_MB);
            tag.putInt("reserve", buggy.getReserveMb());
            tag.putInt("reserve_capacity", BuggyPhysicsLogic.RESERVE_CAP_MB);
            tag.putBoolean("drill", buggy.hasDrill());
            tag.putBoolean("tank", buggy.hasTank());
            tag.putBoolean("sonar", buggy.hasSonar());
        }
    }
}
