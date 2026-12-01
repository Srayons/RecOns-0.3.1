package com.subtitlerecorder.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

public class ConfigOffLine {
    private static boolean dataOnLine = false; // 移动数据
    private static boolean systemSoundEnabled = true; // 系统声音
    private static boolean micEnabled = true; // 麦克风
    private int recordMode = 0; // 0=全屏, 1=区域, 2=窗口
    private int resolutionIndex = 1; // 0=480p 4mbps, 1=720P 8mbps, 2=1080P 16mbps
    private int fpsIndex = 0; // 0=30fps, 1=45fps, 2=60fps
    private static boolean showCursor = false; // 显示鼠标指针
    private static boolean vioMessage = true; // 隐私保护，不显示其他通知
    private String modelPath = "models/vosk-model-small-cn-0.22";
    private String outputDir = "recordings";
    private String subtitleDir = "RecOns视频录制";
    // 字幕大小显示 12px、16px、18px、24px、28px、32px
    private int subtitleSize = 16;
    // 字幕透明度显示 75％、85％、90％、95％、100％
    private double opacitySize = 0.75;
    private boolean openCam = false; // 摄像头画中画
    private String openCamSize = "120*120";

    private static boolean flayWindow = true; // 流体云、字幕窗口、消息通知
    private static boolean closeRecder = false; // 息屏暂停录制，有效期六分钟，结束录制
    private static boolean openHw = false; // GPU 硬件加速
    // 视频编码 H.264（兼容性好） H.265（视频文件较小）
    private String videoCode = "H.264";
    // 编辑并自动嵌入字幕（弹框）
    private static boolean openFfmpeg = false;

    private static final File configFile = new File("config/settings.properties");
    // private static final Logger logger = LoggerFactory.getLogger(ConfigOffLine.class);

    public static void load() {
        try {
            if (!configFile.exists()) {
                configFile.getParentFile().mkdirs();
                configFile.createNewFile();
                return;
            }
            Properties prop = new Properties();
            prop.load(new FileInputStream(configFile));
            dataOnLine = Boolean.parseBoolean(prop.getProperty("dataOnLine"));
            // 常规设置
            systemSoundEnabled = Boolean.parseBoolean(prop.getProperty("systemSound"));
            micEnabled = Boolean.parseBoolean(prop.getProperty("micEnabled"));
            // recordMode = Integer.parseInt(prop.getProperty("recordMode"));
            // resolutionIndex = Integer.parseInt(prop.getProperty("resolutionIndex"));
            // fpsIndex = Integer.parseInt(prop.getProperty("fpsIndex"));
            showCursor = Boolean.parseBoolean(prop.getProperty("showCursor"));
            vioMessage = Boolean.parseBoolean(prop.getProperty("vioMessage"));
            // modelPath = prop.getProperty("modelPath");
            // outputDir = prop.getProperty("outputDir");
            // subtitleDir = prop.getProperty("subtitleDir");
            // subtitleSize = Integer.parseInt(prop.getProperty("subtitleSize"));
            // opacitySize = Double.parseDouble(prop.getProperty("opacitySize"));
            // 摄像头画中画
            // openCam = Boolean.parseBoolean(prop.getProperty("openCam"));
            // openCamSize = prop.getProperty("openCamSize");
            // 高级
            flayWindow = Boolean.parseBoolean(prop.getProperty("flayWindow"));
            closeRecder = Boolean.parseBoolean(prop.getProperty("closeRecder"));
            openHw = Boolean.parseBoolean(prop.getProperty("openHw"));
            // videoCode = prop.getProperty("videoCode");
            // 编辑并自动嵌入字幕（弹框）
            openFfmpeg = Boolean.parseBoolean(prop.getProperty("openFfmpeg"));
        } catch (Exception e) {

            e.printStackTrace();
        }
    }

