package com.recons.free.ui;

import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Optional;

import org.apache.commons.lang.StringUtils;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.FrameGrabber;
import org.bytedeco.javacv.Java2DFrameConverter;
import org.bytedeco.javacv.OpenCVFrameGrabber;

import com.recons.MainApp;
import com.recons.shell.JavaPowershell;
import com.recons.util.ConfigOffLine;

import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

/**
 * 悬浮字幕窗口 - 录制时显示在屏幕底部
 */
public class SubtitleOverlay {
    private Stage stage;
    private Label subtitleLabel;
    private Label statusLabel;
    private JavaPowershell powershell;
    private StackPane root;
    private FadeTransition fadeTransition;
    private ContextMenu contextMenu;
    private HBox statusBarNode;
    private HBox imgHBoxNode;
    private ImageView videoView;
    private InputStream inputStream = getClass().getResourceAsStream("/img/me-11.jpg");
    private FlayTopCloud flayTopCloud;

    Thread captureThread;
    private FrameGrabber grabber;
    private static final int CAMERA_INDEX = 0;
    private static final int WIDTH = 320;
    private static final int HEIGHT = 180;
    private static final int WIDTHHBOX = 1280;
    private static final int HEIGHTHBOX = 94;
    private static final int IMGWIDTH = 65;
    private static final int IMGHEIGHT = 99;
    private static final int IMGROTATE = 90;
    private static final int FRAME_RATE = 30;

    private double dragOffsetX;
    private double dragOffsetY;

    // &#^#& 设置项
    private int fontSize = 28;
    private double opacity = 0.6;
    // &#^#&
    private boolean showHistory = true;
    private long pausedDuration = 0;

    // &#^#& 状态
    private boolean isRecording = false;
    private boolean isPaused = false;
    private boolean isCameraView = false;

    private String latestFinalText = "";
    private String currentPartialText = "";

    // private static final String file_suffix = "record_finshed_";
    private static final String FONT_FAMILY = "Microsoft YaHei, PingFang SC, Noto Sans CJK SC, sans-serif";
    private static final int DEFAULT_WIDTH = 1000;
    // &#^#& private static final int MIN_WIDTH = 400;

    public SubtitleOverlay() {
    }

    public SubtitleOverlay(Stage stage) {
        ConfigOffLine.load();
        powershell = new JavaPowershell();
        this.stage = stage;

        // 显示流替运
        showFlayCloud();
        // &#^#& 创建字幕
        createOverlay();
        // &#^#& 创建快捷菜单
        createContextMenu();

        // &#^#& 查询剩余电量百分比
        String percent = powershell.powershellCommand("SelectBattery");
        String status = powershell.powershellCommand("SelectBatteryStatus");
        status = status.equals("1") ? "未在充电" : "正在充电";

        System.out.println("当前电池电量：" + percent + "%");
        System.out.println("当前电池状态：" + status);

        showStatusMessage("⚠️ 检查电池、电源连接",
                "当前电池电量：" + percent + "%； 当前电池：" + status, pausedDuration);

    }

