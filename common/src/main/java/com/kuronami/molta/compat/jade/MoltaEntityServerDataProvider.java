package com.kuronami.molta.compat.jade;

import com.kuronami.molta.Molta;
import com.kuronami.molta.entity.HarvesterBotEntity;
import com.kuronami.molta.entity.ScavengerBotEntity;
import com.kuronami.molta.entity.SteamAutomatonEntity;
import com.kuronami.molta.entity.SteamBuggyEntity;
import com.kuronami.molta.logic.BuggyPhysicsLogic;
import com.kuronami.molta.registry.blockentity.SteamHarvesterDockBlockEntity;
import com.kuronami.molta.registry.blockentity.SteamScavengerDockBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IServerDataProvider;

import java.util.Locale;

/** Server-side data for Molta entity tooltips (automatons, buggy, and dock bots). */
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
        } else if (entity instanceof HarvesterBotEntity bot) {
            tag.putString("kind", "dock_bot");
            tag.putBoolean("waiting", bot.isDocked());
            BlockPos dockPos = bot.getDockPos();
            Level level = bot.level();
            if (dockPos != null && level.isLoaded(dockPos)
                    && level.getBlockEntity(dockPos) instanceof SteamHarvesterDockBlockEntity dock) {
                tag.putInt("steam", dock.getSteamAmount());
                tag.putInt("steam_capacity", dock.getSteamTank().getCapacity());
            }
        } else if (entity instanceof ScavengerBotEntity bot) {
            tag.putString("kind", "dock_bot");
            tag.putBoolean("waiting", bot.isDocked());
            BlockPos dockPos = bot.getDockPos();
            Level level = bot.level();
            if (dockPos != null && level.isLoaded(dockPos)
                    && level.getBlockEntity(dockPos) instanceof SteamScavengerDockBlockEntity dock) {
                tag.putInt("steam", dock.getSteamAmount());
                tag.putInt("steam_capacity", dock.getSteamTank().getCapacity());
            }
        }
    }
}
