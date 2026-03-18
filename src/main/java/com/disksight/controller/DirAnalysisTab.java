package com.disksight.controller;

import com.disksight.model.DirEntry;
import com.disksight.model.DiskInfo;
import com.disksight.model.Snapshot;
import com.disksight.service.DiskScanner;
import com.disksight.service.SnapshotManager;
import com.disksight.util.SizeFormatter;
import com.disksight.util.TimeFormatter;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class DirAnalysisTab {

    private final DiskScanner diskScanner;
    private final SnapshotManager snapshotManager;
    private final Runnable onSnapshotSaved;

    private ComboBox<DiskInfo> diskComboBox;
    private Button scanButton;
    private Button cancelButton;
    private TreeTableView<DirEntry> treeTable;
    private ProgressBar scanProgressBar;
    private Label scanStatusLabel;

    private Task<?> currentTask;

    /** Sentinel used as a placeholder child so directory nodes display the expand arrow. */
    private static final DirEntry PLACEHOLDER = new DirEntry("loading...", "", 0, 0, 0, 0, false);

    public DirAnalysisTab(DiskScanner diskScanner, SnapshotManager snapshotManager, Runnable onSnapshotSaved) {
        this.diskScanner = diskScanner;
        this.snapshotManager = snapshotManager;
        this.onSnapshotSaved = onSnapshotSaved;
    }

    public Tab createTab() {
        Tab tab = new Tab("目录分析");
        tab.setClosable(false);

        // --- Top toolbar: disk selector + action buttons ---
        diskComboBox = new ComboBox<>();
        diskComboBox.setPrefWidth(220);
        diskComboBox.setButtonCell(new DiskInfoListCell());
        diskComboBox.setCellFactory(param -> new DiskInfoListCell());
        List<DiskInfo> allDisks = diskScanner.getAllDisks();
        diskComboBox.setItems(FXCollections.observableArrayList(allDisks));
        if (!allDisks.isEmpty()) {
            diskComboBox.getSelectionModel().selectFirst();
        }

        scanButton = new Button("开始扫描");
        scanButton.setOnAction(e -> startScan());

        cancelButton = new Button("取消");
        cancelButton.setDisable(true);
        cancelButton.setOnAction(e -> cancelScan());

        HBox toolbar = new HBox(10, diskComboBox, scanButton, cancelButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(10));

        // --- TreeTableView ---
        treeTable = new TreeTableView<>();
        treeTable.setShowRoot(false);
        treeTable.setColumnResizePolicy(TreeTableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(treeTable, Priority.ALWAYS);

        // Column: 目录名
        TreeTableColumn<DirEntry, String> nameCol = new TreeTableColumn<>("目录名");
        nameCol.setPrefWidth(260);
        nameCol.setCellValueFactory(param -> {
            DirEntry entry = param.getValue().getValue();
            return new javafx.beans.property.SimpleStringProperty(
                    entry != null ? entry.getName() : "");
        });

        // Column: 大小
        TreeTableColumn<DirEntry, String> sizeCol = new TreeTableColumn<>("大小");
        sizeCol.setPrefWidth(110);
        sizeCol.setCellValueFactory(param -> {
            DirEntry entry = param.getValue().getValue();
            return new javafx.beans.property.SimpleStringProperty(
                    entry != null ? SizeFormatter.format(entry.getSize()) : "");
        });

        // Column: 文件数
        TreeTableColumn<DirEntry, Number> fileCountCol = new TreeTableColumn<>("文件数");
        fileCountCol.setPrefWidth(90);
        fileCountCol.setCellValueFactory(param -> {
            DirEntry entry = param.getValue().getValue();
            return new javafx.beans.property.SimpleObjectProperty<>(
                    entry != null ? entry.getFileCount() : 0);
        });

        // Column: 修改时间
        TreeTableColumn<DirEntry, String> timeCol = new TreeTableColumn<>("修改时间");
        timeCol.setPrefWidth(160);
        timeCol.setCellValueFactory(param -> {
            DirEntry entry = param.getValue().getValue();
            return new javafx.beans.property.SimpleStringProperty(
                    entry != null ? TimeFormatter.format(entry.getModifiedTime()) : "");
        });

        // Column: 占比 (ProgressBar showing percentage of parent size)
        TreeTableColumn<DirEntry, Double> ratioCol = new TreeTableColumn<>("占比");
        ratioCol.setPrefWidth(140);
        ratioCol.setCellValueFactory(param -> {
            TreeItem<DirEntry> item = param.getValue();
            DirEntry entry = item.getValue();
            if (entry == null || entry == PLACEHOLDER) {
                return new javafx.beans.property.SimpleObjectProperty<>(0.0);
            }
            TreeItem<DirEntry> parentItem = item.getParent();
            long parentSize = (parentItem != null && parentItem.getValue() != null)
                    ? parentItem.getValue().getSize() : 0;
            if (parentSize <= 0) {
                // Root-level or parent size unknown: ratio relative to sum of all siblings
                List<TreeItem<DirEntry>> siblings = parentItem != null
                        ? parentItem.getChildren() : treeTable.getRoot().getChildren();
                long siblingTotal = 0;
                for (TreeItem<DirEntry> sibling : siblings) {
                    if (sibling.getValue() != null && sibling.getValue() != PLACEHOLDER) {
                        siblingTotal += sibling.getValue().getSize();
                    }
                }
                return new javafx.beans.property.SimpleObjectProperty<>(
                        siblingTotal > 0 ? (double) entry.getSize() / siblingTotal : 0.0);
            }
            return new javafx.beans.property.SimpleObjectProperty<>(
                    (double) entry.getSize() / parentSize);
        });
        ratioCol.setCellFactory(col -> new TreeTableCell<DirEntry, Double>() {
            private final ProgressBar bar = new ProgressBar(0);
            private final Label label = new Label();
            private final HBox box = new HBox(6, bar, label);
            {
                bar.setPrefWidth(80);
                bar.setPrefHeight(16);
                box.setAlignment(Pos.CENTER_LEFT);
            }

            @Override
            protected void updateItem(Double ratio, boolean empty) {
                super.updateItem(ratio, empty);
                if (empty || ratio == null) {
                    setGraphic(null);
                } else {
                    bar.setProgress(ratio);
                    label.setText(String.format("%.1f%%", ratio * 100));
                    setGraphic(box);
                }
            }
        });

        treeTable.getColumns().setAll(List.of(nameCol, sizeCol, fileCountCol, timeCol, ratioCol));

        // --- Bottom status bar ---
        scanProgressBar = new ProgressBar(0);
        scanProgressBar.setPrefWidth(260);
        scanProgressBar.setPrefHeight(18);
        scanProgressBar.setVisible(false);

        scanStatusLabel = new Label("就绪");
        scanStatusLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #666;");

        HBox statusBar = new HBox(12, scanProgressBar, scanStatusLabel);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.setPadding(new Insets(8, 10, 8, 10));

        // --- Layout ---
        VBox root = new VBox(toolbar, treeTable, statusBar);
        tab.setContent(root);
        return tab;
    }

    // ---- Scanning logic ----

    private void startScan() {
        DiskInfo selected = diskComboBox.getValue();
        if (selected == null) {
            return;
        }

        Path rootPath = Paths.get(selected.getRoot());

        // Prepare UI state
        scanButton.setDisable(true);
        cancelButton.setDisable(false);
        diskComboBox.setDisable(true);
        scanProgressBar.setVisible(true);
        scanProgressBar.setProgress(-1); // indeterminate until real progress arrives
        scanStatusLabel.setText("正在扫描 " + selected.getRoot() + " ...");
        treeTable.setRoot(null);

        Task<List<DirEntry>> task = diskScanner.scanTopDirsTask(rootPath);
        currentTask = task;

        // Bind progress
        task.progressProperty().addListener((obs, oldVal, newVal) ->
                Platform.runLater(() -> {
                    if (newVal.doubleValue() >= 0) {
                        scanProgressBar.setProgress(newVal.doubleValue());
                    }
                }));

        task.messageProperty().addListener((obs, oldVal, newVal) ->
                Platform.runLater(() -> scanStatusLabel.setText(newVal)));

        task.setOnSucceeded(event -> Platform.runLater(() -> {
            List<DirEntry> entries = task.getValue();
            populateTree(entries, selected.getRoot());
            scanFinished();
            scanStatusLabel.setText("扫描完成，共 " + entries.size() + " 项");

            // Auto-save snapshot
            saveSnapshot(selected.getRoot(), entries);
        }));

        task.setOnFailed(event -> Platform.runLater(() -> {
            scanFinished();
            Throwable ex = task.getException();
            scanStatusLabel.setText("扫描失败: " + (ex != null ? ex.getMessage() : "未知错误"));
        }));

        task.setOnCancelled(event -> Platform.runLater(() -> {
            scanFinished();
            scanStatusLabel.setText("扫描已取消");
        }));

        Thread thread = new Thread(task, "disk-scan-thread");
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
        scanProgressBar.setVisible(false);
        currentTask = null;
    }

    // ---- Tree population ----

    private void populateTree(List<DirEntry> entries, String rootName) {
        DirEntry rootEntry = new DirEntry(rootName, rootName, 0, 0, 0, 0, true);
        TreeItem<DirEntry> rootItem = new TreeItem<>(rootEntry);
        rootItem.setExpanded(true);

        for (DirEntry entry : entries) {
            TreeItem<DirEntry> child = createTreeItem(entry);
            rootItem.getChildren().add(child);
        }

        treeTable.setRoot(rootItem);
    }

    /**
     * Creates a TreeItem for the given DirEntry.
     * If the entry is a directory, a placeholder child is added so the expand arrow appears.
     * When the user first expands the node, the placeholder is replaced with real children
     * loaded asynchronously via scanSubDirTask().
     */
    private TreeItem<DirEntry> createTreeItem(DirEntry entry) {
        TreeItem<DirEntry> item = new TreeItem<>(entry);

        if (entry.isDirectory()) {
            // Add placeholder so the expand arrow is visible
            item.getChildren().add(new TreeItem<>(PLACEHOLDER));

            // Lazy-load on first expansion
            item.expandedProperty().addListener((obs, wasExpanded, isNowExpanded) -> {
                if (isNowExpanded && hasPlaceholder(item)) {
                    loadChildren(item);
                }
            });
        }

        return item;
    }

    private boolean hasPlaceholder(TreeItem<DirEntry> item) {
        return item.getChildren().size() == 1
                && item.getChildren().get(0).getValue() == PLACEHOLDER;
    }

    /**
     * Asynchronously loads child entries for the given tree node,
     * replacing the placeholder with real directory contents.
     */
    private void loadChildren(TreeItem<DirEntry> parentItem) {
        DirEntry parentEntry = parentItem.getValue();
        Path parentPath = Paths.get(parentEntry.getPath());

        // Replace placeholder with a "loading" indicator
        parentItem.getChildren().clear();
        DirEntry loadingEntry = new DirEntry("加载中...", "", 0, 0, 0, 0, false);
        parentItem.getChildren().add(new TreeItem<>(loadingEntry));

        Task<List<DirEntry>> task = diskScanner.scanSubDirTask(parentPath);

        task.setOnSucceeded(event -> Platform.runLater(() -> {
            List<DirEntry> children = task.getValue();
            parentItem.getChildren().clear();
            for (DirEntry child : children) {
                parentItem.getChildren().add(createTreeItem(child));
            }
            if (children.isEmpty()) {
                parentItem.getChildren().add(new TreeItem<>(
                        new DirEntry("(空)", "", 0, 0, 0, 0, false)));
            }
        }));

        task.setOnFailed(event -> Platform.runLater(() -> {
            parentItem.getChildren().clear();
            parentItem.getChildren().add(new TreeItem<>(
                    new DirEntry("(加载失败)", "", 0, 0, 0, 0, false)));
        }));

        Thread thread = new Thread(task, "subdir-scan-thread");
        thread.setDaemon(true);
        thread.start();
    }

    // ---- Snapshot persistence ----

    private void saveSnapshot(String diskRoot, List<DirEntry> entries) {
        String id = TimeFormatter.snapshotId();
        long timestamp = System.currentTimeMillis();
        Snapshot snapshot = new Snapshot(id, timestamp, diskRoot, entries);

        Thread saver = new Thread(() -> {
            try {
                snapshotManager.saveSnapshot(snapshot);
                if (onSnapshotSaved != null) {
                    Platform.runLater(onSnapshotSaved);
                }
            } catch (Exception e) {
                Platform.runLater(() ->
                        scanStatusLabel.setText("快照保存失败: " + e.getMessage()));
            }
        }, "snapshot-save-thread");
        saver.setDaemon(true);
        saver.start();
    }

    // ---- Helper cell for ComboBox ----

    private static class DiskInfoListCell extends ListCell<DiskInfo> {
        @Override
        protected void updateItem(DiskInfo item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
            } else {
                String root = item.getRoot().replace("\\", "");
                setText(root + "  [" + SizeFormatter.format(item.getUsedSpace())
                        + " / " + SizeFormatter.format(item.getTotalSpace()) + "]");
            }
        }
    }
}
