package com.subtitlerecorder.free.ui;

/**
 * 录制设置 - 单例模式保存用户配置
 */
public class RecordingSettings {
    private static RecordingSettings instance;
    
    private boolean fullScreen = true;
    private int captureX = 0;
    private int captureY = 0;
    private int captureWidth = 1920;
    private int captureHeight = 1080;
    
    private String modelPath = "models/vosk-model-cn-0.22";
    
    private RecordingSettings() {
        // 默认初始化为主屏幕分辨率
        java.awt.GraphicsEnvironment ge = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment();
        java.awt.Rectangle bounds = ge.getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        captureX = bounds.x;
        captureY = bounds.y;
        captureWidth = bounds.width;
        captureHeight = bounds.height;
    }
    
    public static RecordingSettings getInstance() {
        if (instance == null) {
            instance = new RecordingSettings();
        }
        return instance;
    }
    
    public void setCaptureArea(int x, int y, int width, int height) {
        this.captureX = x;
        this.captureY = y;
        this.captureWidth = width;
        this.captureHeight = height;
    }

    public boolean isFullScreen() {
        return fullScreen;
    }

    public void setFullScreen(boolean fullScreen) {
        this.fullScreen = fullScreen;
    }

    public int getCaptureX() {
        return captureX;
    }

    public int getCaptureY() {
        return captureY;
    }

    public int getCaptureWidth() {
        return captureWidth;
    }

    public int getCaptureHeight() {
        return captureHeight;
    }

    public String getModelPath() {
        return modelPath;
    }

    public void setModelPath(String modelPath) {
        this.modelPath = modelPath;
    }
}