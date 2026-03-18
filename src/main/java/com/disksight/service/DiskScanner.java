package com.disksight.service;

import com.disksight.model.DirEntry;
import com.disksight.model.DiskInfo;
import com.disksight.model.FileEntry;
import javafx.concurrent.Task;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class DiskScanner {

    public List<DiskInfo> getAllDisks() {
        List<DiskInfo> disks = new ArrayList<>();
        for (File root : File.listRoots()) {
            long total = root.getTotalSpace();
            long free = root.getFreeSpace();
            long used = total - free;
            if (total > 0) {
                disks.add(new DiskInfo(root.getAbsolutePath(), total, used, free));
            }
        }
        return disks;
    }

    public Task<List<DirEntry>> scanTopDirsTask(Path root) {
        return new Task<List<DirEntry>>() {
            @Override
            protected List<DirEntry> call() throws Exception {
                updateMessage("正在扫描 " + root + " ...");
                List<DirEntry> entries = new ArrayList<>();
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(root)) {
                    List<Path> paths = new ArrayList<>();
                    for (Path p : stream) paths.add(p);

                    int total = paths.size();
                    int done = 0;
                    for (Path p : paths) {
                        if (isCancelled()) break;
                        try {
                            String name = p.getFileName() != null ? p.getFileName().toString() : p.toString();
                            updateMessage("正在扫描: " + name);

                            BasicFileAttributes attrs = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                            long ctime = attrs.creationTime().toMillis();
                            long mtime = attrs.lastModifiedTime().toMillis();

                            if (attrs.isDirectory()) {
                                long[] result = calcDirSize(p, this);
                                entries.add(new DirEntry(name, p.toString(), result[0], (int) result[1], ctime, mtime, true));
                            } else {
                                entries.add(new DirEntry(name, p.toString(), attrs.size(), 1, ctime, mtime, false));
                            }
                        } catch (AccessDeniedException | NoSuchFileException e) {
                            // skip inaccessible
                        }
                        done++;
                        updateProgress(done, total);
                    }
                }
                entries.sort((a, b) -> Long.compare(b.getSize(), a.getSize()));
                return entries;
            }
        };
    }

    public Task<List<DirEntry>> scanSubDirTask(Path dir) {
        return new Task<List<DirEntry>>() {
            @Override
            protected List<DirEntry> call() throws Exception {
                List<DirEntry> entries = new ArrayList<>();
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
                    for (Path p : stream) {
                        if (isCancelled()) break;
                        try {
                            String name = p.getFileName() != null ? p.getFileName().toString() : p.toString();
                            BasicFileAttributes attrs = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                            long ctime = attrs.creationTime().toMillis();
                            long mtime = attrs.lastModifiedTime().toMillis();

                            if (attrs.isDirectory()) {
                                long[] result = calcDirSize(p, this);
                                entries.add(new DirEntry(name, p.toString(), result[0], (int) result[1], ctime, mtime, true));
                            } else {
                                entries.add(new DirEntry(name, p.toString(), attrs.size(), 1, ctime, mtime, false));
                            }
                        } catch (AccessDeniedException | NoSuchFileException e) {
                            // skip
                        }
                    }
                } catch (AccessDeniedException | NoSuchFileException e) {
                    // skip
                }
                entries.sort((a, b) -> Long.compare(b.getSize(), a.getSize()));
                return entries;
            }
        };
    }

    public Task<List<FileEntry>> findLargeFilesTask(Path root, long minSize) {
        return new Task<List<FileEntry>>() {
            @Override
            protected List<FileEntry> call() throws Exception {
                List<FileEntry> largeFiles = new ArrayList<>();
                AtomicLong scanned = new AtomicLong(0);
                updateMessage("正在查找大文件...");
                Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                        if (isCancelled()) return FileVisitResult.TERMINATE;
                        long count = scanned.incrementAndGet();
                        if (count % 500 == 0) {
                            updateMessage("已扫描 " + count + " 个文件...");
                        }
                        if (attrs.size() >= minSize) {
                            String name = file.getFileName() != null ? file.getFileName().toString() : file.toString();
                            largeFiles.add(new FileEntry(name, file.toString(), attrs.size(),
                                    attrs.creationTime().toMillis(), attrs.lastModifiedTime().toMillis()));
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException exc) {
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                        if (isCancelled()) return FileVisitResult.TERMINATE;
                        return FileVisitResult.CONTINUE;
                    }
                });
                largeFiles.sort((a, b) -> Long.compare(b.getSize(), a.getSize()));
                return largeFiles;
            }
        };
    }

    private long[] calcDirSize(Path dir, Task<?> task) {
        long[] result = {0, 0}; // [size, fileCount]
        try {
            Files.walkFileTree(dir, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (task.isCancelled()) return FileVisitResult.TERMINATE;
                    result[0] += attrs.size();
                    result[1]++;
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) {
                    if (task.isCancelled()) return FileVisitResult.TERMINATE;
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            // ignore
        }
        return result;
    }
}
