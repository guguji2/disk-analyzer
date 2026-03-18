package com.disksight.controller;

import com.disksight.model.DiskInfo;
import com.disksight.model.FileEntry;
import com.disksight.service.DiskScanner;
import com.disksight.util.SizeFormatter;
import com.disksight.util.TimeFormatter;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class LargeFilesTab {

    private final DiskScanner diskScanner;

    private ComboBox<String> diskCombo;
    private Spinner<Integer> thresholdSpinner;
    private Button startButton;
    private Button cancelButton;
    private TableView<FileEntry> tableView;
    private ProgressBar progressBar;
    private Label statusLabel;

    private Task<List<FileEntry>> currentTask;

    public LargeFilesTab(DiskScanner diskScanner) {
        this.diskScanner = diskScanner;
    }

    public Tab createTab() {
        Tab tab = new Tab("大文件查找");
        tab.setClosable(false);

        // --- Top control bar ---
        Label diskLabel = new Label("磁盘:");
        diskCombo = new ComboBox<>();
        List<DiskInfo> disks = diskScanner.getAllDisks();
        for (DiskInfo disk : disks) {
            diskCombo.getItems().add(disk.getRoot());
        }
        if (!diskCombo.getItems().isEmpty()) {
            diskCombo.getSelectionModel().selectFirst();
        }

        Label thresholdLabel = new Label("阈值 (MB):");
        thresholdSpinner = new Spinner<>(1, 10000, 100);
        thresholdSpinner.setEditable(true);
        thresholdSpinner.setPrefWidth(100);

        startButton = new Button("开始扫描");
        cancelButton = new Button("取消");
        cancelButton.setDisable(true);

        HBox controlBar = new HBox(10);
        controlBar.setPadding(new Insets(12));
        controlBar.setAlignment(Pos.CENTER_LEFT);
        controlBar.getChildren().addAll(diskLabel, diskCombo, thresholdLabel, thresholdSpinner, startButton, cancelButton);

        // --- Table ---
        tableView = new TableView<>();
        tableView.setPlaceholder(new Label("请选择磁盘并点击\"开始扫描\""));

        TableColumn<FileEntry, String> pathCol = new TableColumn<>("文件路径");
        pathCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().getPath()));
        pathCol.setPrefWidth(450);

        TableColumn<FileEntry, String> sizeCol = new TableColumn<>("大小");
        sizeCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(SizeFormatter.format(cell.getValue().getSize())));
        sizeCol.setPrefWidth(120);
        sizeCol.setComparator((a, b) -> 0); // disable string comparator; use custom sort below

        TableColumn<FileEntry, String> creationCol = new TableColumn<>("创建时间");
        creationCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(TimeFormatter.format(cell.getValue().getCreationTime())));
        creationCol.setPrefWidth(170);

        TableColumn<FileEntry, String> modifiedCol = new TableColumn<>("修改时间");
        modifiedCol.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(TimeFormatter.format(cell.getValue().getModifiedTime())));
        modifiedCol.setPrefWidth(170);

        tableView.getColumns().addAll(pathCol, sizeCol, creationCol, modifiedCol);

        // Sort by size descending by default
        sizeCol.setSortType(TableColumn.SortType.DESCENDING);
        tableView.getSortOrder().add(sizeCol);

        // Override the sort policy so that the "大小" column sorts by actual byte size
        tableView.setSortPolicy(tv -> {
            ObservableList<FileEntry> items = tv.getItems();
            List<TableColumn<FileEntry, ?>> sortOrder = tv.getSortOrder();
            if (sortOrder.isEmpty()) return true;

            items.sort((a, b) -> {
                for (TableColumn<FileEntry, ?> col : sortOrder) {
                    int result;
                    if (col == sizeCol) {
                        result = Long.compare(a.getSize(), b.getSize());
                    } else {
                        @SuppressWarnings("unchecked")
                        TableColumn<FileEntry, Comparable<Object>> typedCol = (TableColumn<FileEntry, Comparable<Object>>) col;
                        Comparable<Object> valA = typedCol.getCellObservableValue(a).getValue();
                        Comparable<Object> valB = typedCol.getCellObservableValue(b).getValue();
                        if (valA == null && valB == null) result = 0;
                        else if (valA == null) result = -1;
                        else if (valB == null) result = 1;
                        else result = valA.compareTo(valB);
                    }
                    if (col.getSortType() == TableColumn.SortType.DESCENDING) {
                        result = -result;
                    }
                    if (result != 0) return result;
                }
                return 0;
            });
            return true;
        });

        // Right-click context menu
        tableView.setRowFactory(tv -> {
            TableRow<FileEntry> row = new TableRow<>();
            ContextMenu contextMenu = new ContextMenu();
            MenuItem openFolderItem = new MenuItem("打开所在目录");
            openFolderItem.setOnAction(event -> {
                FileEntry entry = row.getItem();
                if (entry != null) {
                    try {
                        File parentDir = new File(entry.getPath()).getParentFile();
                        if (parentDir != null && parentDir.exists()) {
                            Desktop.getDesktop().open(parentDir);
                        }
                    } catch (Exception e) {
                        Alert alert = new Alert(Alert.AlertType.ERROR,
                                "无法打开目录: " + e.getMessage(), ButtonType.OK);
                        alert.showAndWait();
                    }
                }
            });
            contextMenu.getItems().add(openFolderItem);

            row.emptyProperty().addListener((obs, wasEmpty, isNowEmpty) -> {
                if (isNowEmpty) {
                    row.setContextMenu(null);
                } else {
                    row.setContextMenu(contextMenu);
                }
            });
            return row;
        });

        VBox.setVgrow(tableView, Priority.ALWAYS);

        // --- Bottom status bar ---
        progressBar = new ProgressBar(0);
        progressBar.setPrefWidth(300);
        progressBar.setVisible(false);

        statusLabel = new Label("就绪");

        HBox bottomBar = new HBox(10);
        bottomBar.setPadding(new Insets(8, 12, 8, 12));
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.getChildren().addAll(progressBar, statusLabel);

        // --- Event handlers ---
        startButton.setOnAction(event -> startScan());
        cancelButton.setOnAction(event -> cancelScan());

        // --- Layout ---
        VBox root = new VBox();
        root.getChildren().addAll(controlBar, tableView, bottomBar);

        tab.setContent(root);
        return tab;
    }

    private void startScan() {
        String selectedDisk = diskCombo.getValue();
        if (selectedDisk == null || selectedDisk.isEmpty()) {
            statusLabel.setText("请先选择一个磁盘");
            return;
        }

        int thresholdMB = thresholdSpinner.getValue();
        long minSize = (long) thresholdMB * 1024 * 1024;
        Path root = Paths.get(selectedDisk);

        currentTask = diskScanner.findLargeFilesTask(root, minSize);

        // UI state: scanning
        startButton.setDisable(true);
        cancelButton.setDisable(false);
        diskCombo.setDisable(true);
        thresholdSpinner.setDisable(true);
        progressBar.setVisible(true);
        progressBar.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
        tableView.getItems().clear();

        currentTask.messageProperty().addListener((obs, oldMsg, newMsg) -> statusLabel.setText(newMsg));

        currentTask.setOnSucceeded(event -> {
            List<FileEntry> results = currentTask.getValue();
            ObservableList<FileEntry> data = FXCollections.observableArrayList(results);
            tableView.setItems(data);
            tableView.sort();
            statusLabel.setText("扫描完成，共找到 " + results.size() + " 个大文件");
            resetControls();
        });

        currentTask.setOnFailed(event -> {
            Throwable ex = currentTask.getException();
            statusLabel.setText("扫描失败: " + (ex != null ? ex.getMessage() : "未知错误"));
            resetControls();
        });

        currentTask.setOnCancelled(event -> {
            statusLabel.setText("扫描已取消");
            resetControls();
        });

        Thread thread = new Thread(currentTask);
        thread.setDaemon(true);
        thread.start();
    }

    private void cancelScan() {
        if (currentTask != null && currentTask.isRunning()) {
            currentTask.cancel();
        }
    }

    private void resetControls() {
        startButton.setDisable(false);
        cancelButton.setDisable(true);
        diskCombo.setDisable(false);
        thresholdSpinner.setDisable(false);
        progressBar.setVisible(false);
        progressBar.setProgress(0);
        currentTask = null;
    }
}
