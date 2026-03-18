package com.disksight.controller;

import com.disksight.model.DiskInfo;
import com.disksight.service.DiskScanner;
import com.disksight.util.SizeFormatter;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

public class OverviewTab {

    private final DiskScanner diskScanner;
    private VBox diskCardsContainer;
    private PieChart pieChart;
    private Timeline refreshTimeline;

    public OverviewTab(DiskScanner diskScanner) {
        this.diskScanner = diskScanner;
    }

    public Tab createTab() {
        Tab tab = new Tab("磁盘概览");
        tab.setClosable(false);

        diskCardsContainer = new VBox(12);
        diskCardsContainer.setPadding(new Insets(16));

        ScrollPane cardsScrollPane = new ScrollPane(diskCardsContainer);
        cardsScrollPane.setFitToWidth(true);
        cardsScrollPane.setStyle("-fx-background-color: transparent;");

        pieChart = new PieChart();
        pieChart.setTitle("磁盘使用情况");
        pieChart.setLabelsVisible(true);
        pieChart.setMinWidth(320);
        pieChart.setPrefWidth(380);

        VBox chartBox = new VBox(pieChart);
        chartBox.setPadding(new Insets(16));
        chartBox.setAlignment(Pos.TOP_CENTER);

        HBox contentLayout = new HBox(16);
        contentLayout.setPadding(new Insets(8));
        HBox.setHgrow(cardsScrollPane, Priority.ALWAYS);
        contentLayout.getChildren().addAll(cardsScrollPane, chartBox);

        refreshData();

        refreshTimeline = new Timeline(new KeyFrame(Duration.seconds(30), event -> refreshData()));
        refreshTimeline.setCycleCount(Timeline.INDEFINITE);
        refreshTimeline.play();

        tab.setContent(contentLayout);
        tab.setOnClosed(event -> {
            if (refreshTimeline != null) {
                refreshTimeline.stop();
            }
        });

        return tab;
    }

    private void refreshData() {
        List<DiskInfo> disks = diskScanner.getAllDisks();
        buildDiskCards(disks);
        buildPieChart(disks);
    }

    private void buildDiskCards(List<DiskInfo> disks) {
        diskCardsContainer.getChildren().clear();

        for (DiskInfo disk : disks) {
            VBox card = new VBox(8);
            card.getStyleClass().add("disk-card");
            card.setPadding(new Insets(14));

            String rootLabel = disk.getRoot().replace("\\", "");
            double usagePercent = disk.getUsagePercent();

            Label nameLabel = new Label(rootLabel);
            nameLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

            ProgressBar progressBar = new ProgressBar(usagePercent / 100.0);
            progressBar.setMaxWidth(Double.MAX_VALUE);
            progressBar.setPrefHeight(22);

            if (usagePercent > 90) {
                progressBar.getStyleClass().add("progress-bar-danger");
            } else if (usagePercent >= 70) {
                progressBar.getStyleClass().add("progress-bar-warning");
            }

            String usageText = String.format("%s %s / %s (%.1f%%)",
                    rootLabel,
                    SizeFormatter.format(disk.getUsedSpace()),
                    SizeFormatter.format(disk.getTotalSpace()),
                    usagePercent);
            Label detailLabel = new Label(usageText);
            detailLabel.setStyle("-fx-font-size: 13px;");

            Label freeLabel = new Label("剩余: " + SizeFormatter.format(disk.getFreeSpace()));
            freeLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #888;");

            card.getChildren().addAll(nameLabel, progressBar, detailLabel, freeLabel);
            diskCardsContainer.getChildren().add(card);
        }
    }

    private void buildPieChart(List<DiskInfo> disks) {
        ObservableList<PieChart.Data> chartData = FXCollections.observableArrayList();

        for (DiskInfo disk : disks) {
            String rootLabel = disk.getRoot().replace("\\", "");
            String sliceLabel = rootLabel + " (" + SizeFormatter.format(disk.getUsedSpace()) + ")";
            chartData.add(new PieChart.Data(sliceLabel, disk.getUsedSpace()));
        }

        pieChart.setData(chartData);
    }
}
