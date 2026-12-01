package com.subtitlerecorder;

import javafx.animation.*;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

public class RecOnsHub {

    // 配色
    private final Color COLOR_BG = Color.web("#3B3544", 0.95);
    private final Color COLOR_HIGHLIGHT = Color.web("#7B4DE0");
    private final Color COLOR_TEXT_MAIN = Color.web("#FFFFFF");
    private final Color COLOR_TEXT_SUB = Color.web("#A5A0B0");

    private final double TOP_WIDTH = 600; // 展开更宽，容纳多模块
    private final double HEIGHT_EXPANDED = 120;
    private final double HEIGHT_COLLAPSED = 3;

    private VBox topCloud;
    private boolean isExpanded = false;
    private PauseTransition hideTimer;
    private Label countdownLabel;

    public void recOnsHubStart() {
        Stage primaryStage = new Stage();
        primaryStage.initStyle(StageStyle.TRANSPARENT);
        primaryStage.setAlwaysOnTop(true);

        StackPane root = new StackPane();
        topCloud = createCloudPanel();
        topCloud.setPrefSize(TOP_WIDTH, HEIGHT_COLLAPSED);
        topCloud.setMaxSize(TOP_WIDTH, HEIGHT_COLLAPSED);

        // ================= 展开后的主布局 (分三列) =================
        HBox mainContent = new HBox(20);
        mainContent.setAlignment(Pos.CENTER);
        mainContent.setPadding(new Insets(0, 20, 0, 20));
        mainContent.setOpacity(0); // 初始隐藏

        // 1. 录制模块
        VBox recordBox = createModuleBox("🎥 录制控制");
        Button btnRecord = new Button("🔴 开始录制");
        btnRecord.setStyle("-fx-background-color: " + toRgba(COLOR_HIGHLIGHT)
                + "; -fx-text-fill: white; -fx-background-radius: 10; -fx-cursor: hand;");

        // 模拟灵动岛倒计时
        countdownLabel = new Label("00:00");
        countdownLabel.setTextFill(COLOR_HIGHLIGHT);
        countdownLabel.setFont(Font.font("Consolas", FontWeight.BOLD, 16));
        recordBox.getChildren().addAll(btnRecord, countdownLabel);

        // 2. 音乐模块
        VBox musicBox = createModuleBox("🎵 网易云音乐");
        Label songLabel = new Label("正在播放: 起风了");
        songLabel.setTextFill(COLOR_TEXT_MAIN);
        HBox musicBtns = new HBox(10);
        musicBtns.setAlignment(Pos.CENTER);
        Button btnPrev = createIconButton("⏮");
        Button btnPlay = createIconButton("⏸");
        Button btnNext = createIconButton("⏭");
        musicBtns.getChildren().addAll(btnPrev, btnPlay, btnNext);
        musicBox.getChildren().addAll(songLabel, musicBtns);

        // 3. 系统状态模块 (PowerShell 获取的数据)
        VBox sysBox = createModuleBox("🖥️ 系统状态");
        Label timeLabel = new Label("11:59:59");
        Label batteryLabel = new Label("🔋 85% (充电中)");
        Label netLabel = new Label("📶 Wi-Fi 连接正常");
        sysBox.getChildren().addAll(timeLabel, batteryLabel, netLabel);

        // 分割线
        Separator sep1 = new Separator();
        sep1.setOrientation(javafx.geometry.Orientation.VERTICAL);
        Separator sep2 = new Separator();
        sep2.setOrientation(javafx.geometry.Orientation.VERTICAL);
        sep1.setStyle("-fx-background-color: rgba(255,255,255,0.1);");
        sep2.setStyle("-fx-background-color: rgba(255,255,255,0.1);");

        mainContent.getChildren().addAll(recordBox, sep1, musicBox, sep2, sysBox);
        topCloud.getChildren().add(mainContent);

        StackPane.setAlignment(topCloud, Pos.TOP_CENTER);
        StackPane.setMargin(topCloud, Insets.EMPTY);

        // ================= 交互逻辑 =================
        hideTimer = new PauseTransition(Duration.millis(2000)); // 停留2秒收回
        hideTimer.setOnFinished(e -> collapse());

        topCloud.setOnMouseEntered(e -> {
            hideTimer.stop();
            expand();
        });

        topCloud.setOnMouseExited(e -> {
            hideTimer.playFromStart();
        });

        // 模拟点击录制后的倒计时
        btnRecord.setOnAction(e -> {
            btnRecord.setText("🔴 录制中...");
            // 简单倒计时演示
            new Timeline(new KeyFrame(Duration.seconds(1), ev -> {
                countdownLabel.setText("00:0" + (int) (Math.random() * 9 + 1));
            })).setCycleCount(10);
        });

        // ================= 窗口设置 =================
        root.getChildren().add(topCloud);
        Scene scene = new Scene(root, Screen.getPrimary().getVisualBounds().getWidth(), 300);
        scene.setFill(Color.TRANSPARENT);
        primaryStage.setX(Screen.getPrimary().getVisualBounds().getMinX());
        primaryStage.setY(Screen.getPrimary().getVisualBounds().getMinY());
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private void expand() {
        if (isExpanded)
            return;
        isExpanded = true;
        Rectangle clip = (Rectangle) topCloud.getClip();
        clip.heightProperty().bind(topCloud.heightProperty());
        clip.setY(0);

        Timeline tl = new Timeline(
                new KeyFrame(Duration.millis(300),
                        new KeyValue(topCloud.prefHeightProperty(), HEIGHT_EXPANDED,
                                Interpolator.SPLINE(0.25, 0.1, 0.25, 1)),
                        new KeyValue(topCloud.maxHeightProperty(), HEIGHT_EXPANDED),
                        new KeyValue(topCloud.getChildren().get(0).opacityProperty(), 1, Interpolator.EASE_IN)));
        tl.play();
    }

    private void collapse() {
        if (!isExpanded)
            return;
        isExpanded = false;
        Timeline tl = new Timeline(
                new KeyFrame(Duration.millis(150), new KeyValue(topCloud.getChildren().get(0).opacityProperty(), 0)),
                new KeyFrame(Duration.millis(300),
                        new KeyValue(topCloud.prefHeightProperty(), HEIGHT_COLLAPSED, Interpolator.EASE_OUT),
                        new KeyValue(topCloud.maxHeightProperty(), HEIGHT_COLLAPSED)));
        tl.setOnFinished(e -> {
            Rectangle clip = (Rectangle) topCloud.getClip();
            clip.heightProperty().unbind();
            clip.setHeight(0.5);
        });
        tl.play();
    }

    // 辅助方法：创建模块卡片
    private VBox createModuleBox(String titleText) {
        VBox box = new VBox(10);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(10));
        box.setStyle("-fx-background-color: rgba(255,255,255,0.05); -fx-background-radius: 15;");
        Label title = new Label(titleText);
        title.setTextFill(COLOR_TEXT_SUB);
        title.setFont(Font.font(12));
        box.getChildren().add(title);

        // 统一设置字体颜色
        box.getChildren().forEach(node -> {
            if (node instanceof Label && node != title) {
                ((Label) node).setTextFill(COLOR_TEXT_MAIN);
                ((Label) node).setFont(Font.font(14));
            }
        });
        return box;
    }

    private Button createIconButton(String icon) {
        Button btn = new Button(icon);
        btn.setStyle("-fx-background-color: transparent; -fx-text-fill: " + toRgba(COLOR_TEXT_MAIN)
                + "; -fx-font-size: 16; -fx-cursor: hand;");
        return btn;
    }

    private VBox createCloudPanel() {
        VBox panel = new VBox();
        panel.setAlignment(Pos.CENTER);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(30);
        clip.setArcHeight(30);
        clip.widthProperty().bind(panel.widthProperty());
        clip.heightProperty().bind(panel.heightProperty());
        panel.setClip(clip);
        panel.setBackground(new Background(new BackgroundFill(COLOR_BG, new CornerRadii(30), Insets.EMPTY)));

        DropShadow shadow = new DropShadow();
        shadow.setColor(Color.rgb(0, 0, 0, 0.3));
        shadow.setRadius(10);
        shadow.setOffsetY(5);
        panel.setEffect(shadow);
        return panel;
    }

    private String toRgba(Color color) {
        return String.format("rgba(%d, %d, %d, %.2f)",
                (int) (color.getRed() * 255), (int) (color.getGreen() * 255), (int) (color.getBlue() * 255),
                color.getOpacity());
    }
}