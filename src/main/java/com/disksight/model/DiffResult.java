package com.disksight.model;

import java.util.ArrayList;
import java.util.List;

public class DiffResult {
    private String oldSnapshotId;
    private String newSnapshotId;
    private long oldTimestamp;
    private long newTimestamp;
    private List<DiffItem> items;

    public DiffResult() {
        this.items = new ArrayList<>();
    }

    public DiffResult(String oldSnapshotId, String newSnapshotId,
                      long oldTimestamp, long newTimestamp) {
        this.oldSnapshotId = oldSnapshotId;
        this.newSnapshotId = newSnapshotId;
        this.oldTimestamp = oldTimestamp;
        this.newTimestamp = newTimestamp;
        this.items = new ArrayList<>();
    }

    public String getOldSnapshotId() { return oldSnapshotId; }
    public void setOldSnapshotId(String oldSnapshotId) { this.oldSnapshotId = oldSnapshotId; }
    public String getNewSnapshotId() { return newSnapshotId; }
    public void setNewSnapshotId(String newSnapshotId) { this.newSnapshotId = newSnapshotId; }
    public long getOldTimestamp() { return oldTimestamp; }
    public void setOldTimestamp(long oldTimestamp) { this.oldTimestamp = oldTimestamp; }
    public long getNewTimestamp() { return newTimestamp; }
    public void setNewTimestamp(long newTimestamp) { this.newTimestamp = newTimestamp; }
    public List<DiffItem> getItems() { return items; }
    public void setItems(List<DiffItem> items) { this.items = items; }

    public static class DiffItem {
        public enum ChangeType { ADDED, REMOVED, GREW, SHRUNK }

        private String path;
        private String name;
        private ChangeType changeType;
        private long oldSize;
        private long newSize;
        private long sizeDelta;
        private long modifiedTime;

        public DiffItem() {}

        public DiffItem(String path, String name, ChangeType changeType,
                        long oldSize, long newSize, long modifiedTime) {
            this.path = path;
            this.name = name;
            this.changeType = changeType;
            this.oldSize = oldSize;
            this.newSize = newSize;
            this.sizeDelta = newSize - oldSize;
            this.modifiedTime = modifiedTime;
        }

        public String getPath() { return path; }
        public void setPath(String path) { this.path = path; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public ChangeType getChangeType() { return changeType; }
        public void setChangeType(ChangeType changeType) { this.changeType = changeType; }
        public long getOldSize() { return oldSize; }
        public void setOldSize(long oldSize) { this.oldSize = oldSize; }
        public long getNewSize() { return newSize; }
        public void setNewSize(long newSize) { this.newSize = newSize; }
        public long getSizeDelta() { return sizeDelta; }
        public void setSizeDelta(long sizeDelta) { this.sizeDelta = sizeDelta; }
        public long getModifiedTime() { return modifiedTime; }
        public void setModifiedTime(long modifiedTime) { this.modifiedTime = modifiedTime; }
    }
}
