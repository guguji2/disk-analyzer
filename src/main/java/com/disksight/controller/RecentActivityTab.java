package com.disksight.controller;

import com.disksight.model.DiskInfo;
import com.disksight.service.DiskScanner;
import com.disksight.util.SizeFormatter;
import com.disksight.util.TimeFormatter;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

/**
 * 最近空间占用标签页 — 扫描磁盘，展示最近占用空间的文件，并标注哪些可安全删除。
 */
public class RecentActivityTab {

    private final DiskScanner diskScanner;

    private ComboBox<DiskInfo> diskComboBox;
    private ComboBox<String> timeRangeBox;
    private ComboBox<String> minSizeBox;
    private CheckBox deletableOnlyCheck;
    private Button scanButton;
    private Button cancelButton;
    private TableView<RecentItem> resultTable;
    private ProgressBar progressBar;
    private Label statusLabel;
    private Label summaryLabel;

    private ObservableList<RecentItem> allItems = FXCollections.observableArrayList();
    private FilteredList<RecentItem> filteredItems;
    private Task<?> currentTask;

    // ---- 可删除文件的判定规则 ----

    /** 可安全删除的文件扩展名 → 分类说明 */
    private static final Map<String, String> DELETABLE_EXTENSIONS = new LinkedHashMap<>();
    static {
        // 临时文件
        DELETABLE_EXTENSIONS.put(".tmp", "临时文件");
        DELETABLE_EXTENSIONS.put(".temp", "临时文件");
        DELETABLE_EXTENSIONS.put(".bak", "备份文件");
        DELETABLE_EXTENSIONS.put(".old", "旧版备份");
        DELETABLE_EXTENSIONS.put(".orig", "原始备份");
        DELETABLE_EXTENSIONS.put(".swp", "编辑器临时文件");
        DELETABLE_EXTENSIONS.put(".swo", "编辑器临时文件");
        // 日志
        DELETABLE_EXTENSIONS.put(".log", "日志文件");
        // 编译产物 / 缓存
        DELETABLE_EXTENSIONS.put(".class", "Java 编译产物");
        DELETABLE_EXTENSIONS.put(".o", "C/C++ 编译产物");
        DELETABLE_EXTENSIONS.put(".obj", "编译产物");
        DELETABLE_EXTENSIONS.put(".pyc", "Python 编译缓存");
        DELETABLE_EXTENSIONS.put(".pyo", "Python 编译缓存");
        // 压缩包中的临时解压
        DELETABLE_EXTENSIONS.put(".cache", "缓存文件");
        // 系统缩略图
        DELETABLE_EXTENSIONS.put(".thumbs.db", "Windows 缩略图缓存");
        // 崩溃转储
        DELETABLE_EXTENSIONS.put(".dmp", "崩溃转储文件");
        DELETABLE_EXTENSIONS.put(".mdmp", "小型转储文件");
        DELETABLE_EXTENSIONS.put(".hdmp", "堆转储文件");
    }

    /** 路径中包含这些关键词的文件/目录可安全删除 → 分类说明 */
    private static final String[][] DELETABLE_PATH_KEYWORDS = {
            // 目录名关键词, 分类
            {"\\temp\\", "临时目录"},
            {"\\tmp\\", "临时目录"},
            {"\\cache\\", "缓存目录"},
            {"\\caches\\", "缓存目录"},
            {"\\logs\\", "日志目录"},
            {"\\log\\", "日志目录"},
            {"\\__pycache__\\", "Python 缓存"},
            {"\\node_modules\\", "Node 依赖 (可重装)"},
            {"\\.gradle\\caches\\", "Gradle 缓存"},
            {"\\build\\", "构建产物"},
            {"\\target\\classes\\", "Maven 编译产物"},
            {"\\target\\test-classes\\", "Maven 测试产物"},
            {"\\dist\\", "打包产物"},
            {"\\.cache\\", "应用缓存"},
            {"\\crashdumps\\", "崩溃转储"},
            {"\\crashpad\\", "Chromium 崩溃数据"},
            {"\\code cache\\", "代码缓存"},
            {"\\gpu cache\\", "GPU 缓存"},
            {"\\shader cache\\", "着色器缓存"},
            {"\\shadercache\\", "着色器缓存"},
            {"\\thumbnails\\", "缩略图缓存"},
            {"\\recent\\", "最近文件记录"},
            {"\\softwaredistr", "Windows 更新缓存"},
    };

