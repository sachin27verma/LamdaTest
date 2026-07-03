package com.aiframework.memory;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Component
public class JsonFileMemoryStore implements MemoryStore {

    private static final TypeReference<List<MemoryEntry>> LIST_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;
    private final File storeFile;
    private final Map<String, MemoryEntry> cache = new ConcurrentHashMap<>();

    public JsonFileMemoryStore(
            @Qualifier("objectMapper") ObjectMapper objectMapper,
            @Value("${framework.memory.file-path:target/ai-memory.json}") String filePath) {
        this.objectMapper = objectMapper;
        this.storeFile = new File(filePath);
    }

    @PostConstruct
    public void load() {
        if (!storeFile.exists()) {
            storeFile.getParentFile().mkdirs();
            log.info("Memory store not found — starting fresh at {}", storeFile.getAbsolutePath());
            return;
        }
        try {
            List<MemoryEntry> entries = objectMapper.readValue(storeFile, LIST_TYPE);
            entries.forEach(e -> cache.put(e.getId(), e));
            log.info("Loaded {} memory entries from {}", cache.size(), storeFile.getAbsolutePath());
        } catch (IOException e) {
            log.warn("Failed to load memory store — starting fresh: {}", e.getMessage());
        }
    }

    @Override
    public synchronized void save(MemoryEntry entry) {
        if (entry.getId() == null) {
            entry.setId(UUID.randomUUID().toString());
        }
        if (entry.getCreatedAt() == null) {
            entry.setCreatedAt(Instant.now());
        }
        cache.put(entry.getId(), entry);
        persist();
    }

    @Override
    public Optional<MemoryEntry> findById(String id) {
        return Optional.ofNullable(cache.get(id));
    }

    @Override
    public List<MemoryEntry> findByType(MemoryEntry.MemoryType type) {
        return cache.values().stream()
                .filter(e -> e.getType() == type)
                .sorted(Comparator.comparing(MemoryEntry::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public List<MemoryEntry> findSimilar(String key, MemoryEntry.MemoryType type, int limit) {
        if (key == null) return List.of();
        String normalizedKey = key.toLowerCase();
        return cache.values().stream()
                .filter(e -> e.getType() == type)
                .filter(e -> e.getKey() != null &&
                        (e.getKey().toLowerCase().contains(normalizedKey) ||
                         normalizedKey.contains(e.getKey().toLowerCase()) ||
                         StringUtils.getJaroWinklerDistance(e.getKey().toLowerCase(), normalizedKey) > 0.85))
                .sorted(Comparator.comparingDouble(MemoryEntry::getConfidenceScore).reversed()
                        .thenComparingInt(MemoryEntry::getUseCount).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }

    @Override
    public List<MemoryEntry> findByModule(String moduleName) {
        return cache.values().stream()
                .filter(e -> moduleName.equalsIgnoreCase(e.getModuleName()))
                .sorted(Comparator.comparing(MemoryEntry::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public List<MemoryEntry> findFlakyTests() {
        return findByType(MemoryEntry.MemoryType.FLAKY_TEST);
    }

    @Override
    public synchronized void markValidated(String id, boolean validated) {
        MemoryEntry entry = cache.get(id);
        if (entry != null) {
            entry.setValidated(validated);
            persist();
        }
    }

    @Override
    public synchronized void incrementUseCount(String id) {
        MemoryEntry entry = cache.get(id);
        if (entry != null) {
            entry.setUseCount(entry.getUseCount() + 1);
            entry.setLastUsedAt(Instant.now());
            persist();
        }
    }

    @Override
    public synchronized void deleteById(String id) {
        cache.remove(id);
        persist();
    }

    private void persist() {
        try {
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(storeFile, new ArrayList<>(cache.values()));
        } catch (IOException e) {
            log.error("Failed to persist memory store", e);
        }
    }
}
