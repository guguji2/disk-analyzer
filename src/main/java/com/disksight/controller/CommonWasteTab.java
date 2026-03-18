package com.disksight.controller;

import com.disksight.service.WasteDetector;
import com.disksight.service.WasteDetector.WasteItem;
import com.disksight.util.SizeFormatter;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CommonWasteTab {

    private final WasteDetector wasteDetector;

    private Button scanButton;
    private VBox wasteListContainer;
    private ProgressBar progressBar;
    private Label statusLabel;
    private ScrollPane scrollPane;

    private Task<List<WasteItem>> currentTask;

    /** Category-to-icon mapping using Unicode symbols as lightweight icons. */
    private static final Map<String, String> CATEGORY_ICONS = new HashMap<>();

    static {
        CATEGORY_ICONS.put("系统临时文件", "\uD83D\uDCC1");      // folder
        CATEGORY_ICONS.put("Windows 更新缓存", "\uD83D\uDD04");  // update/cycle
        CATEGORY_ICONS.put("回收站", "\uD83D\uDDD1");             // wastebasket
        CATEGORY_ICONS.put("浏览器缓存 (Chrome)", "\uD83C\uDF10"); // globe
        CATEGORY_ICONS.put("浏览器缓存 (Edge)", "\uD83C\uDF10");   // globe
        CATEGORY_ICONS.put("npm 缓存", "\uD83D\uDCE6");           // package
        CATEGORY_ICONS.put("npm 缓存 (AppData)", "\uD83D\uDCE6"); // package
        CATEGORY_ICONS.put("pip 缓存", "\uD83D\uDCE6");           // package
        CATEGORY_ICONS.put("Maven 本地仓库", "\uD83D\uDCE6");     // package
        CATEGORY_ICONS.put("Gradle 缓存", "\uD83D\uDCE6");        // package
        CATEGORY_ICONS.put("NuGet 缓存", "\uD83D\uDCE6");         // package
        CATEGORY_ICONS.put("Docker 数据", "\uD83D\uDC33");        // whale
        CATEGORY_ICONS.put("Windows 休眠文件", "\uD83D\uDCA4");   // zzz
        CATEGORY_ICONS.put("Windows 页面文件", "\uD83D\uDCBE");   // floppy
    }

    public CommonWasteTab(WasteDetector wasteDetector) {
        this.wasteDetector = wasteDetector;
    }

    public Tab createTab() {
        Tab tab = new Tab("常见垃圾");
        tab.setClosable(false);

        // --- Top control bar ---
        scanButton = new Button("一键扫描");
        scanButton.setOnAction(e -> startScan());

        HBox controlBar = new HBox(10, scanButton);
        controlBar.setAlignment(Pos.CENTER_LEFT);
        controlBar.setPadding(new Insets(12));

        // --- Waste items list ---
        wasteListContainer = new VBox(10);
        wasteListContainer.setPadding(new Insets(16));

        Label placeholder = new Label("点击\"一键扫描\"检测常见空间垃圾");
        placeholder.setStyle("-fx-font-size: 14px; -fx-text-fill: #999;");
        wasteListContainer.getChildren().add(placeholder);

        scrollPane = new ScrollPane(wasteListContainer);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        // --- Bottom status bar ---
        progressBar = new ProgressBar(0);
        progressBar.setPrefWidth(260);
        progressBar.setPrefHeight(18);
        progressBar.setVisible(false);

        statusLabel = new Label("就绪");
        statusLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #666;");

        HBox bottomBar = new HBox(12, progressBar, statusLabel);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(8, 12, 8, 12));

        // --- Layout ---
        VBox root = new VBox(controlBar, scrollPane, bottomBar);
        tab.setContent(root);
        return tab;
    }

    private void startScan() {
        currentTask = wasteDetector.detectTask();

        // UI state: scanning
        scanButton.setDisable(true);
        progressBar.setVisible(true);
        progressBar.setProgress(0);
        wasteListContainer.getChildren().clear();

        Label scanningLabel = new Label("正在扫描，请稍候...");
        scanningLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #666;");
        wasteListContainer.getChildren().add(scanningLabel);

        // Bind progress and message
        currentTask.progressProperty().addListener((obs, oldVal, newVal) ->
                Platform.runLater(() -> {
                    double v = newVal.doubleValue();
                    progressBar.setProgress(v >= 0 ? v : ProgressIndicator.INDETERMINATE_PROGRESS);
                }));

        currentTask.messageProperty().addListener((obs, oldVal, newVal) ->
                Platform.runLater(() -> statusLabel.setText(newVal)));

        currentTask.setOnSucceeded(event -> Platform.runLater(() -> {
            List<WasteItem> results = currentTask.getValue();
            populateWasteCards(results);

            long totalSize = results.stream().mapToLong(WasteItem::getSize).sum();
            statusLabel.setText("扫描完成，发现 " + results.size() + " 项垃圾，"
                    + "共占用 " + SizeFormatter.format(totalSize));
            scanFinished();
        }));

        currentTask.setOnFailed(event -> Platform.runLater(() -> {
            Throwable ex = currentTask.getException();
            statusLabel.setText("扫描失败: " + (ex != null ? ex.getMessage() : "未知错误"));
            wasteListContainer.getChildren().clear();
            Label failLabel = new Label("扫描失败，请重试");
            failLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #f44336;");
            wasteListContainer.getChildren().add(failLabel);
            scanFinished();
        }));

        currentTask.setOnCancelled(event -> Platform.runLater(() -> {
            statusLabel.setText("扫描已取消");
            scanFinished();
        }));

        Thread thread = new Thread(currentTask, "waste-detect-thread");
        thread.setDaemon(true);
        thread.start();
    }

    private void scanFinished() {
        scanButton.setDisable(false);
        progressBar.setVisible(false);
        progressBar.setProgress(0);
        currentTask = null;
    }

    private void populateWasteCards(List<WasteItem> items) {
        wasteListContainer.getChildren().clear();

        if (items.isEmpty()) {
            Label emptyLabel = new Label("未发现常见垃圾文件，系统很干净！");
            emptyLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #4caf50;");
            wasteListContainer.getChildren().add(emptyLabel);
            return;
        }

        for (WasteItem item : items) {
            VBox card = createWasteCard(item);
            wasteListContainer.getChildren().add(card);
        }
    }

    private VBox createWasteCard(WasteItem item) {
        VBox card = new VBox(6);
        card.getStyleClass().add("disk-card");
        card.setPadding(new Insets(14));

        // Category row: icon + category name + size on the right
        String icon = CATEGORY_ICONS.getOrDefault(item.getCategory(), "\uD83D\uDCC2");
        Label categoryLabel = new Label(icon + "  " + item.getCategory());
        categoryLabel.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #2b2d42;");

        Label sizeLabel = new Label(SizeFormatter.format(item.getSize()));
        sizeLabel.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #f44336;");

        HBox headerRow = new HBox(categoryLabel, sizeLabel);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(categoryLabel, Priority.ALWAYS);
        categoryLabel.setMaxWidth(Double.MAX_VALUE);

        // Path row
        Label pathLabel = new Label(item.getPath());
        pathLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #757575;");
        pathLabel.setWrapText(true);

        // "Open folder" link
        Hyperlink openLink = new Hyperlink("打开所在目录");
        openLink.setStyle("-fx-font-size: 12px;");
        openLink.setOnAction(e -> openDirectory(item.getPath()));

        card.getChildren().addAll(headerRow, pathLabel, openLink);
        return card;
    }

    private void openDirectory(String path) {
        try {
            File target = new File(path);
            File dir = target.isDirectory() ? target : target.getParentFile();
            if (dir != null && dir.exists()) {
                Desktop.getDesktop().open(dir);
            }
        } catch (Exception e) {
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    "无法打开目录: " + e.getMessage(), ButtonType.OK);
            alert.showAndWait();
        }
    }
}
