package com.disksight.controller;

import com.disksight.model.DiffResult;
import com.disksight.model.DiffResult.DiffItem;
import com.disksight.model.DiffResult.DiffItem.ChangeType;
import com.disksight.model.Snapshot;
import com.disksight.service.DiffAnalyzer;
import com.disksight.service.SnapshotManager;
import com.disksight.util.SizeFormatter;
import com.disksight.util.TimeFormatter;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class ChangeTrackTab {

    private final SnapshotManager snapshotManager;
    private final DiffAnalyzer diffAnalyzer;

    private ComboBox<Snapshot> oldSnapshotBox;
    private ComboBox<Snapshot> newSnapshotBox;
    private TableView<DiffItem> diffTable;
    private BarChart<String, Number> topGrowthChart;
    private Label statusLabel;

    public ChangeTrackTab(SnapshotManager snapshotManager, DiffAnalyzer diffAnalyzer) {
        this.snapshotManager = snapshotManager;
        this.diffAnalyzer = diffAnalyzer;
    }

    public Tab createTab() {
        Tab tab = new Tab("\u53d8\u5316\u8ffd\u8e2a");
        tab.setClosable(false);

        // --- Top toolbar area ---
        StringConverter<Snapshot> snapshotConverter = new StringConverter<Snapshot>() {
            @Override
            public String toString(Snapshot snapshot) {
                if (snapshot == null) return "";
                return snapshot.getId() + " (" + TimeFormatter.format(snapshot.getTimestamp()) + ")";
            }

            @Override
            public Snapshot fromString(String string) {
                return null;
            }
        };

        Label oldLabel = new Label("\u65e7\u5feb\u7167:");
        oldSnapshotBox = new ComboBox<>();
        oldSnapshotBox.setConverter(snapshotConverter);
        oldSnapshotBox.setPrefWidth(280);

        Label newLabel = new Label("\u65b0\u5feb\u7167:");
        newSnapshotBox = new ComboBox<>();
        newSnapshotBox.setConverter(snapshotConverter);
        newSnapshotBox.setPrefWidth(280);

        Button compareBtn = new Button("\u5bf9\u6bd4");
        compareBtn.getStyleClass().add("button-primary");
        compareBtn.setOnAction(e -> runCompare());

        Button recentBtn = new Button("\u6700\u8fd1\u53d8\u5316");
        recentBtn.getStyleClass().add("button-secondary");
        recentBtn.setOnAction(e -> runRecentCompare());

        statusLabel = new Label();
        statusLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #888;");

        HBox toolbar = new HBox(10,
                oldLabel, oldSnapshotBox,
                newLabel, newSnapshotBox,
                compareBtn, recentBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(12));

        // --- Diff table ---
        diffTable = buildDiffTable();
        VBox.setVgrow(diffTable, Priority.ALWAYS);

        // --- Bar chart at bottom ---
        topGrowthChart = buildTopGrowthChart();
        topGrowthChart.setPrefHeight(250);
        topGrowthChart.setMinHeight(200);

        VBox content = new VBox(8, toolbar, statusLabel, diffTable, topGrowthChart);
        content.setPadding(new Insets(8));

        refreshSnapshots();

        tab.setContent(content);
        return tab;
    }

    public void refreshSnapshots() {
        List<Snapshot> snapshots = snapshotManager.listSnapshots();
        ObservableList<Snapshot> items = FXCollections.observableArrayList(snapshots);
        oldSnapshotBox.setItems(items);
        newSnapshotBox.setItems(FXCollections.observableArrayList(snapshots));

        if (snapshots.size() >= 2) {
            oldSnapshotBox.getSelectionModel().select(1);
            newSnapshotBox.getSelectionModel().select(0);
        } else if (snapshots.size() == 1) {
            oldSnapshotBox.getSelectionModel().select(0);
            newSnapshotBox.getSelectionModel().select(0);
        }
    }

    @SuppressWarnings("unchecked")
    private TableView<DiffItem> buildDiffTable() {
        TableView<DiffItem> table = new TableView<>();
        table.setPlaceholder(new Label("\u8bf7\u9009\u62e9\u4e24\u4e2a\u5feb\u7167\u8fdb\u884c\u5bf9\u6bd4"));

        // Path column
        TableColumn<DiffItem, String> pathCol = new TableColumn<>("\u8def\u5f84");
        pathCol.setCellValueFactory(new PropertyValueFactory<>("path"));
        pathCol.setPrefWidth(360);

        // Change amount column (colored)
        TableColumn<DiffItem, String> deltaCol = new TableColumn<>("\u53d8\u5316\u91cf");
        deltaCol.setPrefWidth(140);
        deltaCol.setCellValueFactory(cell -> {
            DiffItem item = cell.getValue();
            return new SimpleStringProperty(SizeFormatter.formatDelta(item.getSizeDelta()));
        });
        deltaCol.setCellFactory(col -> new TableCell<DiffItem, String>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                getStyleClass().removeAll("text-grow", "text-shrink", "text-added", "text-removed");
                if (empty || value == null || getTableRow() == null || getTableRow().getItem() == null) {
                    setText(null);
                    return;
                }
                setText(value);
                DiffItem item = getTableRow().getItem();
                switch (item.getChangeType()) {
                    case GREW:
                        getStyleClass().add("text-grow");
                        break;
                    case SHRUNK:
                        getStyleClass().add("text-shrink");
                        break;
                    case ADDED:
                        getStyleClass().add("text-added");
                        break;
                    case REMOVED:
                        getStyleClass().add("text-removed");
                        break;
                }
            }
        });

        // Current size column
        TableColumn<DiffItem, String> sizeCol = new TableColumn<>("\u5f53\u524d\u5927\u5c0f");
        sizeCol.setPrefWidth(120);
        sizeCol.setCellValueFactory(cell -> {
            DiffItem item = cell.getValue();
            if (item.getChangeType() == ChangeType.REMOVED) {
                return new SimpleStringProperty("-");
            }
            return new SimpleStringProperty(SizeFormatter.format(item.getNewSize()));
        });

        // Modified time column
        TableColumn<DiffItem, String> timeCol = new TableColumn<>("\u53d8\u5316\u65f6\u95f4");
        timeCol.setPrefWidth(160);
        timeCol.setCellValueFactory(cell -> {
            DiffItem item = cell.getValue();
            return new SimpleStringProperty(TimeFormatter.format(item.getModifiedTime()));
        });

        table.getColumns().addAll(pathCol, deltaCol, sizeCol, timeCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        return table;
    }

    private BarChart<String, Number> buildTopGrowthChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("\u76ee\u5f55");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("\u589e\u957f\u91cf (Bytes)");

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle("TOP 10 \u589e\u957f\u76ee\u5f55");
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        return chart;
    }

    private void runCompare() {
        Snapshot oldSnap = oldSnapshotBox.getSelectionModel().getSelectedItem();
        Snapshot newSnap = newSnapshotBox.getSelectionModel().getSelectedItem();

        if (oldSnap == null || newSnap == null) {
            statusLabel.setText("\u8bf7\u5148\u9009\u62e9\u65e7\u5feb\u7167\u548c\u65b0\u5feb\u7167");
            return;
        }

        DiffResult result = diffAnalyzer.compare(oldSnap, newSnap);
        displayResult(result);
    }

    private void runRecentCompare() {
        List<Snapshot> snapshots = snapshotManager.listSnapshots();
        if (snapshots.size() < 2) {
            statusLabel.setText("\u81f3\u5c11\u9700\u8981\u4e24\u4e2a\u5feb\u7167\u624d\u80fd\u5bf9\u6bd4");
            return;
        }

        // listSnapshots returns in reverse order (newest first); pick the two most recent
        Snapshot newest = snapshots.get(0);
        Snapshot secondNewest = snapshots.get(1);

        oldSnapshotBox.getSelectionModel().select(secondNewest);
        newSnapshotBox.getSelectionModel().select(newest);

        DiffResult result = diffAnalyzer.compare(secondNewest, newest);
        displayResult(result);
    }

    private void displayResult(DiffResult result) {
        List<DiffItem> items = result.getItems();

        // Populate table
        diffTable.setItems(FXCollections.observableArrayList(items));

        // Update status
        long grewCount = items.stream().filter(i -> i.getChangeType() == ChangeType.GREW).count();
        long shrunkCount = items.stream().filter(i -> i.getChangeType() == ChangeType.SHRUNK).count();
        long addedCount = items.stream().filter(i -> i.getChangeType() == ChangeType.ADDED).count();
        long removedCount = items.stream().filter(i -> i.getChangeType() == ChangeType.REMOVED).count();
        statusLabel.setText(String.format(
                "\u5bf9\u6bd4\u5b8c\u6210: %d \u9879\u53d8\u5316 (\u589e\u957f %d, \u7f29\u5c0f %d, \u65b0\u589e %d, \u5220\u9664 %d)",
                items.size(), grewCount, shrunkCount, addedCount, removedCount));

        // Update bar chart with TOP 10 growing directories
        updateTopGrowthChart(items);
    }

    private void updateTopGrowthChart(List<DiffItem> items) {
        List<DiffItem> topGrowing = items.stream()
                .filter(i -> i.getChangeType() == ChangeType.GREW || i.getChangeType() == ChangeType.ADDED)
                .sorted(Comparator.comparingLong(DiffItem::getSizeDelta).reversed())
                .limit(10)
                .collect(Collectors.toList());

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("\u589e\u957f\u91cf");

        for (DiffItem item : topGrowing) {
            String label = item.getName();
            if (label.length() > 20) {
                label = "..." + label.substring(label.length() - 17);
            }
            series.getData().add(new XYChart.Data<>(label, item.getSizeDelta()));
        }

        topGrowthChart.getData().clear();
        topGrowthChart.getData().add(series);
    }
}
