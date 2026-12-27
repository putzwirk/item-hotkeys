package com.putzwirk.item_hotkeys.platform;

import com.putzwirk.item_hotkeys.platform.services.IAccessoryCompat.AccessorySlot;
import dev.emi.trinkets.TrinketSlot;
import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.TrinketInventory;
import dev.emi.trinkets.api.TrinketsApi;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class TrinketsAccessories {

    private static final Set<String> CLAIMED = new HashSet<>();

    private TrinketsAccessories() {
    }

    static void beginTick() {
        CLAIMED.clear();
    }

    static void reset() {
        CLAIMED.clear();
    }

    static void markClaimed(String id, int index) {
        if (id != null) {
            CLAIMED.add(claimKey(id, index));
        }
    }

    static boolean isAccessory(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return TrinketsApi.getTrinket(stack.getItem()) != TrinketsApi.getDefaultTrinket();
    }

    static AccessorySlot findTargetSlot(LivingEntity player, ItemStack stack) {
        Map<String, Map<String, TrinketInventory>> slotMap = inventoryMap(player);
        if (slotMap == null) {
            return null;
        }
        AccessorySlot occupied = null;
        for (Map.Entry<String, Map<String, TrinketInventory>> groupEntry : slotMap.entrySet()) {
            String group = groupEntry.getKey();
            for (Map.Entry<String, TrinketInventory> typeEntry : groupEntry.getValue().entrySet()) {
                String type = typeEntry.getKey();
                TrinketInventory inventory = typeEntry.getValue();
                String id = group + "/" + type;
                for (int index = 0; index < inventory.getContainerSize(); index++) {
                    if (isClaimed(id, index)) {
                        continue;
                    }
                    SlotReference reference = new SlotReference(inventory, index);
                    if (!TrinketSlot.canInsert(stack, reference, player)) {
                        continue;
                    }
                    ItemStack current = inventory.getItem(index);
                    if (current.isEmpty()) {
                        CLAIMED.add(claimKey(id, index));
                        return new AccessorySlot(id, index, ItemStack.EMPTY);
                    }
                    if (occupied == null) {
                        occupied = new AccessorySlot(id, index, current.copy());
                    }
                }
            }
        }
        if (occupied != null) {
            CLAIMED.add(claimKey(occupied.id(), occupied.index()));
        }
        return occupied;
    }

    static ItemStack getEquipped(LivingEntity player, String id, int index) {
        TrinketInventory inventory = inventoryFor(player, id);
        if (inventory == null || index < 0 || index >= inventory.getContainerSize()) {
            return ItemStack.EMPTY;
        }
        return inventory.getItem(index);
    }

    static boolean queueSwap(Minecraft mc, LocalPlayer player, int inventoryIndex, boolean progressive, String id, int index) {
        if (mc.gameMode == null || player.containerMenu == null || id == null) {
            return false;
        }
        TrinketInventory inventory = inventoryFor(player, id);
        if (inventory == null) {
            return false;
        }
        AbstractContainerMenu menu = player.containerMenu;
        int inventorySlot = findInventorySlot(menu, player, inventoryIndex, progressive);
        int trinketSlot = findTrinketSlot(menu, inventory, index);
        if (inventorySlot < 0 || trinketSlot < 0) {
            return false;
        }
        int containerId = menu.containerId;
        mc.gameMode.handleInventoryMouseClick(containerId, inventorySlot, 0, ClickType.PICKUP, player);
        mc.gameMode.handleInventoryMouseClick(containerId, trinketSlot, 0, ClickType.PICKUP, player);
        mc.gameMode.handleInventoryMouseClick(containerId, inventorySlot, 0, ClickType.PICKUP, player);
        return true;
    }

    private static TrinketInventory inventoryFor(LivingEntity player, String id) {
        if (id == null) {
            return null;
        }
        int separator = id.indexOf('/');
        if (separator <= 0 || separator >= id.length() - 1) {
            return null;
        }
        Map<String, Map<String, TrinketInventory>> slotMap = inventoryMap(player);
        if (slotMap == null) {
            return null;
        }
        Map<String, TrinketInventory> types = slotMap.get(id.substring(0, separator));
        return types == null ? null : types.get(id.substring(separator + 1));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Map<String, TrinketInventory>> inventoryMap(LivingEntity player) {
        try {
            Object optional = TrinketsApi.class.getMethod("getTrinketComponent", LivingEntity.class).invoke(null, player);
            Object component = optional instanceof Optional<?> value ? value.orElse(null) : null;
            if (component == null) {
                return null;
            }
            Method method = component.getClass().getMethod("getInventory");
            Object result = method.invoke(component);
            return result instanceof Map<?, ?> map ? (Map<String, Map<String, TrinketInventory>>) map : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int findInventorySlot(AbstractContainerMenu menu, LocalPlayer player, int containerSlot, boolean progressive) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (progressive) {
                if (isProgressiveSlot(slot) && slot.getContainerSlot() == containerSlot) {
                    return i;
                }
            } else if (slot.container == player.getInventory() && slot.getContainerSlot() == containerSlot) {
                return i;
            }
        }
        return -1;
    }

    private static int findTrinketSlot(AbstractContainerMenu menu, TrinketInventory inventory, int index) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container == inventory && slot.getContainerSlot() == index) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isProgressiveSlot(Slot slot) {
        for (Class<?> type = slot.getClass(); type != null && type != Slot.class; type = type.getSuperclass()) {
            if ("com.putzwirk.progressive_inventory.inventory.ProgressiveSlot".equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    private static String claimKey(String id, int index) {
        return id + '\0' + index;
    }

    private static boolean isClaimed(String id, int index) {
        return CLAIMED.contains(claimKey(id, index));
    }
}