    /** 特殊文件名 */
    private static final Map<String, String> DELETABLE_FILENAMES = new LinkedHashMap<>();
    static {
        DELETABLE_FILENAMES.put("thumbs.db", "Windows 缩略图缓存");
        DELETABLE_FILENAMES.put("desktop.ini", "文件夹配置 (可再生)");
        DELETABLE_FILENAMES.put(".ds_store", "系统元数据");
        DELETABLE_FILENAMES.put("npm-debug.log", "npm 调试日志");
        DELETABLE_FILENAMES.put("yarn-error.log", "Yarn 错误日志");
        DELETABLE_FILENAMES.put("yarn-debug.log", "Yarn 调试日志");
    }

    public RecentActivityTab(DiskScanner diskScanner) {
        this.diskScanner = diskScanner;
    }

    public Tab createTab() {
        Tab tab = new Tab("最近占用");
        tab.setClosable(false);

        // --- Toolbar ---
        diskComboBox = new ComboBox<>();
        diskComboBox.setPrefWidth(180);
        diskComboBox.setButtonCell(new DiskInfoCell());
        diskComboBox.setCellFactory(p -> new DiskInfoCell());
        List<DiskInfo> disks = diskScanner.getAllDisks();
        diskComboBox.setItems(FXCollections.observableArrayList(disks));
        if (!disks.isEmpty()) diskComboBox.getSelectionModel().selectFirst();

        timeRangeBox = new ComboBox<>(FXCollections.observableArrayList(
                "最近 1 小时", "最近 24 小时", "最近 3 天", "最近 7 天", "最近 30 天"));
        timeRangeBox.getSelectionModel().select(1);
        timeRangeBox.setPrefWidth(130);

        minSizeBox = new ComboBox<>(FXCollections.observableArrayList(
                "不限", "> 1 MB", "> 10 MB", "> 50 MB", "> 100 MB"));
        minSizeBox.getSelectionModel().select(1);
        minSizeBox.setPrefWidth(110);

        deletableOnlyCheck = new CheckBox("仅显示可删除");
        deletableOnlyCheck.setSelected(false);
        deletableOnlyCheck.setOnAction(e -> applyFilter());

        scanButton = new Button("扫描");
        scanButton.setOnAction(e -> startScan());

        cancelButton = new Button("取消");
        cancelButton.setDisable(true);
        cancelButton.setOnAction(e -> cancelScan());

        HBox toolbar = new HBox(10,
                new Label("磁盘:"), diskComboBox,
                new Label("时间:"), timeRangeBox,
                new Label("大小:"), minSizeBox,
                deletableOnlyCheck,
                scanButton, cancelButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(10));

        // --- Summary ---
        summaryLabel = new Label();
        summaryLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #2b2d42;");
        summaryLabel.setPadding(new Insets(0, 10, 0, 10));

        // --- Table ---
        resultTable = buildTable();
        VBox.setVgrow(resultTable, Priority.ALWAYS);

        // --- Status bar ---
        progressBar = new ProgressBar(0);
        progressBar.setPrefWidth(260);
        progressBar.setPrefHeight(18);
        progressBar.setVisible(false);

        statusLabel = new Label("就绪 — 选择磁盘后点击\"扫描\"查看最近占用空间的文件");
        statusLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #666;");

        HBox statusBar = new HBox(12, progressBar, statusLabel);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.setPadding(new Insets(8, 10, 8, 10));

        VBox root = new VBox(toolbar, summaryLabel, resultTable, statusBar);
        tab.setContent(root);
        return tab;
    }

