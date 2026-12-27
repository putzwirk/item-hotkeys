package com.putzwirk.item_hotkeys;

import com.mojang.blaze3d.platform.InputConstants;
import com.putzwirk.item_hotkeys.platform.services.IAccessoryCompat.AccessorySlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class HotkeyController {

    private static final int OFFHAND_SLOT = 40;
    private static final int USE_DELAY_TICKS = 4;
    private static final String PROGRESSIVE_SLOT_CLASS = "com.putzwirk.progressive_inventory.inventory.ProgressiveSlot";
    private static final String BACKPACK_STORAGE_SLOT_CLASS = "com.yyz.yyzsbackpack.base.BackpackStorageSlot";
    private static final String BACKPACK_EQUIP_SLOT_CLASS = "com.yyz.yyzsbackpack.base.BackpackEquipSlot";

    private static final Map<String, KeyState> STATES = new HashMap<>();
    private static final Set<Integer> CAPTURED_KEYS = new HashSet<>();
    private static LocalPlayer trackedPlayer;
    private static String activeOffhandKey;
    private static String currentContext;
    private static boolean releasingHotkeyUse;

    private HotkeyController() {
    }

    public static boolean shouldKeepHotkeyUse(Player player) {
        if (releasingHotkeyUse || activeOffhandKey == null || !player.isUsingItem()) {
            return false;
        }
        KeyState state = STATES.get(activeOffhandKey);
        if (state == null || !state.usingOffhand) {
            return false;
        }
        return player.getUsedItemHand() == useHand(state);
    }

    public static boolean shouldCaptureKeyEvent(Minecraft mc, int key, int action) {
        if (action == 0) {
            boolean captured = CAPTURED_KEYS.remove(key);
            return captured && isPlaying(mc);
        }
        if (CAPTURED_KEYS.contains(key)) {
            return true;
        }
        if (!isPlaying(mc)) {
            return false;
        }
        String bindingKey = activeBindingForInput(key, isShiftDown(mc.getWindow().getWindow()));
        if (bindingKey == null || ItemKeys.itemFor(bindingKey) == null) {
            return false;
        }
        if (!hasItem(mc.player, bindingKey)) {
            return false;
        }
        CAPTURED_KEYS.add(key);
        return true;
    }

    public static boolean shouldCaptureMouseEvent(Minecraft mc, int button, int action) {
        int code = KeyLabels.mouseCode(button);
        if (action == 0) {
            boolean captured = CAPTURED_KEYS.remove(code);
            return captured && isPlaying(mc);
        }
        if (CAPTURED_KEYS.contains(code)) {
            return true;
        }
        if (!isPlaying(mc)) {
            return false;
        }
        String bindingKey = activeBindingForInput(code, isShiftDown(mc.getWindow().getWindow()));
        if (bindingKey == null || ItemKeys.itemFor(bindingKey) == null) {
            return false;
        }
        if (!hasItem(mc.player, bindingKey)) {
            return false;
        }
        CAPTURED_KEYS.add(code);
        return true;
    }

    private static String activeBindingForInput(int baseCode, boolean shiftDown) {
        HotkeyConfig config = HotkeyConfig.get();
        if (shiftDown) {
            String shiftBinding = config.bindingFor(KeyLabels.withShift(baseCode));
            if (shiftBinding != null) {
                return shiftBinding;
            }
        }
        return config.bindingFor(baseCode);
    }

    private static boolean isShiftDown(long window) {
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    private static boolean isPlaying(Minecraft mc) {
        return mc.player != null
                && mc.level != null
                && mc.gameMode != null
                && mc.screen == null
                && !mc.player.isSpectator();
    }

    private static boolean hasItem(LocalPlayer player, String bindingKey) {
        if (hasActiveState(bindingKey)) {
            return true;
        }
        if (player.containerMenu == null) {
            return false;
        }
        for (Slot slot : player.containerMenu.slots) {
            if (matches(slot.getItem(), bindingKey) && isPlayerStorageSlot(slot, player)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasActiveState(String bindingKey) {
        KeyState state = STATES.get(bindingKey);
        return state != null && (state.curioActive || state.equipmentSlot != null || state.mainSource != null || state.blockActive);
    }

    public static void onClientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            reset();
            return;
        }
        if (player != trackedPlayer) {
            reset();
            trackedPlayer = player;
            loadPersisted(mc, player);
        }
        AccessoryCompat.beginTick();
        if (AccessoryCompat.isBusy()) {
            AccessoryCompat.tick(mc, player);
            return;
        }
        boolean playing = mc.screen == null && mc.gameMode != null && !player.isSpectator();
        if (!playing) {
            restoreOffhand(mc, player);
        }
        boolean focused = mc.isWindowActive();
        long window = mc.getWindow().getWindow();
        for (Map.Entry<String, Integer> entry : HotkeyConfig.get().entries()) {
            String bindingKey = entry.getKey();
            int key = entry.getValue();
            KeyState state = STATES.computeIfAbsent(bindingKey, ignored -> new KeyState());
            boolean down = focused && isDown(window, key);
            if (playing) {
                Item item = ItemKeys.itemFor(bindingKey);
                if (item != null) {
                    if (down && !state.wasDown) {
                        press(mc, player, bindingKey, item, key, state);
                    } else if (down) {
                        hold(mc, player, bindingKey, item, key, state);
                    } else if (state.wasDown) {
                        release(mc, player, bindingKey, state);
                    }
                }
            }
            state.wasDown = down;
        }
        AccessoryCompat.tick(mc, player);
    }

    private static boolean isDown(long window, int binding) {
        int code = KeyLabels.baseCode(binding);
        boolean down;
        if (KeyLabels.isMouseCode(code)) {
            down = GLFW.glfwGetMouseButton(window, KeyLabels.mouseButton(code)) == GLFW.GLFW_PRESS;
        } else {
            down = InputConstants.isKeyDown(window, code);
        }
        return down && (!KeyLabels.needsShift(binding) || isShiftDown(window));
    }

    private static void press(Minecraft mc, LocalPlayer player, String bindingKey, Item item, int key, KeyState state) {
        ItemStack example = item.getDefaultInstance();
        if (!pressCurio(mc, player, bindingKey, example, state)) {
            EquipmentSlot equipmentSlot = ItemClassifier.equipmentSlot(example);
            if (equipmentSlot != null) {
                pressEquipment(player, bindingKey, item, equipmentSlot, state);
            } else if (ItemClassifier.isSwapOnly(example)) {
                pressSwapOnly(player, bindingKey, state);
            } else if (ItemClassifier.isRangedWeapon(example)) {
                pressOffhand(mc, player, bindingKey, item, key, state);
            } else if (ItemClassifier.usesMainHand(example)) {
                pressMainHand(player, bindingKey, item, state);
            } else {
                pressOffhand(mc, player, bindingKey, item, key, state);
            }
        }
        persistState(bindingKey, state);
    }

    private static void loadPersisted(Minecraft mc, LocalPlayer player) {
        currentContext = contextKey(mc, player);
        if (currentContext == null) {
            return;
        }
        for (Map.Entry<String, SwapHistory.SwapRecord> entry : SwapHistory.get().recordsFor(currentContext).entrySet()) {
            applyRecord(entry.getKey(), entry.getValue());
        }
    }

    private static void applyRecord(String bindingKey, SwapHistory.SwapRecord record) {
        if (bindingKey == null || record == null || record.type == null) {
            return;
        }
        SlotRef source = new SlotRef(record.slotIndex, record.progressive);
        KeyState state = STATES.computeIfAbsent(bindingKey, ignored -> new KeyState());
        if ("armor".equals(record.type)) {
            EquipmentSlot slot = equipmentSlotByName(record.equipmentSlot);
            if (slot == null) {
                return;
            }
            state.equipmentSlot = slot;
            state.armorSource = source;
            state.previousArmorKey = record.previous;
        } else if ("main".equals(record.type)) {
            state.mainSource = source;
            state.previousMainKey = record.previous;
        } else if ("block".equals(record.type)) {
            state.blockActive = true;
            state.blockSlot = record.blockSlot;
            state.blockSource = source;
            state.blockPreviousKey = record.previous;
        } else if ("curio".equals(record.type)) {
            if (record.curioId == null) {
                return;
            }
            state.curioActive = true;
            state.curioId = record.curioId;
            state.curioIndex = record.curioIndex;
            state.curioSource = source;
            state.curioPreviousKey = record.previous;
        }
    }

    private static EquipmentSlot equipmentSlotByName(String name) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getName().equals(name)) {
                return slot;
            }
        }
        return null;
    }

    private static String contextKey(Minecraft mc, LocalPlayer player) {
        String playerId = player.getUUID().toString();
        IntegratedServer singleplayer = mc.getSingleplayerServer();
        if (singleplayer != null) {
            String world;
            try {
                world = singleplayer.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString();
            } catch (Throwable ignored) {
                world = singleplayer.getWorldData().getLevelName();
            }
            return "sp|" + world + "|" + playerId;
        }
        ServerData server = mc.getCurrentServer();
        String address = server != null ? server.ip : "";
        return "mp|" + address + "|" + playerId;
    }

    private static void persistState(String bindingKey, KeyState state) {
        if (currentContext == null) {
            return;
        }
        SwapHistory.SwapRecord record = recordFor(state);
        if (record == null) {
            SwapHistory.get().remove(currentContext, bindingKey);
        } else {
            SwapHistory.get().put(currentContext, bindingKey, record);
        }
    }

    private static SwapHistory.SwapRecord recordFor(KeyState state) {
        if (state.equipmentSlot != null && state.armorSource != null) {
            SwapHistory.SwapRecord record = new SwapHistory.SwapRecord();
            record.type = "armor";
            record.slotIndex = state.armorSource.index();
            record.progressive = state.armorSource.progressive();
            record.previous = state.previousArmorKey;
            record.equipmentSlot = state.equipmentSlot.getName();
            return record;
        }
        if (state.mainSource != null) {
            SwapHistory.SwapRecord record = new SwapHistory.SwapRecord();
            record.type = "main";
            record.slotIndex = state.mainSource.index();
            record.progressive = state.mainSource.progressive();
            record.previous = state.previousMainKey;
            return record;
        }
        if (state.blockActive && state.blockSource != null) {
            SwapHistory.SwapRecord record = new SwapHistory.SwapRecord();
            record.type = "block";
            record.slotIndex = state.blockSource.index();
            record.progressive = state.blockSource.progressive();
            record.previous = state.blockPreviousKey;
            record.blockSlot = state.blockSlot;
            return record;
        }
        if (state.curioActive && state.curioSource != null && state.curioId != null) {
            SwapHistory.SwapRecord record = new SwapHistory.SwapRecord();
            record.type = "curio";
            record.slotIndex = state.curioSource.index();
            record.progressive = state.curioSource.progressive();
            record.previous = state.curioPreviousKey;
            record.curioId = state.curioId;
            record.curioIndex = state.curioIndex;
            return record;
        }
        return null;
    }

    private static boolean pressCurio(Minecraft mc, LocalPlayer player, String bindingKey, ItemStack example, KeyState state) {
        if (!AccessoryCompat.isAvailable() || !AccessoryCompat.isAccessory(example)) {
            return false;
        }
        if (state.curioActive) {
            Slot source = state.curioSource != null ? findSlot(player, state.curioSource) : null;
            ItemStack equipped = AccessoryCompat.getEquipped(player, state.curioId, state.curioIndex);
            if (source != null && matches(equipped, bindingKey) && matchesPrevious(source.getItem(), state.curioPreviousKey)) {
                if (AccessoryCompat.queueSwap(mc, player, state.curioSource.index(), state.curioSource.progressive(), state.curioId, state.curioIndex)) {
                    AccessoryCompat.markClaimed(state.curioId, state.curioIndex);
                    clearCurioState(state);
                }
                return true;
            }
            clearCurioState(state);
        }
        Slot source = findMatchingSlot(player, bindingKey, null);
        if (source == null) {
            return false;
        }
        ItemStack stack = source.getItem();
        AccessorySlot target = AccessoryCompat.findTargetSlot(player, stack);
        if (target == null) {
            return false;
        }
        if (!AccessoryCompat.queueSwap(mc, player, source.getContainerSlot(), isProgressiveSlot(source), target.id(), target.index())) {
            return false;
        }
        state.curioActive = true;
        state.curioId = target.id();
        state.curioIndex = target.index();
        state.curioSource = SlotRef.of(source);
        state.curioPreviousKey = stackKey(target.stack());
        return true;
    }

    private static void clearCurioState(KeyState state) {
        state.curioActive = false;
        state.curioId = null;
        state.curioIndex = 0;
        state.curioSource = null;
        state.curioPreviousKey = null;
    }

    private static void pressEquipment(LocalPlayer player, String bindingKey, Item item, EquipmentSlot equipmentSlot, KeyState state) {
        Slot armorSlot = findSlot(player, SlotRef.inventory(armorSlotIndex(player, equipmentSlot)));
        if (armorSlot == null) {
            return;
        }
        if (state.equipmentSlot != null) {
            Slot source = state.armorSource != null ? findSlot(player, state.armorSource) : null;
            if (matches(armorSlot.getItem(), bindingKey) && source != null && matchesPrevious(source.getItem(), state.previousArmorKey)) {
                swapEquipment(player, source, armorSlot);
                clearEquipmentState(state);
                return;
            }
            clearEquipmentState(state);
        }
        if (matches(armorSlot.getItem(), bindingKey)) {
            return;
        }
        Slot source = findMatchingSlot(player, bindingKey, armorSlot);
        if (source == null) {
            return;
        }
        state.previousArmorKey = stackKey(armorSlot.getItem());
        state.armorSource = SlotRef.of(source);
        state.equipmentSlot = equipmentSlot;
        swapEquipment(player, source, armorSlot);
    }

    private static void clearEquipmentState(KeyState state) {
        state.equipmentSlot = null;
        state.armorSource = null;
        state.previousArmorKey = null;
    }

    private static void swapEquipment(LocalPlayer player, Slot first, Slot second) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null || player.containerMenu == null) {
            return;
        }
        int containerId = player.containerMenu.containerId;
        mc.gameMode.handleInventoryMouseClick(containerId, first.index, 0, ClickType.PICKUP, player);
        mc.gameMode.handleInventoryMouseClick(containerId, second.index, 0, ClickType.PICKUP, player);
        mc.gameMode.handleInventoryMouseClick(containerId, first.index, 0, ClickType.PICKUP, player);
    }

    private static void pressSwapOnly(LocalPlayer player, String bindingKey, KeyState state) {
        if (activeOffhandKey != null) {
            restoreOffhand(Minecraft.getInstance(), player);
        }
        if (state.blockActive) {
            int slotIndex = state.blockSlot;
            Slot target = findSlot(player, SlotRef.inventory(slotIndex));
            Slot source = state.blockSource != null ? findSlot(player, state.blockSource) : null;
            if (target != null && source != null && matchesPrevious(source.getItem(), state.blockPreviousKey)
                    && (matches(target.getItem(), bindingKey) || target.getItem().isEmpty())) {
                swap(player, source.index, slotIndex);
                clearBlockState(state);
                return;
            }
            clearBlockState(state);
        }
        int slotIndex = ItemClassifier.isTwoHanded(player.getMainHandItem()) ? player.getInventory().selected : offhandSlotIndex(player);
        Slot target = findSlot(player, SlotRef.inventory(slotIndex));
        if (target == null) {
            return;
        }
        if (matches(target.getItem(), bindingKey)) {
            return;
        }
        Slot source = findMatchingSlot(player, bindingKey, target);
        if (source == null) {
            return;
        }
        state.blockPreviousKey = stackKey(target.getItem());
        state.blockSource = SlotRef.of(source);
        state.blockSlot = slotIndex;
        state.blockActive = true;
        swap(player, source.index, slotIndex);
    }

    private static void clearBlockState(KeyState state) {
        state.blockActive = false;
        state.blockSource = null;
        state.blockPreviousKey = null;
        state.blockSlot = OFFHAND_SLOT;
    }

    private static void pressMainHand(LocalPlayer player, String bindingKey, Item item, KeyState state) {
        Inventory inventory = player.getInventory();
        int selected = inventory.selected;
        Slot selectedSlot = findSlot(player, SlotRef.inventory(selected));
        if (selectedSlot == null) {
            return;
        }
        if (matches(selectedSlot.getItem(), bindingKey)) {
            if (state.mainSource != null) {
                Slot source = findSlot(player, state.mainSource);
                if (source != null && matchesPrevious(source.getItem(), state.previousMainKey)) {
                    swap(player, source.index, selected);
                }
                state.mainSource = null;
                state.previousMainKey = null;
            }
            return;
        }
        Slot source = findMatchingSlot(player, bindingKey, selectedSlot);
        if (source == null) {
            return;
        }
        state.previousMainKey = stackKey(selectedSlot.getItem());
        state.mainSource = SlotRef.of(source);
        swap(player, source.index, selected);
    }

    private static void pressOffhand(Minecraft mc, LocalPlayer player, String bindingKey, Item item, int key, KeyState state) {
        if (activeOffhandKey != null && !activeOffhandKey.equals(bindingKey)) {
            return;
        }
        boolean useMainHand = ItemClassifier.isTwoHanded(player.getMainHandItem());
        int useSlot = useMainHand ? player.getInventory().selected : offhandSlotIndex(player);
        Slot handSlot = findSlot(player, SlotRef.inventory(useSlot));
        if (handSlot == null) {
            return;
        }
        activeOffhandKey = bindingKey;
        state.usingOffhand = true;
        state.useMainHand = useMainHand;
        state.useSlot = useSlot;
        state.triggerUse = true;
        state.continuous = false;
        state.usingNow = false;
        state.swapPending = false;
        state.useCooldown = 0;
        if (matches(handSlot.getItem(), bindingKey)) {
            state.returnSlot = null;
            state.returnStack = ItemStack.EMPTY;
            startUse(mc, player, state, handSlot.getItem());
            return;
        }
        Slot source = findMatchingSlot(player, bindingKey, handSlot);
        if (source == null) {
            activeOffhandKey = null;
            state.usingOffhand = false;
            state.triggerUse = false;
            state.useMainHand = false;
            state.useSlot = OFFHAND_SLOT;
            return;
        }
        state.returnSlot = SlotRef.of(source);
        state.returnStack = handSlot.getItem().copy();
        state.swapPending = true;
        swap(player, source.index, useSlot);
        if (state.triggerUse) {
            startUse(mc, player, state, handSlot.getItem());
        }
    }

    private static InteractionHand useHand(KeyState state) {
        return state.useMainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    private static void startUse(Minecraft mc, LocalPlayer player, KeyState state, ItemStack stack) {
        state.triggerUse = false;
        state.continuous = stack.getUseDuration(player) > 0;
        state.useCooldown = USE_DELAY_TICKS;
        InteractionHand hand = useHand(state);
        useInHand(mc, hand);
        state.usingNow = player.isUsingItem() && player.getUsedItemHand() == hand;
    }

    private static void hold(Minecraft mc, LocalPlayer player, String bindingKey, Item item, int key, KeyState state) {
        if (!state.usingOffhand || !bindingKey.equals(activeOffhandKey)) {
            return;
        }
        int useSlot = state.useSlot;
        Slot handSlot = findSlot(player, SlotRef.inventory(useSlot));
        if (handSlot == null) {
            return;
        }
        InteractionHand hand = useHand(state);
        ItemStack handStack = handSlot.getItem();
        if (state.swapPending) {
            if (!matches(handStack, bindingKey)) {
                return;
            }
            state.swapPending = false;
        }
        boolean using = player.isUsingItem() && player.getUsedItemHand() == hand;
        if (using) {
            state.usingNow = true;
            return;
        }
        if (state.usingNow) {
            state.usingNow = false;
            state.useCooldown = USE_DELAY_TICKS;
        }
        if (state.useCooldown > 0) {
            state.useCooldown--;
            return;
        }
        if (handStack.isEmpty()) {
            if (!state.continuous) {
                return;
            }
            Slot source = findMatchingSlot(player, bindingKey, handSlot);
            if (source == null) {
                return;
            }
            state.swapPending = true;
            state.triggerUse = true;
            swap(player, source.index, useSlot);
            return;
        }
        if (!matches(handStack, bindingKey)) {
            return;
        }
        if (state.triggerUse) {
            startUse(mc, player, state, handStack);
            return;
        }
        if (!state.continuous) {
            return;
        }
        state.useCooldown = USE_DELAY_TICKS;
        useInHand(mc, hand);
        state.usingNow = player.isUsingItem() && player.getUsedItemHand() == hand;
    }

    private static void release(Minecraft mc, LocalPlayer player, String bindingKey, KeyState state) {
        if (state.usingOffhand && bindingKey.equals(activeOffhandKey)) {
            if (player.fishing != null && !state.swapPending) {
                Slot handSlot = findSlot(player, SlotRef.inventory(state.useSlot));
                if (handSlot != null && matches(handSlot.getItem(), bindingKey)) {
                    useInHand(mc, useHand(state));
                }
            }
            restoreOffhand(mc, player);
        }
    }

    private static void restoreOffhand(Minecraft mc, LocalPlayer player) {
        String bindingKey = activeOffhandKey;
        activeOffhandKey = null;
        if (bindingKey == null || player == null) {
            return;
        }
        KeyState state = STATES.get(bindingKey);
        if (state == null || !state.usingOffhand) {
            return;
        }
        InteractionHand hand = useHand(state);
        int useSlot = state.useSlot;
        boolean wasSwapping = state.swapPending;
        state.usingOffhand = false;
        state.useMainHand = false;
        state.useSlot = OFFHAND_SLOT;
        state.triggerUse = false;
        state.continuous = false;
        state.usingNow = false;
        state.swapPending = false;
        if (player.isUsingItem() && player.getUsedItemHand() == hand && mc.gameMode != null) {
            releasingHotkeyUse = true;
            try {
                mc.gameMode.releaseUsingItem(player);
            } finally {
                releasingHotkeyUse = false;
            }
        }
        if (state.returnSlot == null) {
            state.returnStack = ItemStack.EMPTY;
            return;
        }
        Slot handSlot = findSlot(player, SlotRef.inventory(useSlot));
        Slot returnSlot = findSlot(player, state.returnSlot);
        if (handSlot != null && returnSlot != null && returnSlot != handSlot
                && (wasSwapping || sameKey(returnSlot.getItem(), state.returnStack))) {
            swap(player, returnSlot.index, useSlot);
        }
        state.returnSlot = null;
        state.returnStack = ItemStack.EMPTY;
    }

    private static void reset() {
        STATES.clear();
        CAPTURED_KEYS.clear();
        AccessoryCompat.reset();
        activeOffhandKey = null;
        trackedPlayer = null;
        currentContext = null;
    }

    private static void swap(LocalPlayer player, int menuSlotId, int swapButton) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null || player.containerMenu == null) {
            return;
        }
        mc.gameMode.handleInventoryMouseClick(player.containerMenu.containerId, menuSlotId, swapButton, ClickType.SWAP, player);
    }

    private static void useInHand(Minecraft mc, InteractionHand hand) {
        LocalPlayer player = mc.player;
        MultiPlayerGameMode gameMode = mc.gameMode;
        if (player == null || gameMode == null || gameMode.isDestroying() || player.isHandsBusy()) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !stack.isItemEnabled(player.level().enabledFeatures())) {
            return;
        }
        HitResult hitResult = mc.hitResult;
        if (hitResult != null) {
            if (hitResult.getType() == HitResult.Type.ENTITY) {
                EntityHitResult entityHit = (EntityHitResult) hitResult;
                if (!player.level().getWorldBorder().isWithinBounds(entityHit.getEntity().blockPosition())) {
                    return;
                }
                InteractionResult result = gameMode.interactAt(player, entityHit.getEntity(), entityHit, hand);
                if (!result.consumesAction()) {
                    result = gameMode.interact(player, entityHit.getEntity(), hand);
                }
                if (result.consumesAction()) {
                    if (result.shouldSwing()) {
                        player.swing(hand);
                    }
                    return;
                }
            } else if (hitResult.getType() == HitResult.Type.BLOCK) {
                InteractionResult result = gameMode.useItemOn(player, hand, (BlockHitResult) hitResult);
                if (result.consumesAction()) {
                    if (result.shouldSwing()) {
                        player.swing(hand);
                    }
                    return;
                }
                if (result == InteractionResult.FAIL) {
                    return;
                }
            }
        }
        InteractionResult result = gameMode.useItem(player, hand);
        if (result.consumesAction() && result.shouldSwing()) {
            player.swing(hand);
        }
    }

    private static Slot findSlot(LocalPlayer player, SlotRef ref) {
        if (player.containerMenu == null) {
            return null;
        }
        for (Slot slot : player.containerMenu.slots) {
            if (ref.progressive()) {
                if (isProgressiveSlot(slot) && slot.getContainerSlot() == ref.index()) {
                    return slot;
                }
            } else if (slot.container == player.getInventory() && slot.getContainerSlot() == ref.index()) {
                return slot;
            }
        }
        return null;
    }

    private static Slot findMatchingSlot(LocalPlayer player, String bindingKey, Slot excluded) {
        if (player.containerMenu == null) {
            return null;
        }
        Slot best = null;
        int bestPriority = Integer.MAX_VALUE;
        for (Slot slot : player.containerMenu.slots) {
            if (slot == excluded || !slot.hasItem() || !slot.mayPickup(player)) {
                continue;
            }
            if (!isPlayerStorageSlot(slot, player) || !matches(slot.getItem(), bindingKey)) {
                continue;
            }
            int priority = priority(slot);
            if (priority < bestPriority) {
                best = slot;
                bestPriority = priority;
            }
        }
        return best;
    }

    private static boolean isPlayerStorageSlot(Slot slot, LocalPlayer player) {
        if (isProgressiveSlot(slot)) {
            return true;
        }
        if (isBackpackEquipSlot(slot)) {
            return false;
        }
        if (slot.container != player.getInventory()) {
            return false;
        }
        int index = slot.getContainerSlot();
        if (index >= 0 && index <= 35 || index == offhandSlotIndex(player)) {
            return true;
        }
        return isBackpackStorageSlot(slot) || isBackpackStorageIndex(player, index);
    }

    private static int priority(Slot slot) {
        if (isProgressiveSlot(slot)) {
            return 100 + slot.index;
        }
        if (isBackpackStorageSlot(slot)) {
            return 200 + slot.index;
        }
        int index = slot.getContainerSlot();
        if (index <= 8) {
            return index;
        }
        if (index <= 35) {
            return 9 + (index - 9);
        }
        return 50;
    }

    private static int offhandSlotIndex(LocalPlayer player) {
        return player.getInventory().getContainerSize() - 1;
    }

    private static int armorSlotIndex(LocalPlayer player, EquipmentSlot slot) {
        return player.getInventory().getContainerSize() - 5 + slot.getIndex();
    }

    private static boolean isBackpackStorageIndex(LocalPlayer player, int index) {
        int containerSize = player.getInventory().getContainerSize();
        int storageEnd = containerSize - 7;
        return index >= 36 && index <= storageEnd;
    }

    private static boolean isProgressiveSlot(Slot slot) {
        return isSlotClass(slot, PROGRESSIVE_SLOT_CLASS);
    }

    private static boolean isBackpackStorageSlot(Slot slot) {
        return isSlotClass(slot, BACKPACK_STORAGE_SLOT_CLASS);
    }

    private static boolean isBackpackEquipSlot(Slot slot) {
        return isSlotClass(slot, BACKPACK_EQUIP_SLOT_CLASS);
    }

    private static boolean isSlotClass(Slot slot, String className) {
        for (Class<?> type = slot.getClass(); type != null && type != Slot.class; type = type.getSuperclass()) {
            if (className.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    private static boolean matches(ItemStack stack, String bindingKey) {
        return ItemKeys.matchesKey(stack, bindingKey);
    }

    private static boolean sameKey(ItemStack stack, ItemStack other) {
        if (other.isEmpty()) {
            return stack.isEmpty();
        }
        return !stack.isEmpty() && ItemKeys.keyFor(stack).equals(ItemKeys.keyFor(other));
    }

    private static String stackKey(ItemStack stack) {
        return stack.isEmpty() ? null : ItemKeys.keyFor(stack);
    }

    private static boolean matchesPrevious(ItemStack stack, String key) {
        if (key == null) {
            return stack.isEmpty();
        }
        return matches(stack, key);
    }

    private static final class KeyState {
        boolean wasDown;
        boolean usingOffhand;
        boolean useMainHand;
        int useSlot = OFFHAND_SLOT;
        boolean triggerUse;
        boolean continuous;
        boolean usingNow;
        boolean swapPending;
        int useCooldown;
        SlotRef returnSlot;
        ItemStack returnStack = ItemStack.EMPTY;
        SlotRef mainSource;
        String previousMainKey;
        EquipmentSlot equipmentSlot;
        SlotRef armorSource;
        String previousArmorKey;
        boolean blockActive;
        int blockSlot = OFFHAND_SLOT;
        SlotRef blockSource;
        String blockPreviousKey;
        boolean curioActive;
        String curioId;
        int curioIndex;
        SlotRef curioSource;
        String curioPreviousKey;
    }

    private record SlotRef(int index, boolean progressive) {
        static SlotRef of(Slot slot) {
            return new SlotRef(slot.getContainerSlot(), isProgressiveSlot(slot));
        }

        static SlotRef inventory(int index) {
            return new SlotRef(index, false);
        }
    }
}
