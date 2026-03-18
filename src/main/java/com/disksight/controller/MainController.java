package com.disksight.controller;

import com.disksight.service.DiffAnalyzer;
import com.disksight.service.DiskScanner;
import com.disksight.service.SnapshotManager;
import com.disksight.service.WasteDetector;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

public class MainController {

    private final DiskScanner diskScanner = new DiskScanner();
    private final SnapshotManager snapshotManager = new SnapshotManager();
    private final DiffAnalyzer diffAnalyzer = new DiffAnalyzer();
    private final WasteDetector wasteDetector = new WasteDetector();

    private ChangeTrackTab changeTrackTab;

    public BorderPane createRoot() {
        BorderPane root = new BorderPane();

        // Create tabs
        OverviewTab overviewTab = new OverviewTab(diskScanner);
        changeTrackTab = new ChangeTrackTab(snapshotManager, diffAnalyzer);
        DirAnalysisTab dirAnalysisTab = new DirAnalysisTab(diskScanner, snapshotManager,
                () -> changeTrackTab.refreshSnapshots());
        LargeFilesTab largeFilesTab = new LargeFilesTab(diskScanner);
        RecentActivityTab recentActivityTab = new RecentActivityTab(diskScanner);
        CommonWasteTab commonWasteTab = new CommonWasteTab(wasteDetector);

        // TabPane
        TabPane tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.getTabs().addAll(
                overviewTab.createTab(),
                dirAnalysisTab.createTab(),
                largeFilesTab.createTab(),
                recentActivityTab.createTab(),
                changeTrackTab.createTab(),
                commonWasteTab.createTab()
        );

        root.setCenter(tabPane);

        // Status bar
        HBox statusBar = new HBox(10);
        statusBar.getStyleClass().add("status-bar");
        Label statusLabel = new Label("DiskSight v1.0 - Windows 磁盘空间分析器");
        Label dataPathLabel = new Label("数据目录: " + snapshotManager.getDataDir());
        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        statusBar.getChildren().addAll(statusLabel, spacer, dataPathLabel);
        root.setBottom(statusBar);

        return root;
    }
}
