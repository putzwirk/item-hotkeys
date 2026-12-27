package com.putzwirk.item_hotkeys;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class CuriosCompat {

    private static final String CURIOS_API = "top.theillusivec4.curios.api.CuriosApi";
    private static final String CURIO_HANDLER = "top.theillusivec4.curios.api.type.capability.ICuriosItemHandler";
    private static final String STACKS_HANDLER = "top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler";
    private static final String STACK_HANDLER = "top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler";
    private static final String CURIO_SLOT = "top.theillusivec4.curios.common.inventory.CurioSlot";
    private static final String CURIO_MENU = "top.theillusivec4.curios.common.inventory.container.CuriosContainer";
    private static final String CURIO_SCREEN = "top.theillusivec4.curios.client.gui.CuriosScreen";
    private static final String OPEN_PACKET = "top.theillusivec4.curios.common.network.client.CPacketOpenCurios";
    private static final String NETWORK_HANDLER = "top.theillusivec4.curios.common.network.NetworkHandler";
    private static final String PROGRESSIVE_SLOT = "com.putzwirk.progressive_inventory.inventory.ProgressiveSlot";
    private static final int OPEN_TIMEOUT_TICKS = 60;

    private static final boolean AVAILABLE;
    private static Object curiosHelper;
    private static Method getCuriosInventory;
    private static Method getCurio;
    private static Method getCurios;
    private static Method getStacks;
    private static Method getActiveStates;
    private static Method getSlots;
    private static Method getStackInSlot;
    private static Method isItemValid;
    private static Method getIdentifier;
    private static java.lang.reflect.Constructor<?> openPacketConstructor;
    private static Object networkChannel;
    private static Method sendToServer;

    private static final Set<String> CLAIMED = new HashSet<>();
    private static final List<SwapRequest> PENDING = new ArrayList<>();
    private static final List<StageCleanup> CLEANUP = new ArrayList<>();
    private static boolean openRequested;
    private static int waitTicks;

    static {
        boolean available = false;
        try {
            Class<?> api = Class.forName(CURIOS_API);
            Class<?> handler = Class.forName(CURIO_HANDLER);
            Class<?> stacksHandler = Class.forName(STACKS_HANDLER);
            Class<?> stackHandler = Class.forName(STACK_HANDLER);
            Object helper = null;
            try {
                getCuriosInventory = api.getMethod("getCuriosInventory", LivingEntity.class);
                getCurio = api.getMethod("getCurio", ItemStack.class);
            } catch (NoSuchMethodException e) {
                Class<?> helperType = Class.forName("top.theillusivec4.curios.api.ICuriosHelper");
                helper = api.getMethod("getCuriosHelper").invoke(null);
                getCuriosInventory = helperType.getMethod("getCuriosHandler", LivingEntity.class);
                getCurio = helperType.getMethod("getCurio", ItemStack.class);
            }
            curiosHelper = helper;
            getCurios = handler.getMethod("getCurios");
            getStacks = stacksHandler.getMethod("getStacks");
            try {
                getActiveStates = stacksHandler.getMethod("getActiveStates");
            } catch (NoSuchMethodException ignored) {
                getActiveStates = null;
            }
            getSlots = stackHandler.getMethod("getSlots");
            getStackInSlot = stackHandler.getMethod("getStackInSlot", int.class);
            isItemValid = stackHandler.getMethod("isItemValid", int.class, ItemStack.class);
            getIdentifier = Class.forName(CURIO_SLOT).getMethod("getIdentifier");
            openPacketConstructor = Class.forName(OPEN_PACKET).getConstructor(ItemStack.class);
            Class<?> networkHandler = Class.forName(NETWORK_HANDLER);
            networkChannel = networkHandler.getField("INSTANCE").get(null);
            sendToServer = networkChannel.getClass().getMethod("sendToServer", Object.class);
            available = true;
        } catch (Throwable ignored) {
            available = false;
        }
        AVAILABLE = available;
    }

    private CuriosCompat() {
    }

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    public static boolean isBusy() {
        return openRequested || !PENDING.isEmpty() || !CLEANUP.isEmpty();
    }

    public static void beginTick() {
        CLAIMED.clear();
    }

    public static boolean isCurio(ItemStack stack) {
        if (!AVAILABLE || stack.isEmpty()) {
            return false;
        }
        Object result = invoke(getCurio, curiosHelper, stack);
        return unwrap(result) != null;
    }

    public static CurioSlotRef findTargetSlot(LivingEntity player, ItemStack stack) {
        if (!AVAILABLE) {
            return null;
        }
        Object handler = getHandler(player);
        if (handler == null) {
            return null;
        }
        Object curiosObj = invoke(getCurios, handler);
        if (!(curiosObj instanceof Map<?, ?> curios)) {
            return null;
        }
        CurioSlotRef occupied = null;
        for (Map.Entry<?, ?> entry : curios.entrySet()) {
            if (!(entry.getKey() instanceof String id)) {
                continue;
            }
            Object stacksHandler = entry.getValue();
            Object stacks = invoke(getStacks, stacksHandler);
            if (stacks == null) {
                continue;
            }
            Object activeObj = invoke(getActiveStates, stacksHandler);
            NonNullList<?> active = activeObj instanceof NonNullList<?> list ? list : null;
            int slots = slots(stacks);
            for (int i = 0; i < slots; i++) {
                if (active != null && (i >= active.size() || !Boolean.TRUE.equals(active.get(i)))) {
                    continue;
                }
                if (isClaimed(id, i)) {
                    continue;
                }
                if (!valid(stacks, i, stack)) {
                    continue;
                }
                ItemStack current = stackInSlot(stacks, i);
                if (current.isEmpty()) {
                    CLAIMED.add(claimKey(id, i));
                    return new CurioSlotRef(id, i, ItemStack.EMPTY);
                }
                if (occupied == null) {
                    occupied = new CurioSlotRef(id, i, current);
                }
            }
        }
        if (occupied != null) {
            CLAIMED.add(claimKey(occupied.id(), occupied.index()));
        }
        return occupied;
    }

    public static ItemStack getEquipped(LivingEntity player, String id, int index) {
        if (!AVAILABLE || id == null) {
            return ItemStack.EMPTY;
        }
        Object handler = getHandler(player);
        if (handler == null) {
            return ItemStack.EMPTY;
        }
        Object curiosObj = invoke(getCurios, handler);
        if (!(curiosObj instanceof Map<?, ?> curios)) {
            return ItemStack.EMPTY;
        }
        Object stacksHandler = curios.get(id);
        if (stacksHandler == null) {
            return ItemStack.EMPTY;
        }
        Object stacks = invoke(getStacks, stacksHandler);
        if (stacks == null) {
            return ItemStack.EMPTY;
        }
        return stackInSlot(stacks, index);
    }

    public static void markClaimed(String id, int index) {
        if (id != null) {
            CLAIMED.add(claimKey(id, index));
        }
    }

    public static boolean queueSwap(Minecraft mc, LocalPlayer player, int inventoryIndex, boolean progressive, String curioId, int curioIndex) {
        if (!AVAILABLE) {
            return false;
        }
        int slotIndex = inventoryIndex;
        int progressiveIndex = -1;
        if (progressive) {
            AbstractContainerMenu menu = player.containerMenu;
            if (menu == null || mc.gameMode == null) {
                return false;
            }
            int sourceSlot = findProgressiveSlot(menu, inventoryIndex);
            int stagingSlot = findStagingSlot(menu, player);
            if (sourceSlot < 0 || stagingSlot < 0) {
                return false;
            }
            slotIndex = menu.slots.get(stagingSlot).getContainerSlot();
            progressiveIndex = inventoryIndex;
            swapSlots(mc, player, menu, sourceSlot, stagingSlot);
        }
        PENDING.add(new SwapRequest(slotIndex, progressiveIndex, curioId, curioIndex));
        if (!openRequested) {
            openRequested = true;
            waitTicks = 0;
            sendOpenPacket(mc);
        }
        return true;
    }

    public static boolean shouldHideScreen(Screen screen) {
        return openRequested
                && !PENDING.isEmpty()
                && screen != null
                && CURIO_SCREEN.equals(screen.getClass().getName());
    }

    public static void tick(Minecraft mc, LocalPlayer player) {
        if (!openRequested && PENDING.isEmpty() && CLEANUP.isEmpty()) {
            return;
        }
        if (player == null || mc.level == null) {
            reset();
            return;
        }
        if (openRequested || !PENDING.isEmpty()) {
            if (mc.screen != null) {
                abort(mc, player);
                return;
            }
            waitTicks++;
            if (waitTicks > OPEN_TIMEOUT_TICKS) {
                abort(mc, player);
                return;
            }
            if (!isCuriosMenu(player.containerMenu)) {
                return;
            }
            executeSwaps(mc, player, player.containerMenu);
            List<SwapRequest> done = new ArrayList<>(PENDING);
            PENDING.clear();
            openRequested = false;
            waitTicks = 0;
            player.closeContainer();
            for (SwapRequest request : done) {
                if (request.progressiveIndex() >= 0) {
                    CLEANUP.add(new StageCleanup(request.progressiveIndex(), request.inventoryIndex()));
                }
            }
            runCleanups(mc, player);
            return;
        }
        if (!CLEANUP.isEmpty()) {
            if (mc.screen != null) {
                return;
            }
            runCleanups(mc, player);
        }
    }

    public static void reset() {
        CLAIMED.clear();
        PENDING.clear();
        CLEANUP.clear();
        openRequested = false;
        waitTicks = 0;
    }

    private static void abort(Minecraft mc, LocalPlayer player) {
        if (player != null && isCuriosMenu(player.containerMenu)) {
            player.closeContainer();
        }
        List<SwapRequest> done = new ArrayList<>(PENDING);
        PENDING.clear();
        openRequested = false;
        waitTicks = 0;
        for (SwapRequest request : done) {
            if (request.progressiveIndex() >= 0) {
                CLEANUP.add(new StageCleanup(request.progressiveIndex(), request.inventoryIndex()));
            }
        }
        if (mc.screen == null) {
            runCleanups(mc, player);
        }
    }

    private static void runCleanups(Minecraft mc, LocalPlayer player) {
        if (CLEANUP.isEmpty() || mc.gameMode == null || player == null) {
            return;
        }
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null) {
            return;
        }
        List<StageCleanup> remaining = new ArrayList<>();
        for (StageCleanup cleanup : CLEANUP) {
            int progressiveSlot = findProgressiveSlot(menu, cleanup.progressiveIndex());
            int stagingSlot = findInventorySlot(menu, player, cleanup.stagingIndex());
            if (progressiveSlot < 0 || stagingSlot < 0) {
                remaining.add(cleanup);
                continue;
            }
            swapSlots(mc, player, menu, progressiveSlot, stagingSlot);
        }
        CLEANUP.clear();
        CLEANUP.addAll(remaining);
    }

    private static void executeSwaps(Minecraft mc, LocalPlayer player, AbstractContainerMenu menu) {
        if (mc.gameMode == null) {
            return;
        }
        for (SwapRequest request : PENDING) {
            int inventorySlot = findInventorySlot(menu, player, request.inventoryIndex());
            int curioSlot = findCurioSlot(menu, request);
            if (inventorySlot < 0 || curioSlot < 0) {
                continue;
            }
            swapSlots(mc, player, menu, inventorySlot, curioSlot);
        }
    }

    private static void swapSlots(Minecraft mc, LocalPlayer player, AbstractContainerMenu menu, int firstSlot, int secondSlot) {
        if (mc.gameMode == null) {
            return;
        }
        int containerId = menu.containerId;
        mc.gameMode.handleInventoryMouseClick(containerId, firstSlot, 0, ClickType.PICKUP, player);
        mc.gameMode.handleInventoryMouseClick(containerId, secondSlot, 0, ClickType.PICKUP, player);
        mc.gameMode.handleInventoryMouseClick(containerId, firstSlot, 0, ClickType.PICKUP, player);
    }

    private static int findInventorySlot(AbstractContainerMenu menu, LocalPlayer player, int containerSlot) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container == player.getInventory() && slot.getContainerSlot() == containerSlot) {
                return i;
            }
        }
        return -1;
    }

    private static int findProgressiveSlot(AbstractContainerMenu menu, int containerSlot) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (isProgressiveSlot(slot) && slot.getContainerSlot() == containerSlot) {
                return i;
            }
        }
        return -1;
    }

    private static int findStagingSlot(AbstractContainerMenu menu, LocalPlayer player) {
        int selected = player.getInventory().selected;
        Set<Integer> reserved = new HashSet<>();
        for (SwapRequest request : PENDING) {
            reserved.add(request.inventoryIndex());
        }
        int fallback = -1;
        int fallbackSelected = -1;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container != player.getInventory()) {
                continue;
            }
            int containerSlot = slot.getContainerSlot();
            if (containerSlot < 0 || containerSlot > 35 || reserved.contains(containerSlot)) {
                continue;
            }
            if (containerSlot != selected && slot.getItem().isEmpty()) {
                return i;
            }
            if (containerSlot != selected && fallback < 0) {
                fallback = i;
            }
            if (fallbackSelected < 0) {
                fallbackSelected = i;
            }
        }
        return fallback >= 0 ? fallback : fallbackSelected;
    }

    private static int findCurioSlot(AbstractContainerMenu menu, SwapRequest request) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (!CURIO_SLOT.equals(slot.getClass().getName()) || slot.getContainerSlot() != request.curioIndex()) {
                continue;
            }
            Object id = invoke(getIdentifier, slot);
            if (request.curioId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isCuriosMenu(AbstractContainerMenu menu) {
        return menu != null && CURIO_MENU.equals(menu.getClass().getName());
    }

    private static boolean isProgressiveSlot(Slot slot) {
        for (Class<?> type = slot.getClass(); type != null && type != Slot.class; type = type.getSuperclass()) {
            if (PROGRESSIVE_SLOT.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    private static void sendOpenPacket(Minecraft mc) {
        if (networkChannel == null || sendToServer == null || openPacketConstructor == null) {
            reset();
            return;
        }
        try {
            Object payload = openPacketConstructor.newInstance(ItemStack.EMPTY);
            sendToServer.invoke(networkChannel, payload);
        } catch (Throwable ignored) {
            reset();
        }
    }

    private static Object getHandler(LivingEntity player) {
        return unwrap(invoke(getCuriosInventory, curiosHelper, player));
    }

    private static Object unwrap(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Optional<?> optional) {
            return optional.orElse(null);
        }
        try {
            Method resolve = value.getClass().getMethod("resolve");
            Object resolved = resolve.invoke(value);
            if (resolved instanceof Optional<?> optional) {
                return optional.orElse(null);
            }
        } catch (Throwable ignored) {
        }
        try {
            Method orElse = value.getClass().getMethod("orElse", Object.class);
            return orElse.invoke(value, (Object) null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int slots(Object stacks) {
        Object result = invoke(getSlots, stacks);
        return result instanceof Integer value ? value : 0;
    }

    private static ItemStack stackInSlot(Object stacks, int index) {
        Object result = invoke(getStackInSlot, stacks, index);
        return result instanceof ItemStack stack ? stack : ItemStack.EMPTY;
    }

    private static boolean valid(Object stacks, int index, ItemStack stack) {
        Object result = invoke(isItemValid, stacks, index, stack);
        return result instanceof Boolean value && value;
    }

    private static Object invoke(Method method, Object target, Object... args) {
        if (method == null) {
            return null;
        }
        try {
            return method.invoke(target, args);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String claimKey(String id, int index) {
        return id + '\0' + index;
    }

    private static boolean isClaimed(String id, int index) {
        return CLAIMED.contains(claimKey(id, index));
    }

    public record CurioSlotRef(String id, int index, ItemStack stack) {
    }

    private record SwapRequest(int inventoryIndex, int progressiveIndex, String curioId, int curioIndex) {
    }

    private record StageCleanup(int progressiveIndex, int stagingIndex) {
    }
}
