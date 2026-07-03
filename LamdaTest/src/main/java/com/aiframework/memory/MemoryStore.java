package com.aiframework.memory;

import java.util.List;
import java.util.Optional;

public interface MemoryStore {

    void save(MemoryEntry entry);

    Optional<MemoryEntry> findById(String id);

    List<MemoryEntry> findByType(MemoryEntry.MemoryType type);

    List<MemoryEntry> findSimilar(String key, MemoryEntry.MemoryType type, int limit);

    List<MemoryEntry> findByModule(String moduleName);

    List<MemoryEntry> findFlakyTests();

    void markValidated(String id, boolean validated);

    void incrementUseCount(String id);

    void deleteById(String id);
}
