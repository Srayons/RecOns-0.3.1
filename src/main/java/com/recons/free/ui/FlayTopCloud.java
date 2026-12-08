package com.recons.free.ui;

import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import com.recons.MainApp;
import com.recons.core.SubtitleItem;
import com.recons.util.ConfigOffLine;

import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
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

/**
 * 流体云窗口
 */
public class FlayTopCloud {

    // 尺寸定义
    private final double TOP_CLOUD_WIDTH = 360;
    private final double TOP_CLOUD_HEIGHT_EXPANDED = 80;
    private final double TOP_CLOUD_HEIGHT_COLLAPSED = 3; // 容器高度留3px用于捕捉鼠标
    private final double TOP_CLOUD_HEIGHT = 3.75; // 高度留1.75用于显示时间
    // private final double BOTTOM_CLOUD_WIDTH = TOP_CLOUD_WIDTH * 2;
    // private final double BOTTOM_CLOUD_HEIGHT = 60;

    // 状态控制
    private boolean isTopCloudExpanded = false;
    private PauseTransition hideDelayTimer;

    private boolean isRecording = false;
    private boolean isPaused = false;

    // 控件引用
    private VBox topCloud;
    private Label timeLabel;
    private HBox controls;
    private VBox centerCloud;
    private Button btnRecord;
    private Button btnStop;
    private TextArea editDesc;
    private Button btnSubTitleVideo;
    private Stage stage;

    public void createFlayTopCloud() {
        stage = new Stage();
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setAlwaysOnTop(true);

        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: transparent;");

        topCloud = showFlayTopCloud();
        centerCloud = showCenterCloud();

        // ================= 窗口设置 =================
        root.getChildren().addAll(topCloud, centerCloud);

        Rectangle2D screenBounds = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, screenBounds.getWidth(), screenBounds.getHeight());
        scene.setFill(Color.TRANSPARENT);

