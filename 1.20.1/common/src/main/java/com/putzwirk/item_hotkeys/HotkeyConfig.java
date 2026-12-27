package com.putzwirk.item_hotkeys;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.putzwirk.item_hotkeys.platform.Services;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class HotkeyConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<LinkedHashMap<String, Integer>>() {
    }.getType();
    private static HotkeyConfig instance;

    private final LinkedHashMap<String, Integer> bindings = new LinkedHashMap<>();
    private final Path file;

    private HotkeyConfig(Path file) {
        this.file = file;
        load();
    }

    public static HotkeyConfig get() {
        if (instance == null) {
            instance = new HotkeyConfig(Services.PLATFORM.getConfigDir().resolve(Constants.MOD_ID + ".json"));
        }
        return instance;
    }

    public Integer keyFor(ItemStack stack) {
        if (stack.isEmpty() || bindings.isEmpty()) {
            return null;
        }
        return bindings.get(ItemKeys.keyFor(stack));
    }

    public String bindingFor(int key) {
        if (bindings.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, Integer> entry : bindings.entrySet()) {
            if (entry.getValue().intValue() == key) {
                return entry.getKey();
            }
        }
        return null;
    }

    public Set<Map.Entry<String, Integer>> entries() {
        return bindings.entrySet();
    }

    public ToggleResult toggle(String bindingKey, int key) {
        Integer existing = bindings.get(bindingKey);
        if (existing != null && existing.intValue() == key) {
            bindings.remove(bindingKey);
            save();
            return new ToggleResult(false, null);
        }
        String replaced = null;
        var iterator = bindings.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Integer> entry = iterator.next();
            if (entry.getValue().intValue() == key && !canShareKey(bindingKey, entry.getKey())) {
                if (replaced == null) {
                    replaced = entry.getKey();
                }
                iterator.remove();
            }
        }
        bindings.put(bindingKey, key);
        save();
        return new ToggleResult(true, replaced);
    }

    private static boolean canShareKey(String first, String second) {
        EquipmentSlot firstSlot = armorSlot(first);
        EquipmentSlot secondSlot = armorSlot(second);
        if (firstSlot != null && secondSlot != null && firstSlot != secondSlot) {
            return true;
        }
        return isCurioKey(first) && isCurioKey(second);
    }

    private static boolean isCurioKey(String bindingKey) {
        Item item = ItemKeys.itemFor(bindingKey);
        return item != null && AccessoryCompat.isAccessory(item.getDefaultInstance());
    }

    private static EquipmentSlot armorSlot(String bindingKey) {
        Item item = ItemKeys.itemFor(bindingKey);
        return item == null ? null : ItemClassifier.equipmentSlot(item.getDefaultInstance());
    }

    public boolean unbind(String bindingKey) {
        if (bindingKey == null || bindings.remove(bindingKey) == null) {
            return false;
        }
        save();
        return true;
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            Map<String, Integer> raw = GSON.fromJson(reader, MAP_TYPE);
            if (raw == null) {
                return;
            }
            for (Map.Entry<String, Integer> entry : raw.entrySet()) {
                String bindingKey = entry.getKey();
                Integer key = entry.getValue();
                if (bindingKey == null || ItemKeys.itemId(bindingKey) == null || key == null || !KeyLabels.isBindableCode(key)) {
                    continue;
                }
                bindings.entrySet().removeIf(existing -> existing.getValue().intValue() == key && !canShareKey(bindingKey, existing.getKey()));
                bindings.put(bindingKey, key);
            }
        } catch (Exception e) {
            Constants.LOG.warn("Failed to read {}", file, e);
        }
    }

    private void save() {
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(file)) {
                writer.write(GSON.toJson(bindings, MAP_TYPE));
            }
        } catch (IOException e) {
            Constants.LOG.warn("Failed to write {}", file, e);
        }
    }

    public record ToggleResult(boolean bound, String replaced) {
    }
}
