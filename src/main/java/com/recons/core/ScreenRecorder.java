package com.recons.core;

import org.bytedeco.ffmpeg.global.avcodec;
import org.bytedeco.ffmpeg.global.avutil;
import org.bytedeco.javacv.FFmpegFrameRecorder;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.Java2DFrameConverter;
import org.bytedeco.opencv.global.opencv_core;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.recons.MainApp;
import com.recons.asr.AudioDispatcher;
import com.recons.free.ui.FlayTopCloud;
import com.recons.shell.JavaPowershell;
import com.recons.util.ConfigOffLine;

import javafx.scene.control.Button;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 屏幕录制器 - 负责屏幕画面采集和音视频编码
 */
public class ScreenRecorder {
    private static final Logger logger = LoggerFactory.getLogger(ScreenRecorder.class);

    private static FFmpegFrameRecorder recorder;
    private JavaPowershell powershell;

    private Robot robot;
    private Rectangle captureArea;
    private String outputFilePath;
    private int captureWidth;
    private int captureHeight;

    private AudioDispatcher audioDispatcher;
    private BlockingQueue<byte[]> audioQueue;

    private ScheduledExecutorService frameScheduler;
    private ExecutorService audioExecutor;

    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private final AtomicBoolean isPaused = new AtomicBoolean(false);

    private long startTime;
    private long pausedDuration = 0;
    private long pauseStartTime = 0;

    private Java2DFrameConverter frameConverter;

    private static final String WATERMARK_TEXT = "RecOns 屏幕录制";
    private static final int VIDEO_FPS = 90 / 3;
    private static final int VIDEO_BITRATE = 14 * 1024 * 1024; // &#^#& 14Mbps
    private static final int AUDIO_SAMPLE_RATE = 16000; // &#^#& Vosk统一格式
    private static final int AUDIO_CHANNELS = 1; // &#^#& Vosk统一格式

    private static final int AUDIO_BITRATE = 128000;

