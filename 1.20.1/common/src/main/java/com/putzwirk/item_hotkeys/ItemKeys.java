package com.putzwirk.item_hotkeys;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

public final class ItemKeys {

    private ItemKeys() {
    }

    public static String keyFor(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        CompoundTag tag = identityTag(stack);
        if (tag == null) {
            return id.toString();
        }
        return id + "#" + encode(tag);
    }

    public static boolean matchesKey(ItemStack stack, String bindingKey) {
        if (stack.isEmpty() || bindingKey == null) {
            return false;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (!bindingKey.startsWith(id)) {
            return false;
        }
        if (bindingKey.length() == id.length()) {
            return identityTag(stack) == null;
        }
        if (bindingKey.charAt(id.length()) != '#') {
            return false;
        }
        return bindingKey.equals(keyFor(stack));
    }

    public static Item itemFor(String bindingKey) {
        ResourceLocation id = itemId(bindingKey);
        return id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
    }

    public static ResourceLocation itemId(String bindingKey) {
        if (bindingKey == null || bindingKey.isEmpty()) {
            return null;
        }
        int split = bindingKey.indexOf('#');
        String id = split >= 0 ? bindingKey.substring(0, split) : bindingKey;
        return ResourceLocation.tryParse(id);
    }

    private static CompoundTag identityTag(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return null;
        }
        CompoundTag copy = tag.copy();
        copy.remove("Damage");
        return copy.isEmpty() ? null : copy;
    }

    private static String encode(CompoundTag tag) {
        try {
            JsonElement json = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag);
            return canonical(json);
        } catch (Exception e) {
            return tag.toString();
        }
    }

    private static String canonical(JsonElement element) {
        return sort(element).toString();
    }

    private static JsonElement sort(JsonElement element) {
        if (element.isJsonObject()) {
            JsonObject source = element.getAsJsonObject();
            JsonObject result = new JsonObject();
            source.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(entry -> result.add(entry.getKey(), sort(entry.getValue())));
            return result;
        }
        if (element.isJsonArray()) {
            JsonArray source = element.getAsJsonArray();
            JsonArray result = new JsonArray();
            for (JsonElement item : source) {
                result.add(sort(item));
            }
            return result;
        }
        return element;
    }
}
