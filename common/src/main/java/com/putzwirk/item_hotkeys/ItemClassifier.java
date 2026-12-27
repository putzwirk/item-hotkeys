package com.putzwirk.item_hotkeys;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.lang.reflect.Method;

public final class ItemClassifier {

    private static final String SIMPLY_SWORDS_TWO_HANDED = "net.sweenus.simplyswords.item.interfaces.TwoHandedWeapon";
    private static final Method BETTER_COMBAT_GET_ATTRIBUTES;
    private static final Method BETTER_COMBAT_IS_TWO_HANDED;

    static {
        Method getAttributes = null;
        Method isTwoHanded = null;
        try {
            Class<?> registry = Class.forName("net.bettercombat.logic.WeaponRegistry");
            getAttributes = registry.getMethod("getAttributes", ItemStack.class);
            Class<?> attributes = Class.forName("net.bettercombat.api.WeaponAttributes");
            isTwoHanded = attributes.getMethod("isTwoHanded");
        } catch (Throwable ignored) {
            getAttributes = null;
            isTwoHanded = null;
        }
        BETTER_COMBAT_GET_ATTRIBUTES = getAttributes;
        BETTER_COMBAT_IS_TWO_HANDED = isTwoHanded;
    }

    private ItemClassifier() {
    }

    public static boolean isTwoHanded(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (implementsInterface(stack.getItem().getClass(), SIMPLY_SWORDS_TWO_HANDED)) {
            return true;
        }
        if (BETTER_COMBAT_GET_ATTRIBUTES != null && BETTER_COMBAT_IS_TWO_HANDED != null) {
            try {
                Object attributes = BETTER_COMBAT_GET_ATTRIBUTES.invoke(null, stack);
                if (attributes != null) {
                    Object result = BETTER_COMBAT_IS_TWO_HANDED.invoke(attributes);
                    return Boolean.TRUE.equals(result);
                }
            } catch (Throwable ignored) {
                return false;
            }
        }
        return false;
    }

    private static boolean implementsInterface(Class<?> type, String interfaceName) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Class<?> iface : current.getInterfaces()) {
                if (interfaceName.equals(iface.getName())) {
                    return true;
                }
                if (implementsInterface(iface, interfaceName)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean usesMainHand(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.has(DataComponents.TOOL)) {
            return true;
        }
        Item item = stack.getItem();
        if (item instanceof SwordItem || item instanceof DiggerItem || item instanceof MaceItem
                || item instanceof TridentItem || item instanceof ProjectileWeaponItem || item instanceof ShearsItem) {
            return true;
        }
        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        boolean[] attacks = {false};
        modifiers.forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE) && modifier.amount() > 0.0) {
                attacks[0] = true;
            }
        });
        return attacks[0];
    }

    public static boolean isSwapOnly(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem;
    }

    public static boolean isRangedWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof ProjectileWeaponItem) {
            return true;
        }
        if (stack.has(DataComponents.CHARGED_PROJECTILES)) {
            return true;
        }
        UseAnim animation = stack.getUseAnimation();
        if (animation == UseAnim.BOW || animation == UseAnim.CROSSBOW) {
            return true;
        }
        for (Class<?> type = item.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            String name = type.getSimpleName().toLowerCase();
            if (name.contains("bow") || name.contains("crossbow")) {
                return true;
            }
        }
        return false;
    }

    public static EquipmentSlot equipmentSlot(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Equipable equipable = Equipable.get(stack);
        if (equipable == null) {
            return null;
        }
        EquipmentSlot slot = equipable.getEquipmentSlot();
        return slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR ? slot : null;
    }
}