        stage.setX(screenBounds.getMinX());
        stage.setY(screenBounds.getMinY());
        stage.setScene(scene);
        // 设置统一图标
        SystemTrayIcon systemTrayIcon = new SystemTrayIcon();
        systemTrayIcon.showIcon(stage);
    }

    public void toggleSence() {
        // ================= 4. 交互逻辑 =================

        // 开始录制
        btnRecord.setOnAction(e -> {
            recordVideo();
        });

        // 停止录制 -> 弹出编辑窗
        btnStop.setOnAction(e -> {
            btnRecord.setText("⏺ 录制");
            // &#^#& 静态调用
            if (!MainApp.recordingManager.isModelExists()) {
                MainApp.subtitleOverlay.showStatusMessage("模型检查", "请到官网下载Vosk语音模型！", 2000);
                return;
            }
            // 是否录制
            boolean isRecording = MainApp.recordingManager.isRecording();
            if (isRecording) {
                // 停止录制
                MainApp.recordingManager.stopRecording();
            }
            hideDelayTimer.stop();

            boolean openFfmpeg = ConfigOffLine.isOpenFfmpeg();
            if (openFfmpeg) {
                // 淡出上下云
                FadeTransition fadeOutTop = new FadeTransition(Duration.millis(300), topCloud);
                fadeOutTop.setToValue(0);
                fadeOutTop.play();

                // 淡入中间编辑云
                fadeOutTop.setOnFinished(event -> {
                    centerCloud.setVisible(true);
                    FadeTransition fadeInCenter = new FadeTransition(Duration.millis(400), centerCloud);
                    fadeInCenter.setFromValue(0);
                    fadeInCenter.setToValue(1);
                    fadeInCenter.play();
                });
            }
        });

        // 返回悬浮模式 -> 恢复初始状态
        btnSubTitleVideo.setOnAction(e -> {
            centerCloud.setVisible(false);
            topCloud.setOpacity(1);

            // 上云强制变回细线状态
            isTopCloudExpanded = false;
            topCloud.setPrefHeight(TOP_CLOUD_HEIGHT_COLLAPSED);
            topCloud.setMaxHeight(TOP_CLOUD_HEIGHT_COLLAPSED);
            controls.setOpacity(0);
            Rectangle clip = (Rectangle) topCloud.getClip();
            clip.heightProperty().unbind();
            clip.setHeight(TOP_CLOUD_HEIGHT);

            // 重新保存字幕内容
            String editDescs = editDesc.getText();
            List<SubtitleItem> titleList = new ArrayList<>();
            String[] splitList = editDescs.split("\n\s*\n");
            // System.out.println("splitList：" + splitList.length);

            for (int i = 0; i < splitList.length; i++) {
                /**
                 * 文件名称：record_finshed_20261130_141304.srt
                 * 字幕：1
                 * 字幕：00:00:00,000 --> 00:00:21,385
                 * 字幕：的通过和。
                 * 字幕：
                 */
                String[] lines = splitList[i].split("\n");
                SubtitleItem item = new SubtitleItem();
                StringBuilder text = new StringBuilder();
                for (int j = 0; j < lines.length; j++) {
                    int indexOf = lines[j].indexOf("-->");
                    if (indexOf > 0) {
                        String startTime = lines[j].substring(0, indexOf);
                        String endTime = lines[j].substring(indexOf + 4);
                        // 格式化字符串为 Long格式
                        long srtStartTimeFormat = item.SrtTimeFormat(startTime);
                        long srtEndTimeFormat = item.SrtTimeFormat(endTime);
                        item.setStartTime(srtStartTimeFormat);
                        item.setEndTime(srtEndTimeFormat);
                    } else if (lines[j].matches("\\d+")) {
                        // 序号行，可以忽略或设置 index
                        // System.out.println(lines[j]);
                    } else if (!lines[j].isEmpty()) {
                        text.append(lines[j]);
                    }
                }
                item.setText(text.toString());
                // System.out.println("文本：" + item.getText());
                // System.out.println("属性值；" + item.toString());
                item.setFinal(true);
                titleList.add(item);
            }

            // 自动嵌入字幕
            MainApp.recordingManager.autoSubToVideo(titleList);
        });
    }

    /**
     * 流体云录制
     */
    public void recordVideo() {
        if (!MainApp.recordingManager.isModelExists()) {
            MainApp.subtitleOverlay.showStatusMessage("⚠️模型检查", "请到官网下载Vosk语音模型！", 2000);
            return;
        }

        // boolean isVioMessage = ConfigOffLine.isVioMessage();
        // if (isVioMessage) {
        // 设置勿扰模式
        // try {
        // Thread.sleep(4000);
        // JavaPowershell powershell = new JavaPowershell();
        // powershell.powershellCommand("StartNotifications");
        // MainApp.subtitleOverlay.showStatusMessage("⚠️ 检查隐私保护设置", "通知管理，已打开", 37000);
        // } catch (InterruptedException e) {
        // MainApp.subtitleOverlay.showStatusMessage("❌️ 隐私保护设置失败", e.getMessage(),
        // 37000);
        // }
        // }

        SystemTrayIcon systemTrayIcon = new SystemTrayIcon();
        isRecording = MainApp.recordingManager.isRecording();
        isPaused = MainApp.recordingManager.isPaused();
        if (isRecording && !isPaused) {
            btnRecord.setText("▶ 恢复");
            MainApp.recordingManager.pauseRecording();
            systemTrayIcon.showStatusMessage("暂停/恢复录制（F10）");
        }

        if (isRecording && isPaused) {
            btnRecord.setText("⏸ 暂停");
            MainApp.recordingManager.resumeRecording();
            systemTrayIcon.showStatusMessage("暂停/恢复录制（F10）");
        }

        if (!isRecording) {
            RecordingSettings settings = RecordingSettings.getInstance();
            if (settings.isFullScreen()) {
                GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
                GraphicsDevice gd = ge.getDefaultScreenDevice();
                java.awt.Rectangle bounds = gd.getDefaultConfiguration().getBounds();
                MainApp.recordingManager.startRecording(bounds.x, bounds.y, bounds.width, bounds.height);
            } else {
                MainApp.recordingManager.startRecording(settings.getCaptureX(), settings.getCaptureY(),
                        settings.getCaptureWidth(), settings.getCaptureHeight());
            }
            boolean systemSoundEnabled = ConfigOffLine.isSystemSoundEnabled();
            boolean micEnabled = ConfigOffLine.isMicEnabled();
            if (micEnabled && systemSoundEnabled) {
                btnRecord.setText("⏸ 暂停");
            }
            systemTrayIcon.showStatusMessage("开始/停止录制（F9）");
        }
    }

    /**
     * 显示窗口
     */
    public void show() {
        stage.show();
    }

    /**
     * 展开动画 (展开到 80px)
     */
    private void expandTopCloud() {
        if (isTopCloudExpanded) {
            return;
        }
        isTopCloudExpanded = true;

        Rectangle clip = (Rectangle) topCloud.getClip();
        clip.heightProperty().bind(topCloud.heightProperty());
        clip.setY(0);

        Timeline expandAnim = new Timeline(
                new KeyFrame(Duration.millis(300),
                        new KeyValue(topCloud.prefHeightProperty(), TOP_CLOUD_HEIGHT_EXPANDED,
                                Interpolator.SPLINE(0.25, 0.1, 0.25, 1)),
                        new KeyValue(topCloud.maxHeightProperty(), TOP_CLOUD_HEIGHT_EXPANDED),
                        new KeyValue(controls.opacityProperty(), 1, Interpolator.EASE_IN)));
        expandAnim.play();
    }

    /**
     * 收起动画 (原地缩成 1.95px)
     */
    private void collapseTopCloud() {
        if (!isTopCloudExpanded) {
            return;
        }
        isTopCloudExpanded = false;

        Timeline collapseAnim = new Timeline(
                new KeyFrame(Duration.millis(150), new KeyValue(controls.opacityProperty(), 0)),
                new KeyFrame(Duration.millis(300),
                        new KeyValue(topCloud.prefHeightProperty(), TOP_CLOUD_HEIGHT_COLLAPSED, Interpolator.EASE_OUT),
                        new KeyValue(topCloud.maxHeightProperty(), TOP_CLOUD_HEIGHT_COLLAPSED)));

        collapseAnim.setOnFinished(e -> {
            Rectangle clip = (Rectangle) topCloud.getClip();
            clip.heightProperty().unbind();
            clip.setHeight(TOP_CLOUD_HEIGHT);
        });
        collapseAnim.play();
    }

    /**
     * 创建云朵面板 (上云和中间云使用)
     * 
     * @return 横向组件
     */
    private VBox createCloudPanel() {
        VBox panel = new VBox();
        panel.setAlignment(Pos.CENTER);

        Rectangle clip = new Rectangle();
        clip.setArcWidth(30);
        clip.setArcHeight(30);
        clip.widthProperty().bind(panel.widthProperty());
        clip.heightProperty().bind(panel.heightProperty());
        panel.setClip(clip);

        panel.setBackground(new Background(new BackgroundFill(
                Color.rgb(51, 51, 51, 0.75), new CornerRadii(30), Insets.EMPTY)));

        DropShadow shadow = new DropShadow();
        shadow.setColor(Color.rgb(0, 0, 0, 0.2));
        shadow.setRadius(10);
        shadow.setOffsetY(4);
        panel.setEffect(shadow);

        return panel;
    }

    /**
     * 专门为下云写的创建方法
     * 
     * @return 横向组件
     */
    private HBox createCloudPanelHBox() {
        HBox panel = new HBox();
        panel.setAlignment(Pos.CENTER);

        Rectangle clip = new Rectangle();
        clip.setArcWidth(30);
        clip.setArcHeight(30);
        clip.widthProperty().bind(panel.widthProperty());
        clip.heightProperty().bind(panel.heightProperty());
        panel.setClip(clip);

        panel.setBackground(new Background(new BackgroundFill(
                Color.rgb(51, 51, 51, 0.75), new CornerRadii(30), Insets.EMPTY)));

        DropShadow shadow = new DropShadow();
        shadow.setColor(Color.rgb(0, 0, 0, 0.2));
        shadow.setRadius(10);
        shadow.setOffsetY(4);
        panel.setEffect(shadow);

        return panel;
    }

    private VBox showFlayTopCloud() {
        // ================= 1. 上流体云 (死死贴顶) =================
        topCloud = createCloudPanel();
        // 上流体云背景颜色（默认蓝色）
        topCloud.setBackground(new Background(new BackgroundFill(
                Color.rgb(14, 51, 236, 0.75), new CornerRadii(30), Insets.EMPTY)));

        // 初始状态：收起（贴在顶部）
        topCloud.setPrefSize(TOP_CLOUD_WIDTH, TOP_CLOUD_HEIGHT_COLLAPSED);
        topCloud.setMaxSize(TOP_CLOUD_WIDTH, TOP_CLOUD_HEIGHT_COLLAPSED);

        controls = new HBox(15);
        controls.setAlignment(Pos.CENTER);

        btnRecord = new Button("● 录制");
        btnRecord.setStyle(
                "-fx-background-color: rgba(255,255,255,0.15); -fx-text-fill: white; -fx-background-radius: 15; -fx-padding: 5 15; -fx-cursor: hand;");

        btnStop = new Button("⏹ 停止");
        btnStop.setStyle(
                "-fx-background-color: rgba(255,255,255,0.15); -fx-text-fill: white; -fx-background-radius: 15; -fx-padding: 5 15; -fx-cursor: hand;");

        timeLabel = new Label("00:00");
        timeLabel.setTextFill(Color.WHITE);
        timeLabel.setFont(Font.font("Consolas", FontWeight.BOLD, 18));

        controls.getChildren().addAll(timeLabel, btnRecord, btnStop);
        controls.setOpacity(0); // 初始按钮不可见
        topCloud.getChildren().add(controls);

        // 顶部对齐，没有任何 Margin
        StackPane.setAlignment(topCloud, Pos.TOP_CENTER);
        StackPane.setMargin(topCloud, Insets.EMPTY);

        hideDelayTimer = new PauseTransition(Duration.millis(1500));
        hideDelayTimer.setOnFinished(e -> {
            collapseTopCloud();
            // 上流体云背景颜色（默认红色）
            topCloud.setBackground(new Background(new BackgroundFill(
                    Color.rgb(255, 51, 14, 0.75), new CornerRadii(30), Insets.EMPTY)));
        });

        // 鼠标滑过顶部触发
        topCloud.setOnMouseEntered(e -> {
            // 上流体云背景颜色（默认灰色）
            topCloud.setBackground(new Background(new BackgroundFill(
                    Color.rgb(51, 51, 51, 0.75), new CornerRadii(30), Insets.EMPTY)));

            // 鼠标滑过时，按钮可见
            hideDelayTimer.stop();
            expandTopCloud();
        });

        topCloud.setOnMouseExited(e -> {
            hideDelayTimer.playFromStart();
        });

        return topCloud;
    }

    private VBox showCenterCloud() {
        // ================= 3. 中间编辑云 (停止后弹出) =================
        centerCloud = createCloudPanel();
        centerCloud.setPrefSize(800, 500);
        centerCloud.setMaxSize(800, 500);
        centerCloud.setVisible(false); // 初始隐藏
        centerCloud.setAlignment(Pos.CENTER);
        centerCloud.setSpacing(20);

        // Label editTitle = new Label("✨ 视频与字幕编辑工作台");
        // editTitle.setTextFill(Color.WHITE);
        // editTitle.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 28));

        // Label editDesc = new Label("Vosk 输出字幕已就绪。\n(在真实产品中，这里会展示视频预览和带有时间轴的字幕列表)");
        // editDesc.setTextFill(Color.LIGHTGRAY);
        // editDesc.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);

        editDesc = new TextArea();
        editDesc.setWrapText(true);
        editDesc.setFont(Font.font(26));
        editDesc.setStyle(
                "-fx-background-color: rgba(255,255,255,0.2); -fx-text-fill: red; -fx-cursor: hand;");

        btnSubTitleVideo = new Button("嵌入字幕到视频");
        btnSubTitleVideo.setStyle(
                "-fx-background-color: rgba(255,255,255,0.2); -fx-text-fill: white; -fx-background-radius: 20; -fx-padding: 8 20; -fx-cursor: hand;");
        btnSubTitleVideo.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 25));
        centerCloud.getChildren().addAll(editDesc, btnSubTitleVideo);
        return centerCloud;
    }

    public Label getTimeLabel() {
        return timeLabel;
    }

    public void setTimeLabel(Label timeLabel) {
        this.timeLabel = timeLabel;
    }

    public Button getBtnRecord() {
        return btnRecord;
    }

    public void setBtnRecord(Button btnRecord) {
        this.btnRecord = btnRecord;
    }

    public Button getBtnStop() {
        return btnStop;
    }

    public void setBtnStop(Button btnStop) {
        this.btnStop = btnStop;
    }

    public TextArea getEditDesc() {
        return editDesc;
    }

    public void setEditDesc(TextArea editDesc) {
        this.editDesc = editDesc;
    }

    public Button getBtnSubTitleVideo() {
        return btnSubTitleVideo;
    }

    public void setBtnSubTitleVideo(Button btnSubTitleVideo) {
        this.btnSubTitleVideo = btnSubTitleVideo;
    }

}