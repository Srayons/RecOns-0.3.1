package com.subtitlerecorder.free.ui;

import com.subtitlerecorder.MainApp;
import com.subtitlerecorder.util.ConfigOffLine;

import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

public class SettingsWindow {

    // 🎨 核心配色定义
    private final Color COLOR_BG = Color.web("#3B3544", 0.95); // 深灰紫
    private final Color COLOR_HIGHLIGHT = Color.web("#7B4DE0"); // 亮紫
    private final Color COLOR_TEXT_MAIN = Color.web("#FFFFFF");
    private final Color COLOR_TEXT_SUB = Color.web("#A5A0B0"); // 浅灰紫
    private final Color COLOR_TOGGLE_OFF = Color.web("#6db4c7"); // 关闭时的深色
    private ConfigOffLine offLine = new ConfigOffLine();

    public void settingsWindowStart() {
        Stage primaryStage = new Stage();
        primaryStage.initStyle(StageStyle.TRANSPARENT);
        primaryStage.setAlwaysOnTop(true);

        // 主容器
        VBox root = new VBox(15);
        root.setPadding(new Insets(25, 16, 25, 26));
        // 背景使用深灰紫，并加上极淡的紫色边框
        root.setStyle(
                "-fx-background-color: " + toRgba(COLOR_BG) + ";" +
                        "-fx-background-radius: 24;" +
                        "-fx-border-color: rgba(225, 215, 255, 0.15);" + // 图片外的淡紫光环
                        "-fx-border-radius: 24;" +
                        "-fx-border-width: 2;");

        DropShadow shadow = new DropShadow();
        shadow.setColor(Color.web("#000000", 0.5));
        shadow.setRadius(25);
        shadow.setOffsetY(10);
        root.setEffect(shadow);

        VBox vbxPane = new VBox();
        vbxPane.setPadding(new Insets(0, 0, 0, 5));
        // 背景使用深灰紫，并加上极淡的紫色边框
        vbxPane.setStyle(
                "-fx-background-color: rgba(225, 215, 255, 0.15);");
        vbxPane.setEffect(shadow);

        // 标题
        Label title = new Label("🔧 录屏设置");
        title.setTextFill(COLOR_TEXT_MAIN);
        title.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 18));

        // 分割线
        Separator separator = new Separator();
        separator.setStyle("-fx-background-color: rgba(255,255,255,0.08);");

        /**
         * 录屏设置：
         * 录制麦克风声音
         * 录制系统声音
         * 
         * 窗口录制、全屏录制、指定窗口录制
         * 
         * 清晰度
         * 480p，4mbps
         * 720p，8mbps
         * 1080p，16mbps
         * 
         * 自定义分配率和码率
         * 1mbps、2mbps、4mbps、8mbps、16mbps
         * 
         * 帧率
         * 30fps、45fps、60fps
         * 
         * 录屏隐私保护
         * 消息通知、控制中心、状态栏信息，不在视频中显示
         * 
         * 鼠标高亮显示
         * 硬件加速（GPU）
         * 
         * 息屏暂停录制
         * 息屏暂停录制，亮屏恢复，息屏超6分钟自动停止
         * 
         * 控制方式
         * 流体云、字幕窗口、消息通知
         * 
         * 字幕大小显示
         * 12px、18px、24px、28px、32px
         * 
         * 字幕透明度显示
         * 75％、85％、90％、95％、100％
         * 
         * 视频编码
         * H.264（兼容性好）
         * H.265（视频文件较小）
         */
        // ================== 设置项 ==================
        // 实例化配置
        HBox dataRow = createSettingRow("📡移动数据", "运营商上传下载数据", offLine.isDataOnLine(), "isDataOnLine");
        // HBox audioRow = createSettingRow("🔊 录制系统声音", "内部播放的声音",
        // ConfigOffLine.isSystemSoundEnabled(),"isSystemSoundEnabled");
        HBox micRow = createSettingRow("🎤 录制麦克风", "语音解说", ConfigOffLine.isMicEnabled(), "isMicEnabled");
        // HBox HPVideoRow = createSettingRow(" 清晰度", "480p，4mbps（低） 720p，8mbps（中）
        // 1080p，16mbps（高）", true);
        HBox vioMsgRow = createSettingRow("🧿 录屏隐私保护", "消息通知、控制中心、状态栏信息，不在视频中显示", ConfigOffLine.isVioMessage(),
                "isVioMessage");
        // HBox camRow = createSettingRow("📸 摄像头画中画", "在角落显示你的人像", offLine.isOpenCam(),
        // "isOpenCam");
        HBox closeeRecRow = createSettingRow("📹 息屏暂停录制", "息屏暂停录制，超时 3分钟 自动停止", ConfigOffLine.isCloseRecder(),
                "isCloseRecder");
        // HBox cursorRow = createSettingRow("🖱️ 显示鼠标指针", "录制画面中高亮鼠标点击",
        // ConfigOffLine.isShowCursor(), "isShowCursor");
        HBox hwRow = createSettingRow("⚡ 硬件加速编码", "使用 GPU 提升录制性能", ConfigOffLine.isOpenHw(), "isOpenHw");
        HBox ffmpegRow = createSettingRow("🚬自动嵌入字幕", "手动编辑识别好的字幕并嵌入到视频中", ConfigOffLine.isOpenFfmpeg(),
                "isOpenFfmpeg");

        // ================== 底部按钮 ==================
        HBox buttonBox = new HBox(15);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);
        buttonBox.setPadding(new Insets(10, 0, 0, 0));

        // 取消按钮
        Button btnCancel = new Button("取消");
        btnCancel.setStyle(
                "-fx-background-color: rgba(255,255,255,0.05);" +
                        "-fx-text-fill: " + toRgba(COLOR_TEXT_SUB) + ";" +
                        "-fx-background-radius: 12;" +
                        "-fx-padding: 10 24;" +
                        "-fx-cursor: hand;");
        btnCancel.setOnAction(e -> primaryStage.close());

        // 🌟 保存按钮（复刻图片里的渐变质感）
        Button btnSave = new Button("保存设置");
        // 使用从深灰紫到亮紫的线性渐变
        // LinearGradient btnGradient = new LinearGradient(
        // 0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
        // new Stop(0, Color.web("#3B3544")), // 左侧深色
        // new Stop(1, COLOR_HIGHLIGHT) // 右侧亮紫
        // );

        // 因为 Button 的 Style 无法直接写渐变对象，所以用 CSS 字符串的方式
        // btnSave.setStyle(btnGradient.toString());
        btnSave.setStyle(
                "-fx-background-color: linear-gradient(to bottom right, #3B3544, #7B4DE0);" +
                        "-fx-text-fill: white;" +
                        "-fx-background-radius: 12;" +
                        "-fx-padding: 10 24;" +
                        "-fx-cursor: hand;" +
                        "-fx-font-weight: bold;");

        // 给保存按钮加一个外层的发光效果（模仿图片最外圈的淡紫色）
        DropShadow btnGlow = new DropShadow();
        btnGlow.setColor(Color.web("#7B4DE0", 0.6));
        btnGlow.setRadius(15);
        btnGlow.setSpread(0.2);
        btnSave.setEffect(btnGlow);

        btnSave.setOnAction(e -> {
            MainApp.subtitleOverlay.showStatusMessage("录屏设置", "设置已保存", 3000);
            // 写入文件保存设置
            offLine.save();
            primaryStage.close();
        });

        ObservableList<Node> childBtnBox = buttonBox.getChildren();
        childBtnBox.add(btnCancel);
        childBtnBox.add(btnSave);

        // 组装
        ObservableList<Node> children = vbxPane.getChildren();
        children.add(dataRow);
        // children.add(audioRow);
        children.add(micRow);
        children.add(vioMsgRow);
        // children.add(camRow);
        children.add(closeeRecRow);
        // children.add(cursorRow);
        children.add(hwRow);
        children.add(ffmpegRow);

        // 滚动条
        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setStyle(
                "-fx-background-color: " + toRgba(COLOR_BG) + ";" +
                        "-fx-background-radius: 24;" +
                        "-fx-border-color: rgba(51, 51, 51, 0.15);" + // 图片外的淡紫光环
                        "-fx-border-radius: 24;" +
                        "-fx-border-width: 2;");
        scrollPane.setContent(vbxPane);
        // 垂直滚动条按需显示
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        // 水平滚动条按需显示
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.autosize();
        scrollPane.setFitToWidth(true);// 内容宽度自适应

        ObservableList<Node> rootChild = root.getChildren();
        rootChild.add(title);
        rootChild.add(separator);
        rootChild.add(scrollPane);
        rootChild.add(buttonBox);

        // 窗口设置
        Scene scene = new Scene(root, 480, 450);
        scene.setFill(Color.TRANSPARENT);
        primaryStage.setScene(scene);
        // 设置统一图标
        SystemTrayIcon systemTrayIcon = new SystemTrayIcon();
        systemTrayIcon.showIcon(primaryStage);
        primaryStage.show();
    }

    private HBox createSettingRow(String labelText, String descText, boolean defaultState, String str) {
        HBox row = new HBox(15);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(8, 0, 8, 0));

        VBox textBox = new VBox(3);
        Label label = new Label(labelText);
        // label.setTextFill(COLOR_TEXT_MAIN);
        label.setFont(Font.font("Microsoft YaHei", FontWeight.BOLD, 14));

        Label desc = new Label(descText);
        // desc.setTextFill(COLOR_TEXT_SUB);
        desc.setFont(Font.font("Microsoft YaHei", 12));

        textBox.getChildren().addAll(label, desc);
        HBox.setHgrow(textBox, Priority.ALWAYS);

        ToggleButton toggle = createToggleSwitch(defaultState, str);
        row.getChildren().addAll(textBox, toggle);
        toggle.getToggleGroup();
        return row;
    }

    private ToggleButton createToggleSwitch(boolean defaultState, String switchStr) {
        ToggleButton toggle = new ToggleButton();
        toggle.setPrefSize(48, 26);
        toggle.setMinSize(48, 26);
        toggle.setMaxSize(48, 26);
        toggle.setSelected(defaultState);

        Rectangle knob = new Rectangle(20, 20);
        knob.setArcWidth(20);
        knob.setArcHeight(20);
        knob.setFill(Color.WHITE); // 圆点始终保持纯白

        StackPane toggleContainer = new StackPane();
        toggleContainer.setPrefSize(48, 26);
        StackPane.setAlignment(knob, Pos.CENTER_LEFT);
        StackPane.setMargin(knob, new Insets(0, 0, 0, 3));
        toggleContainer.getChildren().add(knob);

        toggle.setGraphic(toggleContainer);
        toggle.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

        updateToggleStyle(toggle, knob, defaultState);

        switch (switchStr) {
            case "isDataOnLine":
                toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
                    // 更新配置文件相关属性
                    offLine.setDataOnLine(newVal);
                    updateToggleStyle(toggle, knob, newVal);
                });
                break;
            // case "isSystemSoundEnabled":
            // toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
            // 更新配置文件相关属性
            // offLine.setSystemSoundEnabled(newVal);
            // updateToggleStyle(toggle, knob, newVal);
            // });
            // break;
            case "isMicEnabled":
                toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
                    // 更新配置文件相关属性
                    offLine.setMicEnabled(newVal);
                    updateToggleStyle(toggle, knob, newVal);
                });
                break;
            // case "isShowCursor":
            // toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
            // 更新配置文件相关属性
            // offLine.setShowCursor(newVal);
            // updateToggleStyle(toggle, knob, newVal);
            // });
            // break;

            case "isVioMessage":
                toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
                    // 更新配置文件相关属性
                    offLine.setVioMessage(newVal);
                    updateToggleStyle(toggle, knob, newVal);
                });
                break;

            // case "isFlayWindow":
            // toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
            // 更新配置文件相关属性
            // offLine.setFlayWindow(newVal);
            // updateToggleStyle(toggle, knob, newVal);
            // });
            // break;

            case "isCloseRecder":
                toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
                    // 更新配置文件相关属性
                    offLine.setCloseRecder(newVal);
                    updateToggleStyle(toggle, knob, newVal);
                });
                break;

            case "isOpenHw":
                toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
                    // 更新配置文件相关属性
                    offLine.setOpenHw(newVal);
                    updateToggleStyle(toggle, knob, newVal);
                });
                break;

            // case "isOpenCam":
            // toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
            // 更新配置文件相关属性
            // offLine.setOpenCam(newVal);
            // updateToggleStyle(toggle, knob, newVal);
            // });
            // break;

            case "isOpenFfmpeg":
                toggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
                    // 更新配置文件相关属性
                    offLine.setOpenFfmpeg(newVal);
                    updateToggleStyle(toggle, knob, newVal);
                });
                break;

            default:
                MainApp.subtitleOverlay.showStatusMessage("录屏设置", "未识别的设置！", 3000);
                break;
        }

        return toggle;

    }

    private void updateToggleStyle(ToggleButton toggle, Rectangle knob, boolean isOn) {
        if (isOn) {
            // 开启：亮紫色
            toggle.setStyle(
                    "-fx-background-color: " + toRgba(COLOR_HIGHLIGHT) + ";" +
                            "-fx-background-radius: 15;" +
                            "-fx-padding: 0;" +
                            "-fx-cursor: hand;");
            StackPane.setAlignment(knob, Pos.CENTER_RIGHT);
            StackPane.setMargin(knob, new Insets(0, 3, 0, 0));
        } else {
            // 关闭：深色
            toggle.setStyle(
                    "-fx-background-color: " + toRgba(COLOR_TOGGLE_OFF) + ";" +
                            "-fx-background-radius: 15;" +
                            "-fx-padding: 0;" +
                            "-fx-cursor: hand;" +
                            "-fx-border-color: rgba(255,255,255,0.05);" +
                            "-fx-border-radius: 15;");
            StackPane.setAlignment(knob, Pos.CENTER_LEFT);
            StackPane.setMargin(knob, new Insets(0, 0, 0, 3));
        }
    }

    // 辅助方法：将 Color 转为 rgba 字符串，方便 JavaFX CSS 使用
    private String toRgba(Color color) {
        return String.format("rgba(%d, %d, %d, %.2f)",
                (int) (color.getRed() * 255), (int) (color.getGreen() * 255), (int) (color.getBlue() * 255),
                color.getOpacity());
    }

}