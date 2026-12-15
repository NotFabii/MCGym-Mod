package io.mcgym.mod.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.mcgym.mod.policy.McGymKit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Persistent JSON configuration for MCGym Singleplayer Bots.
 */
public final class McGymConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public String selectedKit = McGymKit.MACE.id;
    public Map<String, String> selectedModels = new HashMap<>();
    public boolean deterministic = false;
    public boolean autoEquipPlayerKit = true;
    public boolean autoRespawnBot = true;
    public boolean showcaseFastShield = true; // 0.5s (10-tick) shield disable for Stun Showcase
    public boolean showHud = true;
    public boolean botPassiveDummy = false;   // Optional: spawn static shield dummy for your own practice
    public String botName = "MCGym_Bot";
    public float arenaHalfSize = 24.0f;
    public int spawnDistance = 28;            // Default +20 blocks further away for comfortable prep time
    public Map<String, Map<String, Integer>> customHotbars = new HashMap<>();

    public McGymKit getKit() {
        return McGymKit.fromId(selectedKit);
    }

    public void setKit(McGymKit kit) {
        this.selectedKit = kit.id;
    }

    public String getModelForKit(McGymKit kit) {
        return selectedModels.getOrDefault(kit.id, kit.defaultModelFile);
    }

    public void setModelForKit(McGymKit kit, String filename) {
        selectedModels.put(kit.id, filename);
    }

    public static McGymConfig load(Path file) {
        if (Files.exists(file)) {
            try {
                McGymConfig cfg = GSON.fromJson(Files.readString(file), McGymConfig.class);
                if (cfg != null) {
                    if (cfg.selectedModels == null) cfg.selectedModels = new HashMap<>();
                    if (cfg.customHotbars == null) cfg.customHotbars = new HashMap<>();
                    if (cfg.spawnDistance < 6 || cfg.spawnDistance > 60) cfg.spawnDistance = 28;
                    if (cfg.botName == null || cfg.botName.isBlank()) cfg.botName = "MCGym_Bot";
                    return cfg;
                }
            } catch (Exception ignored) {
            }
        }
        McGymConfig fresh = new McGymConfig();
        fresh.save(file);
        return fresh;
    }

    public void save(Path file) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(this));
        } catch (IOException ignored) {
        }
    }
}
