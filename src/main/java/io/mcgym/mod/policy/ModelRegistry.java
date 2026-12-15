package io.mcgym.mod.policy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Discovers and caches `.mcgym` neural-network weights from `<gamedir>/config/mcgym/models/`.
 */
public final class ModelRegistry {
    private final Path modelsDir;
    private final List<McGymPolicy.Header> discovered = new ArrayList<>();
    private final Map<Path, McGymPolicy> cache = new HashMap<>();

    public ModelRegistry(Path modelsDir) {
        this.modelsDir = modelsDir;
        try {
            Files.createDirectories(modelsDir);
        } catch (IOException ignored) {
        }
    }

    public Path getModelsDir() {
        return modelsDir;
    }

    public synchronized void scan() {
        discovered.clear();
        try {
            Files.createDirectories(modelsDir);
            try (var stream = Files.list(modelsDir)) {
                stream.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase().endsWith(".mcgym"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase()))
                    .forEach(p -> {
                        try {
                            discovered.add(McGymPolicy.readHeader(p));
                        } catch (IOException ignored) {
                        }
                    });
            }
        } catch (IOException ignored) {
        }
    }

    public synchronized List<McGymPolicy.Header> listAll() {
        if (discovered.isEmpty()) scan();
        return List.copyOf(discovered);
    }

    public synchronized List<McGymPolicy.Header> listForKit(McGymKit kit) {
        if (discovered.isEmpty()) scan();
        List<McGymPolicy.Header> out = new ArrayList<>();
        for (McGymPolicy.Header h : discovered) {
            if (h.kitId() == kit.kitId) {
                out.add(h);
            }
        }
        return out;
    }

    public synchronized McGymPolicy loadForKit(McGymKit kit, String preferredFileName) {
        if (discovered.isEmpty()) scan();
        McGymPolicy.Header match = null;
        if (preferredFileName != null && !preferredFileName.isBlank()) {
            for (McGymPolicy.Header h : discovered) {
                if (h.path().getFileName().toString().equalsIgnoreCase(preferredFileName) && h.kitId() == kit.kitId) {
                    match = h;
                    break;
                }
            }
        }
        if (match == null) {
            for (McGymPolicy.Header h : discovered) {
                if (h.path().getFileName().toString().equalsIgnoreCase(kit.defaultModelFile) && h.kitId() == kit.kitId) {
                    match = h;
                    break;
                }
            }
        }
        if (match == null) {
            for (McGymPolicy.Header h : discovered) {
                if (h.kitId() == kit.kitId) {
                    match = h;
                    break;
                }
            }
        }
        if (match == null) return null;
        return cache.computeIfAbsent(match.path(), p -> {
            try {
                return McGymPolicy.load(p);
            } catch (IOException e) {
                return null;
            }
        });
    }

    public synchronized void clearCache() {
        cache.clear();
        scan();
    }
}
