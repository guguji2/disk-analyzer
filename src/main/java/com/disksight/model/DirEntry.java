package com.disksight.model;

import java.util.ArrayList;
import java.util.List;

public class DirEntry {
    private String name;
    private String path;
    private long size;
    private int fileCount;
    private long creationTime;
    private long modifiedTime;
    private boolean directory;
    private List<DirEntry> children;

    public DirEntry() {
        this.children = new ArrayList<>();
    }

    public DirEntry(String name, String path, long size, int fileCount,
                    long creationTime, long modifiedTime, boolean directory) {
        this.name = name;
        this.path = path;
        this.size = size;
        this.fileCount = fileCount;
        this.creationTime = creationTime;
        this.modifiedTime = modifiedTime;
        this.directory = directory;
        this.children = new ArrayList<>();
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }
    public int getFileCount() { return fileCount; }
    public void setFileCount(int fileCount) { this.fileCount = fileCount; }
    public long getCreationTime() { return creationTime; }
    public void setCreationTime(long creationTime) { this.creationTime = creationTime; }
    public long getModifiedTime() { return modifiedTime; }
    public void setModifiedTime(long modifiedTime) { this.modifiedTime = modifiedTime; }
    public boolean isDirectory() { return directory; }
    public void setDirectory(boolean directory) { this.directory = directory; }
    public List<DirEntry> getChildren() { return children; }
    public void setChildren(List<DirEntry> children) { this.children = children; }
}