    private void createOverlay() {
        stage.initStyle(StageStyle.TRANSPARENT);
        // &#^#& 设置置顶
        stage.setAlwaysOnTop(true);

        root = new StackPane();
        root.setStyle("-fx-background-color: rgba(0, 0, 0, " + opacity + "); " +
                "-fx-background-radius: 10; " +
                "-fx-padding: 15 30 15 30;");

        // &#^#& 字幕标签
        subtitleLabel = new Label("右键点击本窗口打开菜单\n快捷键：F9 开始/停止，F10 暂停/恢复");
        subtitleLabel.setFont(Font.font(FONT_FAMILY, FontWeight.NORMAL, fontSize));
        subtitleLabel.setTextFill(Color.WHITE);
        subtitleLabel.setWrapText(true);
        subtitleLabel.setMaxWidth(DEFAULT_WIDTH);
        subtitleLabel.setAlignment(Pos.CENTER);
        subtitleLabel.setLineSpacing(5);

        // &#^#& 顶部状态条容器
        HBox statusBar = new HBox(15);
        statusBar.setAlignment(Pos.TOP_LEFT);
        statusBar.setPadding(new Insets(0, 0, 8, 0));

        statusLabel = new Label("● 就绪");
        statusLabel.setFont(Font.font(FONT_FAMILY, FontWeight.BOLD, 14));
        statusLabel.setTextFill(Color.LIGHTGREEN);

        HBox imageBox = new HBox();
        // &#^#& imageBox.setMaxSize(48, 48);
        imageBox.setMaxWidth(WIDTHHBOX);
        imageBox.setMaxHeight(HEIGHTHBOX);
        imageBox.setAlignment(Pos.CENTER_RIGHT);
        imageBox.setPadding(new Insets(0, 0, 0, 8));
        Image img = new Image(inputStream);
        videoView = new ImageView();
        videoView.setImage(img);
        videoView.setFitHeight(IMGHEIGHT);
        videoView.setFitWidth(IMGWIDTH);
        imageBox.getChildren().add(videoView);

        statusBar.getChildren().addAll(statusLabel);
        this.statusBarNode = statusBar; // &#^#& 保存引用
        statusBar.setVisible(false); // &#^#& 默认隐藏，录制时显示
        this.imgHBoxNode = imageBox; // &#^#& 保存引用

        // 读取配置
        // boolean openCam = offLine.isOpenCam();
        // if (openCam) {
        // 显示、隐藏摄像头
        // cameraPreview();
        // &#^#& 默认加载摄像头
        // isCameraView = openCam;
        // &#^#& 摄像头预览开启
        // createCameraPreview();
        // }

        // &#^#& 布局：StackPane里放垂直布局（这里简化，把状态栏放顶部，字幕放中间）
        javafx.scene.layout.VBox container = new javafx.scene.layout.VBox(5);
        container.setAlignment(Pos.BOTTOM_CENTER);

        container.getChildren().addAll(statusBar, subtitleLabel);

        ObservableList<Node> children = root.getChildren();
        children.add(container);
        children.add(imageBox);

        StackPane.setAlignment(container, Pos.BOTTOM_CENTER);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        stage.setTitle("RecOns屏幕录制 v0.3.1 by Srayons");

        stage.setScene(scene);

        // &#^#& 定位到屏幕底部中央
        positionAtBottom();

        // &#^#& 淡入效果
        fadeTransition = new FadeTransition(Duration.millis(300), root);
        fadeTransition.setFromValue(0.0);
        fadeTransition.setToValue(1.0);

        // &#^#& 鼠标拖拽移动窗口
        root.setOnMousePressed(this::handleMousePressed);
        root.setOnMouseDragged(this::handleMouseDragged);

        // &#^#& 右键菜单
        root.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.SECONDARY) {
                contextMenu.show(stage.getOwner() == null ? stage : stage.getOwner(),
                        e.getScreenX(), e.getScreenY());
            } else if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                // &#^#& 双击开始录制
                // toggleRecording();
            }
        });
    }

    private void createContextMenu() {
        contextMenu = new ContextMenu();
        contextMenu.setStyle("-fx-font-size: 14px; -fx-font-family: '" + FONT_FAMILY + "';");

        // &#^#& 全屏录制
        MenuItem fullScreenItem = new MenuItem("▢ 设置全屏录制");
        fullScreenItem.setOnAction(e -> {
            RecordingSettings settings = RecordingSettings.getInstance();
            settings.setFullScreen(true);
            showStatusMessage("已设置为全屏录制", "", 2000);
        });

        // &#^#& 选择区域录制
        MenuItem selectAreaItem = new MenuItem("□ 设置区域录制");
        selectAreaItem.setOnAction(e -> selectRecordingArea());

        contextMenu.getItems().addAll(fullScreenItem, selectAreaItem, new SeparatorMenuItem());

        // &#^#& 字体大小子菜单
        Menu fontSizeMenu = new Menu("🔤 设置字体大小");
        ToggleGroup fontSizeGroup = new ToggleGroup();
        int sizes[] = new int[] { 16, 20, 24, 28, 32 };
        for (int size : sizes) {
            RadioMenuItem item = new RadioMenuItem(size + "px");
            item.setToggleGroup(fontSizeGroup);
            item.setSelected(size == fontSize);
            final int s = size;
            item.setOnAction(ev -> setFontSize(s));
            fontSizeMenu.getItems().add(item);
        }

        // &#^#& 透明度子菜单
        Menu opacityMenu = new Menu("👁 设置窗口透明度");
        ToggleGroup opacityGroup = new ToggleGroup();
        double ops[] = new double[] { 0.4, 0.6, 0.7, 0.85, 1.0 };
        for (double op : ops) {
            RadioMenuItem item = new RadioMenuItem((int) (op * 100) + "%");
            item.setToggleGroup(opacityGroup);
            item.setSelected(Math.abs(op - opacity) < 0.01);
            final double o = op;
            item.setOnAction(ev -> setOpacityLevel(o));
            opacityMenu.getItems().add(item);
        }

        // &#^#& 显示历史字幕选项
        // &#^#& CheckMenuItem historyItem = new CheckMenuItem("显示上一句字幕");
        // &#^#& historyItem.setSelected(showHistory);
        // &#^#& historyItem.setOnAction(e -> showHistory = historyItem.isSelected());

        // contextMenu.getItems().addAll(fontSizeMenu, opacityMenu);

        // &#^#& 打开输出目录
        // MenuItem openDirItem = new MenuItem("📂 打开录制文件目录");
        // openDirItem.setOnAction(e -> openOutputDirectory());

        // &#^#& 模型设置
        // &#^#& MenuItem modelItem = new MenuItem("⚙ 语音模型设置");
        // &#^#& modelItem.setOnAction(e -> showModelSettings());

        // MenuItem modelItem = new MenuItem("📷 显示/隐藏本机摄像头");
        // modelItem.setOnAction(e -> cameraPreview());
        // 设置🕸️⚙️
        MenuItem setItem = new MenuItem("🔧 录屏设置");
        setItem.setOnAction(e -> {
            SettingsWindow start = new SettingsWindow();
            start.settingsWindowStart();
        });

        // &#^#& 关闭字幕窗口
        MenuItem closeItem = new MenuItem("🔐 关闭字幕窗口");
        closeItem.setOnAction(e -> hide());

        MenuItem websiteItem = new MenuItem("🌐 访问软件官网");
        websiteItem.setOnAction(e -> {
            try {
                Desktop.getDesktop().browse(new URI("https://srayons.github.io"));
            } catch (Exception e1) {
                e1.printStackTrace();
            }
        });

        // &#^#& 关于 RecOns屏幕录制
        MenuItem aboutItem = new MenuItem("¡! 关于 RecOns录屏");
        aboutItem.setOnAction(e -> showAbout());

        // &#^#& 退出
        MenuItem exitItem = new MenuItem("✕ 退出 RecOns录屏");
        exitItem.setOnAction(e -> {
            // &#^#& 静态调用
            if (MainApp.recordingManager.isRecording()) {
                MainApp.recordingManager.stopRecording();
            }
            try {
                if (grabber != null) {
                    grabber.stop();
                    grabber.release();
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            Platform.exit();
            System.exit(0);
        });

        ObservableList<MenuItem> items = contextMenu.getItems();
        items.add(fullScreenItem);
        items.add(selectAreaItem);
        items.add(fontSizeMenu);
        items.add(opacityMenu);
        items.add(setItem);
        items.add(closeItem);
        items.add(websiteItem);
        items.add(aboutItem);
        items.add(exitItem);
    }

    private void togglePause() {
        if (!isRecording) {
            return;
        }
        if (isPaused) {
            // &#^#& 静态调用
            MainApp.recordingManager.resumeRecording();
        } else {
            MainApp.recordingManager.pauseRecording();
        }
    }

    private void selectRecordingArea() {
        // &#^#& 隐藏悬浮窗，启动区域选择器
        stage.hide();
        Platform.runLater(() -> {
            AreaSelector selector = new AreaSelector(rect -> {
                Platform.runLater(() -> {
                    stage.show();
                    positionAtBottom();
                    if (rect != null) {
                        RecordingSettings settings = RecordingSettings.getInstance();
                        settings.setFullScreen(false);
                        settings.setCaptureArea(rect.x, rect.y, rect.width, rect.height);
                        showStatusMessage("已选择录制区域: " + rect.width + "x" + rect.height, "", 3000);
                    }
                });
            });
            selector.start();
        });
    }

    private void openOutputDirectory() {
        try {
            File dir = new File("recordings");
            if (!dir.exists())
                dir.mkdirs();
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(dir);
            }
        } catch (IOException ex) {
            showStatusMessage("无法打开目录", ex.getMessage(), 3000);
        }
    }

    private void createCameraPreview() {
        captureThread = new Thread(() -> {
            try {
                showStatusMessage("预览摄像头", "正在启动摄像头画面...", 80000);
                // &#^#& 1. 初始化抓取器
                grabber = new OpenCVFrameGrabber(CAMERA_INDEX);
                grabber.setFormat("dshow");
                grabber.setImageWidth(WIDTH);
                grabber.setImageHeight(HEIGHT);
                grabber.setFrameRate(FRAME_RATE);
                grabber.start();
                showStatusMessage("预览摄像头", "摄像头加载成功", 4800);

                Java2DFrameConverter converter = new Java2DFrameConverter();
                WritableImage writableImage = new WritableImage(WIDTH, HEIGHT);
                while (isCameraView) {
                    Frame frame = grabber.grab();
                    if (frame == null) {
                        continue;
                    }
                    // &#^#& 2. 如果正在录制，将帧写入录制器

                    // &#^#& 3. 将帧转换为 JavaFX 图像并显示
                    BufferedImage bufferedImage = converter.convert(frame);
                    if (bufferedImage == null) {
                        continue;
                    }
                    Image fxImage = SwingFXUtils.toFXImage(bufferedImage, writableImage);
                    // &#^#& 预览
                    Platform.runLater(() -> {
                        videoView.setImage(fxImage);
                        videoView.setRotate(IMGROTATE);
                    });

                }
            } catch (Exception e) {
                Platform.runLater(() -> statusLabel.setText("预览失败: 请检查相关权限是否开启！" + e.getMessage()));
                e.printStackTrace();
            }
        });
        captureThread.setDaemon(true);
        captureThread.start();
    }

    private void cameraPreview() {
        // &#^#& 预览摄像头画面
        if (imgHBoxNode != null && !isCameraView) {
            isCameraView = true;
            imgHBoxNode.setVisible(isCameraView);
        } else if (isCameraView) {
            isCameraView = false;
            imgHBoxNode.setVisible(isCameraView);
        }
    }

    private void showModelSettings() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("语音模型设置");
        alert.setHeaderText("Vosk语音识别模型");
        // &#^#& 静态调用
        alert.setContentText(
                "本软件使用Vosk开源语音识别引擎，无需联网。\n\n" +
                        "请将中文模型解压到 models 目录下：\n\n" +
                        "【推荐 - 识别率高】vosk-model-cn-0.22 (1.3GB)\n" +
                        "【轻量 - 速度快】 vosk-model-small-cn-0.22 (40MB)\n\n" +
                        "下载地址：https:// &#^#&alphacephei.com/vosk/models\n\n" +
                        "当前模型状态：" + (MainApp.recordingManager.isModelExists() ? "✅ 已加载" : "❌ 未找到") +
                        "\n" +
                        "模型路径：" + new File("models").getAbsolutePath());
        alert.initOwner(stage);
        alert.show();
    }

    private void showAbout() {
        // &#^#& 关于软件
        showStatusMessage("RecOns屏幕录制 v.0.3.1", "JumpOns团队制作 （转载百度文心一言）", 2000);
    }

    private void handleMousePressed(MouseEvent e) {
        if (e.getButton() == MouseButton.PRIMARY) {
            dragOffsetX = stage.getX() - e.getScreenX();
            dragOffsetY = stage.getY() - e.getScreenY();
        }
    }

    private void handleMouseDragged(MouseEvent e) {
        if (e.getButton() == MouseButton.PRIMARY) {
            stage.setX(e.getScreenX() + dragOffsetX);
            stage.setY(e.getScreenY() + dragOffsetY);
        }
    }

    private void positionAtBottom() {
        Screen screen = Screen.getPrimary();
        double screenWidth = screen.getVisualBounds().getWidth();
        double screenHeight = screen.getVisualBounds().getHeight();
        stage.setX((screenWidth - DEFAULT_WIDTH) / 2);
        stage.setY(screenHeight - 262);
        stage.setWidth(DEFAULT_WIDTH);
        // stage.setHeight(screenHeight);
    }

    private void setFontSize(int size) {
        this.fontSize = size;
        subtitleLabel.setFont(Font.font(FONT_FAMILY, FontWeight.NORMAL, size));
        // updateSubtitleDisplay();
        // stage.sizeToScene();
    }

    private void setOpacityLevel(double op) {
        this.opacity = op;
        root.setStyle("-fx-background-color: rgba(0, 0, 0, " + op + "); " +
                "-fx-background-radius: 10; " +
                "-fx-padding: 15 30 15 30;");
    }

    private void statusBarVisible(boolean visible) {
        if (statusBarNode != null) {
            statusBarNode.setVisible(visible);
        }
        if (imgHBoxNode != null) {
            imgHBoxNode.setVisible(visible);
        }
    }

    /**
     * 显示流体运
     */
    private void showFlayCloud() {
        // 初始化 流体云面板及编辑字幕窗口
        flayTopCloud = new FlayTopCloud();
        flayTopCloud.createFlayTopCloud();
        flayTopCloud.toggleSence();
    }

    /**
     * 显示所有窗口
     */
    public void show() {
        Platform.runLater(() -> {
            flayTopCloud.show();
            stage.show();
            positionAtBottom();
            fadeTransition.playFromStart();
        });
    }

    private void hide() {
        Platform.runLater(() -> {
            stage.hide();
            // &#^#& clearSubtitle();
        });
    }

    public void updateRecordingStatus(boolean recording, boolean paused) {
        this.isRecording = recording;
        this.isPaused = paused;
        Platform.runLater(() -> {
            if (recording) {
                statusBarVisible(true);
                if (paused) {
                    statusLabel.setText("⏸ 已暂停");
                    statusLabel.setTextFill(Color.YELLOW);
                } else {
                    statusLabel.setText("● 录制中");
                    statusLabel.setTextFill(Color.RED);
                }
            } else {
                statusBarVisible(false);
                statusLabel.setText("● 就绪");
                statusLabel.setTextFill(Color.LIGHTGREEN);
            }
        });
    }

    public void showFinalText(String text) {
        this.latestFinalText = text;
        updateSubtitleDisplay();
    }

    public void showPartialText(String text) {
        this.currentPartialText = text;
        updateSubtitleDisplay();
    }

    public void clearSubtitle() {
        this.latestFinalText = "";
        this.currentPartialText = "";
        Platform.runLater(() -> {
            subtitleLabel.setText("");
        });
    }

    private void updateSubtitleDisplay() {
        Platform.runLater(() -> {
            StringBuilder display = new StringBuilder();
            if (showHistory && !latestFinalText.isEmpty()) {
                display.append(latestFinalText).append("\n");
            }
            if (!currentPartialText.isEmpty()) {
                display.append(currentPartialText);
            }
            String text = display.toString().trim();
            if (text.isEmpty()) {
                if (isRecording) {
                    updateSubtitle(text);
                }
            } else {
                updateSubtitle(text);
            }
            stage.sizeToScene();
        });
    }

    /**
     * 显示状态提示消息
     */
    public void showStatusMessage(String title, String message, long durationMs) {
        Platform.runLater(() -> {
            StringBuilder sb = new StringBuilder(title);
            if (message != null && !message.isEmpty()) {
                sb.append("\n").append(message);
            }
            subtitleLabel.setText(sb.toString());
            stage.sizeToScene();
            positionAtBottom();

            // &#^#& durationMs后自动恢复
            if (durationMs > 0) {
                Thread t = new Thread(() -> {
                    try {
                        Thread.sleep(durationMs);
                        if (!isRecording) {
                            Platform.runLater(() -> subtitleLabel.setText(
                                    "右键点击本窗口打开菜单\n快捷键：F9 开始/停止，F10 暂停/恢复"));
                        }
                    } catch (InterruptedException ignored) {
                        Platform.runLater(() -> subtitleLabel.setText(
                                "❌️ 休眠出错\n请退出本软件重新启动"));
                    }
                });
                t.setDaemon(true);
                t.start();
            }
        });
    }

    /**
     * 显示警告对话框
     * 
     * @param title   标题
     * @param content 内容
     * @return
     */
    public boolean showAlertMsg(String title, String content) {
        // &#^#& 申请弹出权限
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setHeaderText(title);
        alert.setContentText(content);
        ButtonType enable = new ButtonType("开启", ButtonBar.ButtonData.OK_DONE);
        ButtonType disable = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        // &#^#& 显示按钮：开启/关闭
        alert.getButtonTypes().setAll(enable, disable);
        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.OK_DONE) {
            // &#^#& 开启
            return true;
        }
        return false;
    }

    /**
     * 录制完成
     * 
     * @param videoPath 视频文件地址
     * @param srtPath   字幕文件地址
     */
    public void recordingComplete(String videoPath, String srtPath) {
        Platform.runLater(() -> {
            isRecording = false;
            isPaused = false;
            updateRecordingStatus(false, false);
            clearSubtitle();
            showStatusMessage("✅ 录制完成",
                    "视频：" + new File(videoPath).getName() + "\n字幕：" + new File(srtPath).getName(),
                    pausedDuration);
        });
    }

    /**
     * 更新字幕时间
     * 
     * @param currentTime 时间戳
     */
    public void updateSubtitle(long currentTime) {
        Platform.runLater(() -> {
            long totalSec = currentTime / 1000;
            long min = totalSec / 60;
            long sec = totalSec % 60;
            Label timeLabel = flayTopCloud.getTimeLabel();
            timeLabel.setText(String.format("%02d:%02d", min, sec));
        });
    }

    /**
     * 更新字幕居中
     * 
     * @param text 文本
     */
    public void updateSubtitle(String text) {
        Platform.runLater(() -> {
            if (text == null || text.trim().isEmpty()) {
                return;
            }
            subtitleLabel.setText(text);
            stage.sizeToScene();
            positionAtBottom();
        });
    }

    /**
     * 获取流替云按钮
     *
     * @return 开始/暂停/恢复按钮
     */
    public void geFlayTopCloudByBtnRecord() {
        Platform.runLater(() -> {
            Button btnRecord = flayTopCloud.getBtnRecord();
            btnRecord.setText("▶ 恢复");
        });
    }

    /**
     * 获取字幕文件内容
     *
     * @return 按钮
     */
    public void geFlayTopCloudByBtnSubTitle(StringBuilder srt) {
        Platform.runLater(() -> {
            if (srt != null) {
                TextArea editDesc = flayTopCloud.getEditDesc();
                editDesc.setText(srt.toString());
            }
        });
    }
}