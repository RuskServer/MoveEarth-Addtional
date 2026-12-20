package com.ruskserver.moveearth_addtional.client.flight;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

/** One local library per editor. Display names are never interpreted as file paths. */
final class DesignPresets<T> {
    static final int NAME_LENGTH = 32;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    private final Class<T> type;

    DesignPresets(Path file, Class<T> type) {
        this.file = file;
        this.type = type;
    }

    private static boolean valid(String name) {
        return !name.isBlank() && name.length() <= NAME_LENGTH && name.equals(name.strip())
                && name.chars().noneMatch(Character::isISOControl);
    }

    Map<String,T> read() throws IOException {
        var entries = new LinkedHashMap<String,T>();
        if (Files.notExists(file)) return entries;
        try (var reader = Files.newBufferedReader(file)) {
            var root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.get("version").getAsInt() != 1) throw new IOException("Unknown preset format");
            for (var entry : root.getAsJsonObject("entries").entrySet()) {
                T value = JSON.fromJson(entry.getValue(), type);
                if (value == null || !valid(entry.getKey())) throw new IOException("Invalid preset");
                entries.put(entry.getKey(),value);
            }
            return entries;
        } catch (RuntimeException ex) {
            throw new IOException("Cannot decode design presets",ex);
        }
    }

    void write(String name, T expected, T value) throws IOException {
        if (!valid(name)) throw new IOException("Invalid preset name");
        var entries = read();
        if (!java.util.Objects.equals(entries.get(name), expected)) throw new IOException("Preset changed");
        if (value == null) entries.remove(name);
        else entries.put(name,value);
        var root = new JsonObject();
        root.addProperty("version",1);
        root.add("entries",JSON.toJsonTree(entries));
        Files.createDirectories(file.getParent());
        var tmp = Files.createTempFile(file.getParent(),"design-", ".tmp");
        try {
            Files.writeString(tmp,JSON.toJson(root));
            Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
