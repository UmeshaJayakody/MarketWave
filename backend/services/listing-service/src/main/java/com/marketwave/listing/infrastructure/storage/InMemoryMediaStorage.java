package com.marketwave.listing.infrastructure.storage;

import com.marketwave.listing.application.port.MediaStorage;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Storage kept in memory, for tests and demos without object storage ({@code marketwave.media.storage=memory}). */
public class InMemoryMediaStorage implements MediaStorage {

    private record Blob(byte[] content, String contentType) {
    }

    private final Map<String, Blob> objects = new ConcurrentHashMap<>();

    @Override
    public PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor) {
        return new PresignedUpload("memory://" + key, Map.of("Content-Type", contentType), Instant.now().plus(validFor));
    }

    @Override
    public Optional<StoredObject> stat(String key) {
        return Optional.ofNullable(objects.get(key)).map(blob -> new StoredObject(blob.content().length, blob.contentType()));
    }

    @Override
    public byte[] read(String key) {
        Blob blob = objects.get(key);
        if (blob == null) {
            throw new IllegalArgumentException("No object " + key);
        }
        return blob.content();
    }

    @Override
    public void write(String key, byte[] content, String contentType) {
        objects.put(key, new Blob(content.clone(), contentType));
    }

    @Override
    public void delete(Collection<String> keys) {
        keys.forEach(objects::remove);
    }

    public boolean contains(String key) {
        return objects.containsKey(key);
    }
}
