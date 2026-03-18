package com.disksight.model;

import java.util.ArrayList;
import java.util.List;

public class Snapshot {
    private String id;
    private long timestamp;
    private String diskRoot;
    private List<DirEntry> entries;
    private long totalScanned;

    public Snapshot() {
        this.entries = new ArrayList<>();
    }

    public Snapshot(String id, long timestamp, String diskRoot, List<DirEntry> entries) {
        this.id = id;
        this.timestamp = timestamp;
        this.diskRoot = diskRoot;
        this.entries = entries != null ? entries : new ArrayList<>();
        this.totalScanned = entries != null ? entries.stream().mapToLong(DirEntry::getSize).sum() : 0;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    public String getDiskRoot() { return diskRoot; }
    public void setDiskRoot(String diskRoot) { this.diskRoot = diskRoot; }
    public List<DirEntry> getEntries() { return entries; }
    public void setEntries(List<DirEntry> entries) { this.entries = entries; }
    public long getTotalScanned() { return totalScanned; }
    public void setTotalScanned(long totalScanned) { this.totalScanned = totalScanned; }
}
