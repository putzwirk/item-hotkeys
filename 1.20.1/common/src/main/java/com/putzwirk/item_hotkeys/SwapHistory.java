package com.putzwirk.item_hotkeys;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.putzwirk.item_hotkeys.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SwapHistory {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<LinkedHashMap<String, LinkedHashMap<String, SwapRecord>>>() {
    }.getType();
    private static SwapHistory instance;

    private final LinkedHashMap<String, LinkedHashMap<String, SwapRecord>> contexts = new LinkedHashMap<>();
    private final Path file;

    private SwapHistory(Path file) {
        this.file = file;
        load();
    }

    public static SwapHistory get() {
        if (instance == null) {
            instance = new SwapHistory(Services.PLATFORM.getConfigDir().resolve(Constants.MOD_ID + "_swaps.json"));
        }
        return instance;
    }

    public Map<String, SwapRecord> recordsFor(String context) {
        LinkedHashMap<String, SwapRecord> records = contexts.get(context);
        return records == null ? Map.of() : new LinkedHashMap<>(records);
    }

    public void put(String context, String bindingKey, SwapRecord record) {
        contexts.computeIfAbsent(context, ignored -> new LinkedHashMap<>()).put(bindingKey, record);
        save();
    }

    public void remove(String context, String bindingKey) {
        LinkedHashMap<String, SwapRecord> records = contexts.get(context);
        if (records == null || records.remove(bindingKey) == null) {
            return;
        }
        if (records.isEmpty()) {
            contexts.remove(context);
        }
        save();
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            Map<String, LinkedHashMap<String, SwapRecord>> raw = GSON.fromJson(reader, MAP_TYPE);
            if (raw == null) {
                return;
            }
            for (Map.Entry<String, LinkedHashMap<String, SwapRecord>> contextEntry : raw.entrySet()) {
                if (contextEntry.getKey() == null || contextEntry.getValue() == null) {
                    continue;
                }
                LinkedHashMap<String, SwapRecord> records = new LinkedHashMap<>();
                for (Map.Entry<String, SwapRecord> entry : contextEntry.getValue().entrySet()) {
                    SwapRecord record = entry.getValue();
                    if (entry.getKey() != null && record != null && record.type != null) {
                        records.put(entry.getKey(), record);
                    }
                }
                if (!records.isEmpty()) {
                    contexts.put(contextEntry.getKey(), records);
                }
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
                writer.write(GSON.toJson(contexts, MAP_TYPE));
            }
        } catch (IOException e) {
            Constants.LOG.warn("Failed to write {}", file, e);
        }
    }

    public static final class SwapRecord {
        public String type;
        public int slotIndex;
        public boolean progressive;
        public String previous;
        public String equipmentSlot;
        public int blockSlot;
        public String curioId;
        public int curioIndex;
    }
}
