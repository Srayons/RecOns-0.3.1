package com.subtitlerecorder;

import com.subtitlerecorder.core.RecordingManager;
import com.subtitlerecorder.free.ui.SubtitleOverlay;
import com.subtitlerecorder.free.ui.SystemTrayIcon;
import com.subtitlerecorder.util.GlobalKeyListener;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Frame;
import java.awt.SystemTray;
import java.net.ServerSocket;

import javax.swing.JOptionPane;

/**
 * JavaFX语音字幕录屏软件 v0.3.1
 * 纯悬浮字幕界面模式，无主窗口
 * 基于JavaFX + JavaCV/FFmpeg + Vosk本地离线语音识别
 * 全局快捷键：F9=开始/停止录制，F10=暂停/恢复
 */
public class MainApp extends Application {
    private static final Logger logger = LoggerFactory.getLogger(MainApp.class);

    public static SubtitleOverlay subtitleOverlay;
    public static RecordingManager recordingManager;
    public static GlobalKeyListener keyListener;

    @Override
    public void start(Stage primaryStage) {
        logger.info("RecOns 屏幕录制 v0.3.1 (纯悬浮字幕模式)...");

        // &#^#& 初始化悬浮字幕窗口
        subtitleOverlay = new SubtitleOverlay(primaryStage);
        // &#^#& 初始化录制管理器
        recordingManager = new RecordingManager();
        subtitleOverlay.show();

        // 用一个隐藏的 owner 窗口，避免任务栏出现额外图标
        // Stage hidden = new Stage();
        // hidden.setOpacity(0);
        // hidden.setWidth(0);
        // hidden.setHeight(0);
        // hidden.show();

        // IslandWindow island = new IslandWindow(hidden);
        // island.show();

        // &#^#& 初始化系统托盘图标（如果支持）
        if (SystemTray.isSupported()) {
            SystemTrayIcon trayIcon = new SystemTrayIcon();
            trayIcon.install();
            trayIcon.showIcon(primaryStage);
        }

        // &#^#& 注册全局快捷键监听器
        keyListener = new GlobalKeyListener();
        keyListener.start();

        // &#^#& 应用关闭时清理资源
        Platform.setImplicitExit(false);

        logger.info("软件启动成功，悬浮字幕窗口已显示");
        logger.info("快捷键：F9=开始/停止录制，F10=暂停/恢复");
    }

    public static void main(String[] args) throws Exception {
        try {
            ServerSocket socket = new ServerSocket(11651);
            logger.info("当前程序端口：{}", socket.getLocalPort());
            // &#^#& 1. 【关键】设置 JNA 编码为 UTF-8，防止中文乱码
            System.setProperty("jna.encoding", "UTF-8");
            launch(args);
        } catch (Exception e) {
            Frame frame = new Frame("RecOns屏幕录制");
            frame.setAlwaysOnTop(true);
            JOptionPane.showMessageDialog(frame, "已有程序在运行，如有问题联系开发者。暂不支持双开！", "RecOns屏幕录制",
                    JOptionPane.INFORMATION_MESSAGE);
            System.exit(0);
            Platform.exit();

            // subtitleOverlay = new SubtitleOverlay();
            // subtitleOverlay.showAlertMsg("RecOns屏幕录制", "已有程序在运行，如有问题联系开发者。暂不支持双开！");
        }
        // VoskMicStream micStream = new VoskMicStream();
        // micStream.createVoskMic();
    }

    @Override
    public void stop() throws Exception {
        if (keyListener != null) {
            keyListener.stop();
        }
        if (recordingManager != null) {
            recordingManager.shutdown();
        }
        super.stop();
    }
}