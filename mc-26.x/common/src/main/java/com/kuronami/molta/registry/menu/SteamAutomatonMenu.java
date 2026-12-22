package com.kuronami.molta.registry.menu;

import com.kuronami.molta.transfer.MoltaSlots;

import com.kuronami.molta.entity.SteamAutomatonEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.kuronami.molta.transfer.MoltaItemInventory;
import com.kuronami.molta.transfer.MoltaSlot;

import javax.annotation.Nullable;

/**
 * Steam automaton loadout menu. Slots match {@code steam_automaton_gui.png}:
 * weapon (82,18), shield (106,18), fuel (82,39), modules (151,16/35/54),
 * satchel 9x2 (8+col*18,82+row*18). Synced values via {@link IntSplitContainerData}:
 * [steamMb, maxSteamMb, healthTenths, maxHealthTenths, modeOrdinal].
 * The client constructor resolves the automaton from the synced entity id and
 * falls back to an empty dummy loadout so a stale id cannot crash the screen.
 */
public class SteamAutomatonMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = SteamAutomatonEntity.TOTAL_SLOTS;
    public static final int BUTTON_CYCLE_MODE = 0;

    public static final int WEAPON_X = 82;
    public static final int WEAPON_Y = 18;
    public static final int SHIELD_X = 106;
    public static final int SHIELD_Y = 18;
    public static final int FUEL_X = 82;
    public static final int FUEL_Y = 39;
    public static final int MODULE_X = 151;
    public static final int[] MODULE_Y = {16, 35, 54};
    public static final int SATCHEL_COLUMNS = 9;
    public static final int SATCHEL_X = 8;
    public static final int SATCHEL_Y = 82;
    public static final int PLAYER_INV_Y = 133;
    public static final int HOTBAR_Y = 191;

    private final SteamAutomatonEntity automaton;
    private final IntSplitContainerData data = new IntSplitContainerData(5);

    /** Client-side entry point ({@code IMenuTypeExtension}): entity id from the buffer. */
    public SteamAutomatonMenu(int containerId, Inventory playerInv, int entityId) {
        this(containerId, playerInv, resolveAutomaton(playerInv, entityId));
    }

    @Nullable
    private static SteamAutomatonEntity resolveAutomaton(Inventory playerInv, int entityId) {
        if (playerInv == null || playerInv.player == null) {
            return null;
        }
        Entity entity = playerInv.player.level().getEntity(entityId);
        return entity instanceof SteamAutomatonEntity automaton ? automaton : null;
    }

    /** Server-side entry point: the automaton that owns the loadout. */
    public SteamAutomatonMenu(int containerId, Inventory playerInv, @Nullable SteamAutomatonEntity automaton) {
        super(ModMenus.STEAM_AUTOMATON.get(), containerId);
        this.automaton = automaton;
        MoltaItemInventory loadout = automaton != null
                ? automaton.getLoadout() : new MoltaItemInventory(MACHINE_SLOTS);

        addSlot(new AutomatonSlot(loadout, SteamAutomatonEntity.SLOT_WEAPON, WEAPON_X, WEAPON_Y));
        addSlot(new AutomatonSlot(loadout, SteamAutomatonEntity.SLOT_SHIELD, SHIELD_X, SHIELD_Y));
        addSlot(new AutomatonSlot(loadout, SteamAutomatonEntity.SLOT_FUEL, FUEL_X, FUEL_Y));
        for (int i = 0; i < MODULE_Y.length; i++) {
            addSlot(new AutomatonSlot(loadout, SteamAutomatonEntity.SLOT_MODULE_START + i,
                    MODULE_X, MODULE_Y[i]));
        }
        for (int i = 0; i < SteamAutomatonEntity.SLOT_SATCHEL_COUNT; i++) {
            int col = i % SATCHEL_COLUMNS;
            int row = i / SATCHEL_COLUMNS;
            addSlot(new AutomatonSlot(loadout, SteamAutomatonEntity.SLOT_SATCHEL_START + i,
                    SATCHEL_X + col * 18, SATCHEL_Y + row * 18));
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(MoltaSlots.player(playerInv, 9 + row * 9 + col, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(MoltaSlots.player(playerInv, col, 8 + col * 18, HOTBAR_Y));
        }

        addDataSlots(data);
        refreshFromAutomaton();
    }

    @Nullable
    public SteamAutomatonEntity automaton() {
        return automaton;
    }

    public IntSplitContainerData data() {
        return data;
    }

    private void refreshFromAutomaton() {
        if (automaton == null) {
            return;
        }
        data.setValue(0, automaton.getSteamMb());
        data.setValue(1, automaton.getMaxSteamMb());
        data.setValue(2, Math.round(automaton.getHealth() * 10.0F));
        data.setValue(3, Math.round(automaton.getMaxHealth() * 10.0F));
        data.setValue(4, automaton.getBehaviorMode().ordinal());
    }

    @Override
    public void broadcastChanges() {
        refreshFromAutomaton();
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_CYCLE_MODE && automaton != null) {
            if (!isUsableBy(player)) {
                return false;
            }
            automaton.cycleBehaviorMode();
            refreshFromAutomaton();
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    /** The automaton is present, not broken, and the player owns it or is in creative. */
    private boolean isUsableBy(Player player) {
        return automaton != null && !automaton.isBrokenDormant()
                && (automaton.isOwner(player) || player.getAbilities().instabuild);
    }

    @Override
    public boolean stillValid(Player player) {
        return isUsableBy(player) && automaton.isAlive() && automaton.distanceToSqr(player) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = index >= 0 && index < slots.size() ? slots.get(index) : null;
        if (slot == null || !slot.hasItem()) {
            return result;
        }
        ItemStack stack = slot.getItem();
        result = stack.copy();
        if (index < MACHINE_SLOTS) {
            if (!moveItemStackTo(stack, MACHINE_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Weapon, shield, fuel, modules, then the satchel: only slots whose
            // own filter accepts the stack, so nothing lands in the wrong place.
            boolean moved = false;
            for (int target = 0; target < MACHINE_SLOTS; target++) {
                if (!slots.get(target).mayPlace(stack)) {
                    continue;
                }
                moved |= moveItemStackTo(stack, target, target + 1, false);
                if (stack.isEmpty()) {
                    break;
                }
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == result.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return result;
    }

    /** Loadout slot gated by the automaton's own item filter. */
    private class AutomatonSlot extends MoltaSlot {
        private final int index;

        AutomatonSlot(MoltaItemInventory handler, int index, int x, int y) {
            super(handler, index, x, y);
            this.index = index;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return automaton != null && automaton.isSlotValid(index, stack);
        }
    }
}
