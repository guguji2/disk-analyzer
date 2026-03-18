package com.disksight.model;

public class FileEntry {
    private String name;
    private String path;
    private long size;
    private long creationTime;
    private long modifiedTime;
    private String extension;

    public FileEntry() {}

    public FileEntry(String name, String path, long size,
                     long creationTime, long modifiedTime) {
        this.name = name;
        this.path = path;
        this.size = size;
        this.creationTime = creationTime;
        this.modifiedTime = modifiedTime;
        int dot = name.lastIndexOf('.');
        this.extension = dot >= 0 ? name.substring(dot + 1).toLowerCase() : "";
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }
    public long getCreationTime() { return creationTime; }
    public void setCreationTime(long creationTime) { this.creationTime = creationTime; }
    public long getModifiedTime() { return modifiedTime; }
    public void setModifiedTime(long modifiedTime) { this.modifiedTime = modifiedTime; }
    public String getExtension() { return extension; }
    public void setExtension(String extension) { this.extension = extension; }
}