    @SuppressWarnings("unchecked")
    private TableView<RecentItem> buildTable() {
        TableView<RecentItem> table = new TableView<>();
        table.setPlaceholder(new Label("点击\"扫描\"查看最近修改的文件和目录"));

        // 可删除标记列
        TableColumn<RecentItem, String> deletableCol = new TableColumn<>("建议");
        deletableCol.setPrefWidth(100);
        deletableCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().deletable ? "可删除" : ""));
        deletableCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                getStyleClass().removeAll("text-deletable", "text-keep");
                if (empty || value == null || value.isEmpty()) {
                    setText(null);
                    setTooltip(null);
                } else {
                    setText(value);
                    getStyleClass().add("text-deletable");
                    RecentItem item = getTableRow() != null ? getTableRow().getItem() : null;
                    if (item != null && item.deletableReason != null) {
                        setTooltip(new Tooltip(item.deletableReason));
                    }
                }
            }
        });

        // 删除原因列
        TableColumn<RecentItem, String> reasonCol = new TableColumn<>("分类/原因");
        reasonCol.setPrefWidth(140);
        reasonCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().deletableReason != null ? c.getValue().deletableReason : ""));

        TableColumn<RecentItem, String> nameCol = new TableColumn<>("文件名");
        nameCol.setPrefWidth(200);
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().name));

        TableColumn<RecentItem, String> pathCol = new TableColumn<>("路径");
        pathCol.setPrefWidth(300);
        pathCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().path));

        TableColumn<RecentItem, String> sizeCol = new TableColumn<>("大小");
        sizeCol.setPrefWidth(90);
        sizeCol.setCellValueFactory(c -> new SimpleStringProperty(
                SizeFormatter.format(c.getValue().size)));

        TableColumn<RecentItem, String> modifiedCol = new TableColumn<>("修改时间");
        modifiedCol.setPrefWidth(150);
        modifiedCol.setCellValueFactory(c -> new SimpleStringProperty(
                TimeFormatter.format(c.getValue().modifiedTime)));

        TableColumn<RecentItem, String> agoCol = new TableColumn<>("距今");
        agoCol.setPrefWidth(90);
        agoCol.setCellValueFactory(c -> new SimpleStringProperty(
                formatTimeAgo(c.getValue().modifiedTime)));

        table.getColumns().addAll(deletableCol, reasonCol, nameCol, pathCol, sizeCol, modifiedCol, agoCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        // 默认按修改时间倒序
        modifiedCol.setSortType(TableColumn.SortType.DESCENDING);
        table.getSortOrder().add(modifiedCol);

        // 行样式：可删除的行加浅红色背景
        table.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(RecentItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setStyle("");
                } else if (item.deletable) {
                    setStyle("-fx-background-color: #fff3e0;");
                } else {
                    setStyle("");
                }
            }
        });

        return table;
    }

    private void applyFilter() {
        if (filteredItems == null) return;
        boolean deletableOnly = deletableOnlyCheck.isSelected();
        filteredItems.setPredicate(item -> !deletableOnly || item.deletable);
        updateSummary();
    }

    private void updateSummary() {
        long totalCount = allItems.size();
        long totalSize = allItems.stream().mapToLong(i -> i.size).sum();
        long deletableCount = allItems.stream().filter(i -> i.deletable).count();
        long deletableSize = allItems.stream().filter(i -> i.deletable).mapToLong(i -> i.size).sum();

        summaryLabel.setText(String.format(
                "共 %d 项 (%s) | 可删除: %d 项 (%s) — 勾选\"仅显示可删除\"快速筛选",
                totalCount, SizeFormatter.format(totalSize),
                deletableCount, SizeFormatter.format(deletableSize)));
    }

    private void startScan() {
        DiskInfo selected = diskComboBox.getValue();
        if (selected == null) return;

        Path rootPath = Paths.get(selected.getRoot());
        long cutoffMillis = getCutoffMillis();
        long minBytes = getMinBytes();

        scanButton.setDisable(true);
        cancelButton.setDisable(false);
        diskComboBox.setDisable(true);
        progressBar.setVisible(true);
        progressBar.setProgress(-1);
        statusLabel.setText("正在扫描 " + selected.getRoot() + " ...");
        summaryLabel.setText("");
        allItems.clear();

        Task<List<RecentItem>> task = new Task<>() {
            @Override
            protected List<RecentItem> call() throws Exception {
                List<RecentItem> items = new ArrayList<>();
                long[] scanned = {0};

                Files.walkFileTree(rootPath, new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                        if (isCancelled()) return FileVisitResult.TERMINATE;
                        scanned[0]++;
                        if (scanned[0] % 2000 == 0) {
                            updateMessage("已扫描 " + scanned[0] + " 个文件...");
                        }
                        long mtime = attrs.lastModifiedTime().toMillis();
                        if (mtime >= cutoffMillis && attrs.size() >= minBytes) {
                            String name = file.getFileName() != null
                                    ? file.getFileName().toString() : file.toString();
                            String filePath = file.toString();
                            String[] dr = classifyDeletable(name, filePath);
                            items.add(new RecentItem(name, filePath,
                                    attrs.size(), mtime, false,
                                    dr != null, dr != null ? dr[0] : null));
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                        if (isCancelled()) return FileVisitResult.TERMINATE;
                        String dirName = dir.getFileName() != null
                                ? dir.getFileName().toString().toLowerCase() : "";
                        if (dirName.equals("$recycle.bin") || dirName.equals("system volume information")) {
                            return FileVisitResult.SKIP_SUBTREE;
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException exc) {
                        return FileVisitResult.CONTINUE;
                    }
                });

                items.sort(Comparator.comparingLong((RecentItem i) -> i.modifiedTime).reversed());
                if (items.size() > 500) {
                    return new ArrayList<>(items.subList(0, 500));
                }
                return items;
            }
        };

        currentTask = task;

        task.messageProperty().addListener((obs, o, n) ->
                Platform.runLater(() -> statusLabel.setText(n)));

        task.setOnSucceeded(e -> Platform.runLater(() -> {
            List<RecentItem> items = task.getValue();
            allItems.setAll(items);
            filteredItems = new FilteredList<>(allItems);
            applyFilter();
            resultTable.setItems(filteredItems);
            resultTable.sort();

            statusLabel.setText("扫描完成，找到 " + items.size() + " 项");
            updateSummary();
            scanFinished();
        }));

        task.setOnFailed(e -> Platform.runLater(() -> {
            scanFinished();
            Throwable ex = task.getException();
            statusLabel.setText("扫描失败: " + (ex != null ? ex.getMessage() : "未知错误"));
        }));

        task.setOnCancelled(e -> Platform.runLater(() -> {
            scanFinished();
            statusLabel.setText("扫描已取消");
        }));

        Thread thread = new Thread(task, "recent-scan-thread");
        thread.setDaemon(true);
        thread.start();
    }

    private void cancelScan() {
        if (currentTask != null && currentTask.isRunning()) {
            currentTask.cancel();
        }
    }

    private void scanFinished() {
        scanButton.setDisable(false);
        cancelButton.setDisable(true);
        diskComboBox.setDisable(false);
        progressBar.setVisible(false);
        currentTask = null;
    }

    // ---- 可删除判定 ----

    /**
     * 判断文件是否可安全删除。
     * @return null 表示不建议删除；否则返回 [分类说明]
     */
    private static String[] classifyDeletable(String fileName, String filePath) {
        String nameLower = fileName.toLowerCase();
        String pathLower = filePath.toLowerCase().replace("/", "\\");

        // 1. 特殊文件名
        String reason = DELETABLE_FILENAMES.get(nameLower);
        if (reason != null) return new String[]{reason};

        // 2. 扩展名匹配
        for (Map.Entry<String, String> ext : DELETABLE_EXTENSIONS.entrySet()) {
            if (nameLower.endsWith(ext.getKey())) {
                return new String[]{ext.getValue()};
            }
        }

        // 3. 路径关键词匹配
        for (String[] kw : DELETABLE_PATH_KEYWORDS) {
            if (pathLower.contains(kw[0])) {
                return new String[]{kw[1]};
            }
        }

        return null;
    }

    // ---- 工具方法 ----

    private long getCutoffMillis() {
        int index = timeRangeBox.getSelectionModel().getSelectedIndex();
        long now = System.currentTimeMillis();
        switch (index) {
            case 0: return now - 1L * 60 * 60 * 1000;
            case 1: return now - 24L * 60 * 60 * 1000;
            case 2: return now - 3L * 24 * 60 * 60 * 1000;
            case 3: return now - 7L * 24 * 60 * 60 * 1000;
            case 4: return now - 30L * 24 * 60 * 60 * 1000;
            default: return now - 24L * 60 * 60 * 1000;
        }
    }

    private long getMinBytes() {
        int index = minSizeBox.getSelectionModel().getSelectedIndex();
        switch (index) {
            case 0: return 0;
            case 1: return 1L * 1024 * 1024;
            case 2: return 10L * 1024 * 1024;
            case 3: return 50L * 1024 * 1024;
            case 4: return 100L * 1024 * 1024;
            default: return 1L * 1024 * 1024;
        }
    }

    private static String formatTimeAgo(long epochMillis) {
        long diff = System.currentTimeMillis() - epochMillis;
        if (diff < 0) return "刚刚";
        long minutes = diff / (60 * 1000);
        if (minutes < 1) return "刚刚";
        if (minutes < 60) return minutes + " 分钟前";
        long hours = minutes / 60;
        if (hours < 24) return hours + " 小时前";
        long days = hours / 24;
        if (days < 30) return days + " 天前";
        return (days / 30) + " 月前";
    }

    /** 表格数据模型 */
    static class RecentItem {
        final String name;
        final String path;
        final long size;
        final long modifiedTime;
        final boolean directory;
        final boolean deletable;
        final String deletableReason;

        RecentItem(String name, String path, long size, long modifiedTime,
                   boolean directory, boolean deletable, String deletableReason) {
            this.name = name;
            this.path = path;
            this.size = size;
            this.modifiedTime = modifiedTime;
            this.directory = directory;
            this.deletable = deletable;
            this.deletableReason = deletableReason;
        }
    }

    private static class DiskInfoCell extends ListCell<DiskInfo> {
        @Override
        protected void updateItem(DiskInfo item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
            } else {
                setText(item.getRoot().replace("\\", "") + " ["
                        + SizeFormatter.format(item.getUsedSpace()) + " / "
                        + SizeFormatter.format(item.getTotalSpace()) + "]");
            }
        }
    }
}
