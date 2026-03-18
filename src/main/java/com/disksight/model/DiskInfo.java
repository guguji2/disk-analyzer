package com.disksight.model;

public class DiskInfo {
    private String root;
    private long totalSpace;
    private long usedSpace;
    private long freeSpace;
    private double usagePercent;

    public DiskInfo() {}

    public DiskInfo(String root, long totalSpace, long usedSpace, long freeSpace) {
        this.root = root;
        this.totalSpace = totalSpace;
        this.usedSpace = usedSpace;
        this.freeSpace = freeSpace;
        this.usagePercent = totalSpace > 0 ? (double) usedSpace / totalSpace * 100 : 0;
    }

    public String getRoot() { return root; }
    public void setRoot(String root) { this.root = root; }
    public long getTotalSpace() { return totalSpace; }
    public void setTotalSpace(long totalSpace) { this.totalSpace = totalSpace; }
    public long getUsedSpace() { return usedSpace; }
    public void setUsedSpace(long usedSpace) { this.usedSpace = usedSpace; }
    public long getFreeSpace() { return freeSpace; }
    public void setFreeSpace(long freeSpace) { this.freeSpace = freeSpace; }
    public double getUsagePercent() { return usagePercent; }
    public void setUsagePercent(double usagePercent) { this.usagePercent = usagePercent; }
}
