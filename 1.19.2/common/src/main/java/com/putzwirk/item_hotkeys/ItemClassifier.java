package com.putzwirk.item_hotkeys;

import com.google.common.collect.Multimap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.block.Blocks;

import java.lang.reflect.Method;
import java.util.Map;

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
        Item item = stack.getItem();
        if (item instanceof SwordItem || item instanceof DiggerItem || item instanceof TieredItem
                || item instanceof TridentItem || item instanceof ProjectileWeaponItem || item instanceof ShearsItem) {
            return true;
        }
        if (stack.getDestroySpeed(Blocks.STONE.defaultBlockState()) > 1.0F) {
            return true;
        }
        Multimap<Attribute, AttributeModifier> modifiers = stack.getAttributeModifiers(EquipmentSlot.MAINHAND);
        for (Map.Entry<Attribute, AttributeModifier> entry : modifiers.entries()) {
            if (entry.getKey() == Attributes.ATTACK_DAMAGE && entry.getValue().getAmount() > 0.0) {
                return true;
            }
        }
        return false;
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
        if (item instanceof CrossbowItem && CrossbowItem.isCharged(stack)) {
            return true;
        }
        if (stack.getTag() != null && stack.getTag().contains("ChargedProjectiles")) {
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
        Item item = stack.getItem();
        if (item instanceof ArmorItem armor) {
            EquipmentSlot slot = armor.getSlot();
            return slot.getType() == EquipmentSlot.Type.ARMOR ? slot : null;
        }
        if (item instanceof ElytraItem) {
            return EquipmentSlot.CHEST;
        }
        return null;
    }
}