    /**
     * 构造函数
     * 
     * @param x               录制区域起始X
     * @param y               录制区域起始Y
     * @param width           录制区域宽度
     * @param height          录制区域高度
     * @param outputPath      输出MP4文件路径
     * @param audioDispatcher 音频分发器
     */
    public ScreenRecorder(int x, int y, int width, int height, String outputPath, AudioDispatcher audioDispatcher)
            throws AWTException {
        this.captureArea = new Rectangle(x, y, width, height);
        this.outputFilePath = outputPath;
        this.audioDispatcher = audioDispatcher;
        this.captureHeight = makeEven(height);
        this.captureWidth = makeEven(width);
        this.frameConverter = new Java2DFrameConverter();
        this.robot = new Robot();

        // &#^#& 确保输出目录存在
        File outputFile = new File(outputPath);
        File parentDir = outputFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }
    }

    private int makeEven(int value) {
        return (value >> 1) << 1;
    }

    /**
     * 开始录制
     */
    public boolean start() {
        if (isRunning.get()) {
            return false;
        }

        try {
            // 重新加载配置
            ConfigOffLine.load();
            initRecorder();

            isRunning.set(true);
            isPaused.set(false);
            startTime = System.currentTimeMillis();
            pausedDuration = 0;

            startVideoCapture();
            startAudioCapture();

            logger.info("屏幕录制已开始，区域: {}x{}+{}+{}", captureWidth, captureHeight, captureArea.x, captureArea.y);
            return true;

        } catch (Exception e) {
            logger.error("启动录制失败", e);
            return false;
        }
    }

    /**
     * 初始化录屏参数
     *
     * @throws Exception
     */
    private void initRecorder() throws Exception {
        recorder = new FFmpegFrameRecorder(outputFilePath, captureWidth, captureHeight);
        recorder.setFormat("mp4");

        recorder.setVideoCodec(avcodec.AV_CODEC_ID_H264);

        powershell = new JavaPowershell();

        String powershellCommand = powershell.powershellCommand("SelectVideoVName");
        boolean IsContains = powershellCommand.contains("AMD Radeon");
        if (IsContains) {
            recorder.setVideoCodecName("h264_amf");
        } else {
            recorder.setVideoCodecName("h264_nvenc");
        }
        logger.info("当前显卡 GPU ：{}", powershellCommand);
        logger.info("当前 VideoCodecName：{}", recorder.getVideoCodecName());
        recorder.setFrameRate(VIDEO_FPS);
        recorder.setVideoBitrate(VIDEO_BITRATE);
        recorder.setVideoOption("tune", "zerolatency");
        recorder.setVideoOption("usage", "transcoding");
        // recorder.setVideoOption("preset", "ultrafast");
        // recorder.setVideoOption("crf", "14"); // 恒定质量模式，18 为高质量
        recorder.setGopSize(VIDEO_FPS * 2);
        boolean openHw = ConfigOffLine.isOpenHw();
        // GPU 硬件加速
        if (openHw) {
            int cudaOnDicCount = opencv_core.getCudaEnabledDeviceCount();
            logger.info("cuda数量：{}", cudaOnDicCount);
            if (cudaOnDicCount <= 0) {
                MainApp.subtitleOverlay.showStatusMessage("⚠️ 检查 GPU 硬件加速", "当前环境不支持", pausedDuration);
            } else {
                recorder.setOption("hwaccel", "cuda");
            }
        }
        // 录制时显示鼠标
        boolean showCursor = ConfigOffLine.isShowCursor();
        if (showCursor) {
            recorder.setOption("draw_mouse", "1");
            // recorder.setOption("capture_cursor", "1");
            MainApp.subtitleOverlay.showStatusMessage("⚠️ 检查 录制鼠标指针", "当前不支持配置", pausedDuration);
        }

        boolean systemSoundEnabled = ConfigOffLine.isSystemSoundEnabled();
        if (!systemSoundEnabled) {
            MainApp.subtitleOverlay.showStatusMessage("⚠️ 检查 系统声音设置", "系统声音录制已关闭，录屏设置中开启", pausedDuration);
        } else {
            recorder.setAudioCodec(avcodec.AV_CODEC_ID_AAC);
            recorder.setAudioChannels(AUDIO_CHANNELS);
            recorder.setSampleRate(AUDIO_SAMPLE_RATE);
            recorder.setAudioBitrate(AUDIO_BITRATE);
            recorder.setSampleFormat(avutil.AV_SAMPLE_FMT_FLT);
        }
        recorder.start();
        logger.info("FFmpeg录制器初始化完成, 视频: {}x{}, 音频: {}Hz {}ch",
                captureWidth, captureHeight, AUDIO_SAMPLE_RATE, AUDIO_CHANNELS);
    }

    /**
     * 启动视频帧采集
     */
    private void startVideoCapture() {
        frameScheduler = Executors.newSingleThreadScheduledExecutor();
        long frameInterval = 1000 / VIDEO_FPS;
        boolean closeRecder = ConfigOffLine.isCloseRecder();
        frameScheduler.scheduleAtFixedRate(() -> {
            if (!isRunning.get() || isPaused.get()) {
                return;
            }

            try {
                long captureTime = System.currentTimeMillis();
                BufferedImage screenCapture = robot.createScreenCapture(captureArea);

                if (screenCapture.getWidth() != captureWidth || screenCapture.getHeight() != captureHeight) {
                    BufferedImage resized = new BufferedImage(captureArea.width, captureArea.height,
                            BufferedImage.TYPE_3BYTE_BGR);
                    java.awt.Graphics2D g = resized.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    Font watermarkFont = new Font("SansSerif", Font.BOLD, 28);

                    g.drawImage(screenCapture, 0, 0, captureArea.width, captureArea.height, null);

                    // &#^#& 绘制右下角水印
                    g.setFont(watermarkFont);
                    FontMetrics fm = g.getFontMetrics();
                    int wmX = captureArea.width - fm.stringWidth(WATERMARK_TEXT) - 20;
                    int wmY = captureArea.height - 20;
                    g.setColor(new Color(0, 0, 0, 80));
                    g.drawString(WATERMARK_TEXT, wmX + 1, wmY + 1);
                    g.setColor(new Color(255, 255, 255, 160));
                    g.drawString(WATERMARK_TEXT, wmX, wmY);

                    g.dispose();
                    screenCapture = resized;
                }

                Frame frame = frameConverter.convert(screenCapture);
                if (frame != null) {
                    int screenRgb = screenCapture.getRGB(0, 1);
                    audioDispatcher.setScreenRGB(screenRgb);
                    calcIsActiveTime(closeRecder, screenRgb);
                    synchronized (recorder) {
                        long timestamp = (captureTime - startTime - pausedDuration) * 1000;
                        recorder.setTimestamp(timestamp);
                        recorder.record(frame);
                    }
                }
            } catch (Exception e) {
                logger.error("视频帧捕获失败", e);
                // e.printStackTrace();
            }
        }, 0, frameInterval, TimeUnit.MILLISECONDS);

    }

    private void calcIsActiveTime(boolean closeRecder, int isBlackSceen) throws InterruptedException {
        // 息屏设置
        if (closeRecder) {
            boolean isActive = true;

            // logger.warn("屏幕值：{}", isBlackSceen);
            // 屏幕坐标值：-13748938
            // 屏幕坐标值：-13024701
            // 屏幕坐标值：-13617608

            if (isBlackSceen < -15132133) {
                isActive = false;
            }

            if (isBlackSceen <= -13024701 && isBlackSceen >= -13748938) {
                isActive = false;
            }

            // 执行暂停录制，超时停止录制
            if (!isActive) {
                logger.info("🔒 已锁屏 ⏸ 暂停");
                MainApp.subtitleOverlay.show();
                // 暂停录制
                MainApp.recordingManager.pauseRecording();
                // 流体云 更新显示状态
                MainApp.subtitleOverlay.geFlayTopCloudByBtnRecord();
            }
        }
    }

    /**
     * 启动音频采集与编码
     */
    private void startAudioCapture() {
        audioQueue = audioDispatcher.registerConsumer();
        audioExecutor = Executors.newSingleThreadExecutor();

        audioExecutor.submit(() -> {
            boolean firstPacket = true;
            try {
                while (isRunning.get()) {
                    if (isPaused.get()) {
                        Thread.sleep(1000);
                        continue;
                    }

                    byte[] data = audioQueue.poll(63 + 2, TimeUnit.MILLISECONDS);
                    if (data != null && data.length > 0) {
                        if (firstPacket) {
                            logger.info("ScreenRecorder 收到第一个音频包，大小: {} bytes", data.length);
                            firstPacket = false;
                        }

                        synchronized (recorder) {
                            recordAudioData(data, data.length);
                        }
                    }
                }
            } catch (Exception e) {
                if (isRunning.get()) {
                    logger.error("音频捕获失败", e);
                }
            }
        });
    }

    /**
     * 录制音频数据
     */
    private void recordAudioData(byte[] data, int length) {
        try {
            int sampleCount = length / 2;

            ShortBuffer shortBuffer = ByteBuffer.wrap(data, 0, length)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer();

            float[] floatSamples = new float[sampleCount];
            for (int i = 0; i < sampleCount; i++) {
                floatSamples[i] = shortBuffer.get(i) / 32768.0f;
            }

            Frame audioFrame = new Frame();
            audioFrame.sampleRate = AUDIO_SAMPLE_RATE;
            audioFrame.audioChannels = AUDIO_CHANNELS;
            audioFrame.samples = new Buffer[] {
                    ByteBuffer.allocateDirect(sampleCount * 4)
                            .order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().put(floatSamples).flip()
            };

            long timestamp = (System.currentTimeMillis() - startTime - pausedDuration) * 1000;
            recorder.setTimestamp(timestamp);
            recorder.record(audioFrame);
        } catch (Exception e) {
            logger.error("音频录制失败", e);
        }
    }

    /**
     * 暂停录制
     */
    public void pause() {
        if (!isRunning.get() || isPaused.get()) {
            return;
        }

        isPaused.set(true);
        pauseStartTime = System.currentTimeMillis();
        logger.info("录制已暂停");
    }

    /**
     * 恢复录制
     */
    public void resume() {
        if (!isRunning.get() || !isPaused.get()) {
            return;
        }

        pausedDuration += System.currentTimeMillis() - pauseStartTime;
        isPaused.set(false);
        logger.info("录制已恢复");
    }

    /**
     * 停止录制
     */
    public void stop() {
        if (!isRunning.get())
            return;

        isRunning.set(false);

        // &#^#& 关闭线程池
        if (frameScheduler != null) {
            frameScheduler.shutdown();
            try {
                frameScheduler.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {

            }
        }

        if (audioExecutor != null) {
            audioExecutor.shutdown();
            try {
                audioExecutor.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {

            }
        }

        // &#^#& 关闭录制器
        try {
            synchronized (recorder) {
                recorder.stop();
                recorder.release();
            }
            logger.info("录制已停止，文件保存至: {}", outputFilePath);
        } catch (Exception e) {
            logger.error("关闭录制器失败", e);
        }
    }

    /**
     * 是否在录制
     */
    public boolean isRecording() {
        return isRunning.get();
    }

    /**
     * 是否暂停录制
     */
    public boolean isPaused() {
        return isPaused.get();
    }

    /**
     * 获取输出文件路径
     */
    public String getOutputFilePath() {
        return outputFilePath;
    }
}
