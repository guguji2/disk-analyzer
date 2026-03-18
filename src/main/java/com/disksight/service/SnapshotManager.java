package com.disksight.service;

import com.disksight.model.Snapshot;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class SnapshotManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path dataDir;

    public SnapshotManager() {
        this.dataDir = Paths.get(System.getProperty("user.home"), "DiskSight", "data");
        try {
            Files.createDirectories(dataDir);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void saveSnapshot(Snapshot snapshot) throws IOException {
        String filename = snapshot.getId() + ".json";
        Path file = dataDir.resolve(filename);
        String json = GSON.toJson(snapshot);
        Files.writeString(file, json, StandardCharsets.UTF_8);
    }

    public Snapshot loadSnapshot(Path file) throws IOException {
        String json = Files.readString(file, StandardCharsets.UTF_8);
        return GSON.fromJson(json, Snapshot.class);
    }

    public List<Snapshot> listSnapshots() {
        List<Snapshot> snapshots = new ArrayList<>();
        try (Stream<Path> files = Files.list(dataDir)) {
            files.filter(p -> p.toString().endsWith(".json"))
                    .sorted(Comparator.comparing(Path::getFileName).reversed())
                    .forEach(p -> {
                        try {
                            snapshots.add(loadSnapshot(p));
                        } catch (IOException e) {
                            // skip corrupt files
                        }
                    });
        } catch (IOException e) {
            // dir doesn't exist yet
        }
        return snapshots;
    }

    public void autoCleanup(int keepDays) {
        long cutoff = Instant.now().minus(keepDays, ChronoUnit.DAYS).toEpochMilli();
        try (Stream<Path> files = Files.list(dataDir)) {
            files.filter(p -> p.toString().endsWith(".json"))
                    .forEach(p -> {
                        try {
                            Snapshot s = loadSnapshot(p);
                            if (s.getTimestamp() < cutoff) {
                                Files.deleteIfExists(p);
                            }
                        } catch (IOException e) {
                            // ignore
                        }
                    });
        } catch (IOException e) {
            // ignore
        }
    }

    public Path getDataDir() {
        return dataDir;
    }
}
