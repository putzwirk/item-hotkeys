package com.putzwirk.item_hotkeys;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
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
        DataComponentPatch patch = identityPatch(stack);
        if (patch.isEmpty()) {
            return id.toString();
        }
        return id + "#" + encode(patch);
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
            return identityPatch(stack).isEmpty();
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

    private static DataComponentPatch identityPatch(ItemStack stack) {
        return stack.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE);
    }

    private static String encode(DataComponentPatch patch) {
        try {
            Minecraft mc = Minecraft.getInstance();
            RegistryAccess access = mc.level != null ? mc.level.registryAccess() : RegistryAccess.EMPTY;
            DynamicOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, access);
            return DataComponentPatch.CODEC.encodeStart(ops, patch)
                    .result()
                    .map(ItemKeys::canonical)
                    .orElseGet(patch::toString);
        } catch (Exception e) {
            return patch.toString();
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
