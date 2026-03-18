package com.disksight.service;

import javafx.concurrent.Task;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

public class WasteDetector {

    public static class WasteItem {
        private final String category;
        private final String path;
        private final long size;

        public WasteItem(String category, String path, long size) {
            this.category = category;
            this.path = path;
            this.size = size;
        }

        public String getCategory() { return category; }
        public String getPath() { return path; }
        public long getSize() { return size; }
    }

    private final List<Map.Entry<String, String>> knownPaths = new ArrayList<>();

    public WasteDetector() {
        String userHome = System.getProperty("user.home");
        String temp = System.getenv("TEMP");
        String localAppData = System.getenv("LOCALAPPDATA");

        if (temp != null) {
            knownPaths.add(Map.entry("系统临时文件", temp));
        }
        knownPaths.add(Map.entry("系统临时文件", "C:\\Windows\\Temp"));
        knownPaths.add(Map.entry("Windows 更新缓存", "C:\\Windows\\SoftwareDistribution\\Download"));
        knownPaths.add(Map.entry("回收站", "C:\\$Recycle.Bin"));

        if (localAppData != null) {
            knownPaths.add(Map.entry("浏览器缓存 (Chrome)", localAppData + "\\Google\\Chrome\\User Data\\Default\\Cache"));
            knownPaths.add(Map.entry("浏览器缓存 (Edge)", localAppData + "\\Microsoft\\Edge\\User Data\\Default\\Cache"));
        }

        knownPaths.add(Map.entry("npm 缓存", userHome + "\\.npm"));
        knownPaths.add(Map.entry("npm 缓存 (AppData)", userHome + "\\AppData\\Roaming\\npm-cache"));
        knownPaths.add(Map.entry("pip 缓存", userHome + "\\AppData\\Local\\pip\\cache"));
        knownPaths.add(Map.entry("Maven 本地仓库", userHome + "\\.m2\\repository"));
        knownPaths.add(Map.entry("Gradle 缓存", userHome + "\\.gradle\\caches"));
        knownPaths.add(Map.entry("NuGet 缓存", userHome + "\\.nuget\\packages"));
        knownPaths.add(Map.entry("Docker 数据", "C:\\ProgramData\\DockerDesktop"));
        knownPaths.add(Map.entry("Windows 休眠文件", "C:\\hiberfil.sys"));
        knownPaths.add(Map.entry("Windows 页面文件", "C:\\pagefile.sys"));
    }

    public Task<List<WasteItem>> detectTask() {
        return new Task<List<WasteItem>>() {
            @Override
            protected List<WasteItem> call() {
                List<WasteItem> results = new ArrayList<>();
                int total = knownPaths.size();
                int done = 0;

                for (Map.Entry<String, String> entry : knownPaths) {
                    if (isCancelled()) break;
                    String category = entry.getKey();
                    Path path = Paths.get(entry.getValue());
                    updateMessage("检查: " + category);

                    if (Files.exists(path)) {
                        long size;
                        if (Files.isRegularFile(path)) {
                            try {
                                size = Files.size(path);
                            } catch (IOException e) {
                                size = 0;
                            }
                        } else {
                            size = calcSize(path);
                        }
                        if (size > 0) {
                            results.add(new WasteItem(category, path.toString(), size));
                        }
                    }
                    done++;
                    updateProgress(done, total);
                }

                results.sort((a, b) -> Long.compare(b.getSize(), a.getSize()));
                return results;
            }
        };
    }

    private long calcSize(Path dir) {
        AtomicLong size = new AtomicLong(0);
        try {
            Files.walkFileTree(dir, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    size.addAndGet(attrs.size());
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            // ignore
        }
        return size.get();
    }
}