    public void save() {
        try {
            configFile.getParentFile().mkdirs();
            Properties prop = new Properties();
            prop.setProperty("dataOnLine", String.valueOf(isDataOnLine()));
            // 常规设置
            prop.setProperty("systemSound", String.valueOf(isSystemSoundEnabled()));
            prop.setProperty("micEnabled", String.valueOf(isMicEnabled()));
            prop.setProperty("recordMode", String.valueOf(getRecordMode()));
            prop.setProperty("resolutionIndex", String.valueOf(getResolutionIndex()));
            prop.setProperty("fpsIndex", String.valueOf(getFpsIndex()));
            prop.setProperty("showCursor", String.valueOf(isShowCursor()));
            prop.setProperty("vioMessage", String.valueOf(isVioMessage()));
            prop.setProperty("modelPath", getModelPath());
            prop.setProperty("outputDir", getOutputDir());
            prop.setProperty("subtitleDir", getSubtitleDir());
            prop.setProperty("subtitleSize", String.valueOf(getSubtitleSize()));
            prop.setProperty("opacitySize", String.valueOf(getOpacitySize()));
            // 摄像头画中画
            prop.setProperty("openCam", String.valueOf(isOpenCam()));
            prop.setProperty("openCamSize", getOpenCamSize());
            // 高级
            prop.setProperty("flayWindow", String.valueOf(isFlayWindow()));
            prop.setProperty("closeRecder", String.valueOf(isCloseRecder()));
            prop.setProperty("openHw", String.valueOf(isOpenHw()));
            prop.setProperty("videoCode", getVideoCode());
            prop.setProperty("openFfmpeg", String.valueOf(isOpenFfmpeg()));

            prop.store(new FileOutputStream(configFile), "RecOns录屏设置");            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public boolean isDataOnLine() {
        return dataOnLine;
    }

    public void setDataOnLine(boolean dataOnLine) {
        ConfigOffLine.dataOnLine = dataOnLine;
    }

    public static boolean isSystemSoundEnabled() {
        return systemSoundEnabled;
    }

    public void setSystemSoundEnabled(boolean systemSoundEnabled) {
        ConfigOffLine.systemSoundEnabled = systemSoundEnabled;
    }

    public static boolean isMicEnabled() {
        return micEnabled;
    }

    public void setMicEnabled(boolean micEnabled) {
        ConfigOffLine.micEnabled = micEnabled;
    }

    public int getRecordMode() {
        return recordMode;
    }

    public void setRecordMode(int recordMode) {
        this.recordMode = recordMode;
    }

    public int getResolutionIndex() {
        return resolutionIndex;
    }

    public void setResolutionIndex(int resolutionIndex) {
        this.resolutionIndex = resolutionIndex;
    }

    public int getFpsIndex() {
        return fpsIndex;
    }

    public void setFpsIndex(int fpsIndex) {
        this.fpsIndex = fpsIndex;
    }

    public static boolean isShowCursor() {
        return showCursor;
    }

    public void setShowCursor(boolean showCursor) {
        ConfigOffLine.showCursor = showCursor;
    }

    public static boolean isVioMessage() {
        return vioMessage;
    }

    public void setVioMessage(boolean vioMessage) {
        ConfigOffLine.vioMessage = vioMessage;
    }

    public String getModelPath() {
        return modelPath;
    }

    public void setModelPath(String modelPath) {
        this.modelPath = modelPath;
    }

    public String getOutputDir() {
        return outputDir;
    }

    public void setOutputDir(String outputDir) {
        this.outputDir = outputDir;
    }

    public String getSubtitleDir() {
        return subtitleDir;
    }

    public void setSubtitleDir(String subtitleDir) {
        this.subtitleDir = subtitleDir;
    }

    public int getSubtitleSize() {
        return subtitleSize;
    }

    public void setSubtitleSize(int subtitleSize) {
        this.subtitleSize = subtitleSize;
    }

    public double getOpacitySize() {
        return opacitySize;
    }

    public void setOpacitySize(double opacitySize) {
        this.opacitySize = opacitySize;
    }

    public boolean isOpenCam() {
        return openCam;
    }

    public void setOpenCam(boolean openCam) {
        this.openCam = openCam;
    }

    public String getOpenCamSize() {
        return openCamSize;
    }

    public void setOpenCamSize(String openCamSize) {
        this.openCamSize = openCamSize;
    }

    public static boolean isFlayWindow() {
        return flayWindow;
    }

    public void setFlayWindow(boolean flayWindow) {
        ConfigOffLine.flayWindow = flayWindow;
    }

    public static boolean isCloseRecder() {
        return closeRecder;
    }

    public void setCloseRecder(boolean closeRecder) {
        ConfigOffLine.closeRecder = closeRecder;
    }

    public static boolean isOpenHw() {
        return openHw;
    }

    public void setOpenHw(boolean openHw) {
        ConfigOffLine.openHw = openHw;
    }

    public String getVideoCode() {
        return videoCode;
    }

    public void setVideoCode(String videoCode) {
        this.videoCode = videoCode;
    }

    public static boolean isOpenFfmpeg() {
        return openFfmpeg;
    }

    public void setOpenFfmpeg(boolean openFfmpeg) {
        ConfigOffLine.openFfmpeg = openFfmpeg;
    }

}
