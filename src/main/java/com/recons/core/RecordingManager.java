package com.recons.core;

import javafx.application.Platform;
import javax.sound.sampled.*;

import org.apache.commons.lang.ArrayUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.recons.MainApp;
import com.recons.asr.AudioDispatcher;
import com.recons.asr.VoskASR;
import com.recons.free.ui.SystemTrayIcon;
import com.recons.shell.JavaPowershell;
import com.recons.util.ConfigOffLine;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 录制管理器 - 负责协调录屏、录音、语音识别的工作流程
 * v0.3.1 适配纯悬浮字幕界面
 */
public class RecordingManager {

    private ScreenRecorder screenRecorder;
    private VoskASR voskASR;
    private AudioDispatcher audioDispatcher;
    private boolean isRecording = false;
    private boolean isPaused = false;
    private long recordingStartTime;
    private long pausedDuration = 0;
    private long lastPauseTime = 0;

    private TargetDataLine audioLine;
    private JavaPowershell powershell;

    private String timestamp;
    private String outputVideoPath;
    private String outputSrtPath;
    private static final String parentFile = "recordings";
    private static final String file_suffix = "record_finshed_";

    private List<SubtitleItem> subtitles = new ArrayList<>();

    // &#^#& 字幕分段逻辑
    private StringBuilder currentSentence = new StringBuilder();
    private long sentenceStartTime = 0;
    private static final int MAX_SENTENCE_LENGTH = 26; // &#^#& 单句最大字数，避免太长
    private static final long MAX_SENTENCE_DURATION_MS = 4000; // &#^#& 单句最长4秒，避免超时
    private static final long SILENCE_THRESHOLD_MS = 1200; // &#^#& 静音1.2秒以上断句
    private static final float INPUT_SAMPLETATE = 16000f;
    // &#^#& 音频采样率，windos默认 44kHz，Vosk要求16kHz
    // 目标音频格式：Vosk要求 16kHz, 16bit, 单声道, PCM（小端序）
    private static final AudioFormat AUDIO_FORMAT = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, INPUT_SAMPLETATE,
            16, 1,
            2, INPUT_SAMPLETATE, false);

    private Thread timeUpdateThread;
    private long lastFinalResultTime = 0;

    private static final Logger logger = LoggerFactory.getLogger(RecordingManager.class);

    public RecordingManager() {
        voskASR = new VoskASR();
        // &#^#& 提前初始化ASR模型，避免开始录制时加载卡顿
        new Thread(() -> {
            try {
                if (voskASR.isModelExists()) {
                    voskASR.init();
                    setupASRCallbacks();
                    // &#^#& 静态调用
                    MainApp.subtitleOverlay.showStatusMessage("✅ 语音模型加载完成", "按F9开始录制，或滑动到浮窗点击录制",
                            2000);
                }
            } catch (Exception e) {
                // &#^#& 静态调用
                MainApp.subtitleOverlay.showStatusMessage("❌ 语音模型加载失败", "请检查文件完整性或网络连接",
                        2000);
                e.printStackTrace();
            }
        }, "ASR-Init-Thread").start();
    }

    /**
     * 检查模型是否存在
     */
    public boolean isModelExists() {
        return voskASR.isModelExists();
    }

    /**
     * 配置ASR回调
     */
    public void setupASRCallbacks() {
        // &#^#& 实时临时结果（识别中...）
        voskASR.setOnPartialResult(text -> {
            if (!isRecording || isPaused || text.isEmpty()) {
                return;
            }
            logger.info("临时识别反馈：{}", text);
            // &#^#& 静态调用
            Platform.runLater(() -> MainApp.subtitleOverlay.showFinalText(text));
        });

        // &#^#& 最终确认结果（一句话说完）
        voskASR.setOnFinalResult(text -> {
            if (!isRecording || isPaused || text.isEmpty()) {
                return;
            }
            logger.info("最终识别反馈：{}", text);
            Platform.runLater(() -> {
                long currentTime = getCurrentRecordingTime();
                lastFinalResultTime = System.currentTimeMillis();

                currentSentence.append(text);

                // &#^#& 判断是否需要分段（句号/问号/感叹号结尾，或达到最大长度，或超过最长时长）
                boolean shouldSplit = currentSentence.length() >= MAX_SENTENCE_LENGTH ||
                        (currentTime - sentenceStartTime) >= MAX_SENTENCE_DURATION_MS ||
                        text.endsWith("。") || text.endsWith("！") || text.endsWith("？") ||
                        text.endsWith(".") || text.endsWith("!") || text.endsWith("?");

                if (shouldSplit && currentSentence.length() > 1) {
                    // &#^#& 保存一句字幕
                    SubtitleItem item = new SubtitleItem();
                    String finalText = currentSentence.toString().trim();
                    // &#^#& 自动加标点（如果没有）
                    if (!finalText.endsWith("。") && !finalText.endsWith("？") &&
                            !finalText.endsWith("！") && !finalText.endsWith(".") &&
                            !finalText.endsWith("?") && !finalText.endsWith("!")) {
                        finalText += "。";
                    }
                    item.setText(finalText);
                    item.setStartTime(sentenceStartTime);
                    item.setEndTime(currentTime);
                    subtitles.add(item);

                    // &#^#& 更新悬浮窗显示最终结果
                    // &#^#& 静态调用
                    MainApp.subtitleOverlay.showFinalText(finalText);

                    // &#^#& 重置句子缓冲
                    currentSentence.setLength(0);
                    sentenceStartTime = currentTime;
                }
            });
        });

        voskASR.setOnError(e -> {
            Platform.runLater(() -> {
                // &#^#& 静态调用
                MainApp.subtitleOverlay.showStatusMessage("❌ 识别错误", e.getMessage(), 2000);
            });
        });
    }

    /**
     * 初始化音频设备 - 优化音频输入质量
     */
    private boolean initAudio() {
        try {
            boolean isMicEnabled = ConfigOffLine.isMicEnabled();
            if (!isMicEnabled) {
                return false;
            }

            // &#^#& Vosk要求的音频格式：16kHz, 16bit, 单声道, PCM有符号, 小端序
            AudioFormat format = AUDIO_FORMAT;
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);

            if (AudioSystem.isLineSupported(info)) {
                // &#^#& 尝试查找所有可用麦克风线路
                Mixer.Info[] mixerInfos = AudioSystem.getMixerInfo();
                for (Mixer.Info mixerInfo : mixerInfos) {
                    if (!mixerInfo.getName().contains("麦克风")) {
                        continue;
                    }
                    // &#^#& 打印当前麦克风线路信息
                    logger.info("初始化音频名称：" + mixerInfo.getName());
                    Mixer mixer = AudioSystem.getMixer(mixerInfo);
                    Line.Info[] lineInfos = mixer.getTargetLineInfo();
                    for (Line.Info lineInfo : lineInfos) {
                        if (lineInfo.getLineClass().equals(TargetDataLine.class)) {
                            try {
                                audioLine = (TargetDataLine) mixer.getLine(lineInfo);
                                audioLine.open(format, 4096); // &#^#& 即2KB缓冲区字节，减少延迟
                                MainApp.subtitleOverlay.showStatusMessage("✅ 麦克风初始化成功", mixerInfo.getName(), 2000);
                                return true;
                            } catch (Exception ignored) {
                                MainApp.subtitleOverlay.showStatusMessage("❌️ 音频出错：", ignored.getMessage(), 2000);
                                System.err.println("音频出错：" + ignored.getMessage());
                            }
                        }
                    }
                }
                throw new LineUnavailableException("未找到可用的麦克风设备，请检查麦克风是否已连接");
                // &#^#& 使用默认麦克风线路
            } else {
                audioLine = (TargetDataLine) AudioSystem.getLine(info);
                audioLine.open(format, 4096);
                MainApp.subtitleOverlay.showStatusMessage("✅ 麦克风初始化成功", "默认麦克风", 2000);
            }

            // &#^#& 尝试优化麦克风增益（可选）
            try {
                if (audioLine.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    // &#^#& 设置适中增益，避免过载爆音或声音太小
                    FloatControl gainControl = (FloatControl) audioLine.getControl(FloatControl.Type.MASTER_GAIN);
                    float maxGain = gainControl.getMaximum();
                    float minGain = gainControl.getMinimum();
                    gainControl.setValue(Math.min(maxGain, minGain));
                }
            } catch (Exception ignored) {
                System.out.println("执行麦克风增益失败：" + ignored);
            }

            return true;
        } catch (Exception e) {
            Platform.runLater(() -> {
                // &#^#& 静态调用
                MainApp.subtitleOverlay.showStatusMessage("❌ 麦克风初始化失败", e.getMessage(),
                        2000);
            });
            return false;
        }
    }

    /**
     * 开始录制
     */
    public boolean startRecording(int x, int y, int width, int height) {
        if (isRecording) {
            return false;
        }

        try {
            // 重新加载配置
            ConfigOffLine.load();
            // &#^#& 检查模型
            if (!voskASR.isModelExists()) {
                // &#^#& 静态调用
                Platform.runLater(() -> {
                    MainApp.subtitleOverlay.showStatusMessage("⚠️ 请先下载语音模型",
                            "VoSk/ASR（说明书在 models 目录） ", pausedDuration);
                });
                return false;
            }

            // 系统声音配置
            boolean systemSoundEnabled = ConfigOffLine.isSystemSoundEnabled();
            if (!systemSoundEnabled) {
                MainApp.subtitleOverlay.showStatusMessage("⚠️ 检查系统声音设置", "系统声音录制已关闭，在录屏设置中打开", pausedDuration);
                return false;
            }

            // &#^#& 初始化音频
            if (!initAudio()) {
                MainApp.subtitleOverlay.showStatusMessage("⚠️ 检查麦克风设置", "麦克风已关闭，在录制设置中打开", pausedDuration);
                return false;
            }

            // &#^#& 创建输出目录
            File outputDir = new File(parentFile);
            if (!outputDir.exists()) {
                outputDir.mkdirs();
            }

            // &#^#& 创建输出文件路径
            timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
            outputVideoPath = new File(outputDir, file_suffix + timestamp + ".mp4").getAbsolutePath();
            outputSrtPath = new File(outputDir, file_suffix + timestamp + ".srt").getAbsolutePath();

            // &#^#& 创建音频分发器（先创建但不启动）
            audioDispatcher = new AudioDispatcher(audioLine);

            // &#^#& 初始化屏幕录制器
            screenRecorder = new ScreenRecorder(x, y, width, height, outputVideoPath, audioDispatcher);

            // &#^#& 开始语音识别（注册 Vosk 消费者）
            voskASR.startRecognition(audioDispatcher, audioLine);

            // &#^#& 开始录音，然后启动分发器（确保消费者已注册）
            // 读取音频配置
            boolean micEnabled = ConfigOffLine.isMicEnabled();
            if (micEnabled) {
                logger.info("录音已开始...");
                audioLine.start();
            }

            if (!screenRecorder.start()) {
                throw new Exception("无法启动屏幕录制，请检查屏幕权限");
            }
            audioDispatcher.start();

            // &#^#& 如果ASR还没初始化则先初始化
            if (!voskASR.init()) {
                throw new Exception("语音识别模型初始化失败");
            }
            setupASRCallbacks();

            // &#^#& 重置字幕数据
            subtitles.clear();
            currentSentence.setLength(0);
            sentenceStartTime = 0;
            lastFinalResultTime = System.currentTimeMillis();

            recordingStartTime = System.currentTimeMillis();
            pausedDuration = 0;
            isPaused = false;
            isRecording = true;

            // &#^#& 更新UI状态
            // &#^#& 静态调用
            MainApp.subtitleOverlay.updateRecordingStatus(true, false);
            MainApp.subtitleOverlay.clearSubtitle();
            MainApp.subtitleOverlay.showStatusMessage("● 录制开始", "", 1000);

            // &#^#& 启动时间更新线程
            startTimeUpdateThread();

        } catch (Exception e) {
            e.printStackTrace();
            cleanup();
            // &#^#& 静态调用
            Platform.runLater(() -> {
                MainApp.subtitleOverlay.updateRecordingStatus(false, false);
                MainApp.subtitleOverlay.showStatusMessage("❌ 录制启动失败", e.getMessage(), 2000);
            });
            return false;
        }
        return true;
    }

    /**
     * 暂停录制
     */
    public void pauseRecording() {
        if (!isRecording || isPaused) {
            return;
        }

        isPaused = true;
        lastPauseTime = System.currentTimeMillis();

        // 暂停⏸
        if (screenRecorder != null) {
            screenRecorder.pause();
        }

        // vosk 暂停识别
        if (voskASR != null) {
            voskASR.pause();
        }

        // 暂停分发 ⏸
        if (audioDispatcher != null) {
            audioDispatcher.pause();
        }

        // &#^#& 静态调用
        MainApp.subtitleOverlay.updateRecordingStatus(true, true);
        MainApp.subtitleOverlay.showStatusMessage("⏸ 已暂停", "", 1000);
    }

    /**
     * 恢复录制
     */
    public void resumeRecording() {
        if (!isRecording || !isPaused) {
            return;
        }

        pausedDuration += System.currentTimeMillis() - lastPauseTime;
        isPaused = false;

        // 恢复 ▶
        if (screenRecorder != null) {
            screenRecorder.resume();
        }

        // 恢复识别
        if (voskASR != null) {
            voskASR.resume();
        }

        // 恢复分发
        if (audioDispatcher != null) {
            audioDispatcher.resume();
        }

        // &#^#& 静态调用
        MainApp.subtitleOverlay.updateRecordingStatus(true, false);
        MainApp.subtitleOverlay.showStatusMessage("● 录制恢复", "", 1000);
    }

    /**
     * 停止录制
     */
    public void stopRecording() {
        if (!isRecording) {
            return;
        }

        isRecording = false;

        try {
            // &#^#& 停止语音识别
            voskASR.stopRecognition();

            // &#^#& 停止录制
            if (screenRecorder != null) {
                screenRecorder.stop();
                screenRecorder = null;
            }

            // &#^#& 停止音频分发
            if (audioDispatcher != null) {
                audioDispatcher.stop();
                audioDispatcher = null;
            }

            if (audioLine != null) {
                audioLine.stop();
                audioLine.close();
                audioLine = null;
            }

            // &#^#& 处理最后剩余的字幕
            if (currentSentence.length() > 0) {
                SubtitleItem item = new SubtitleItem();
                String text = currentSentence.toString().trim();
                if (!text.endsWith("。") && !text.endsWith("？") && !text.endsWith("！")) {
                    text += "。";
                }
                item.setText(text);
                item.setStartTime(sentenceStartTime);
                item.setEndTime(getCurrentRecordingTime());
                subtitles.add(item);
                // &#^#& 静态调用
                MainApp.subtitleOverlay.showFinalText(text);
            }

            // &#^#& 导出SRT字幕文件
            exportSrtFile();

            // &#^#& 更新UI
            // &#^#& 静态调用
            MainApp.subtitleOverlay.updateRecordingStatus(false, false);
            MainApp.subtitleOverlay.recordingComplete(outputVideoPath, outputSrtPath);

            // &#^#& 显示消息
            SystemTrayIcon trayIcon = new SystemTrayIcon();
            trayIcon.showStatusMessage("保存文件：" + outputVideoPath + "\n" + "字幕文件：" + outputSrtPath);
            // 自动输出字幕
            File srtPath = new File(outputSrtPath);
            String name = srtPath.getName();
            logger.info("文件名称：{}", name);
            if (!srtPath.isDirectory()) {
                autoSubToSrt();
            }
        } catch (Exception e) {
            // &#^#& 静态调用
            MainApp.subtitleOverlay.showStatusMessage("❌ 停止录制出错", e.getMessage(), pausedDuration);
            e.printStackTrace();
        }
    }

    /**
     * 自动输出字幕
     */
    public void autoSubToSrt() {
        ConfigOffLine.load();
        boolean openFfmpeg = ConfigOffLine.isOpenFfmpeg();
        if (openFfmpeg) {
            // &#^#& 打开字幕文件到文本框中（录制设置）
            // 可编辑，确认自动嵌入
            BufferedReader reader = null;
            try {
                FileInputStream fileInputStream = new FileInputStream(outputSrtPath);
                InputStreamReader fileReader = new InputStreamReader(fileInputStream, "UTF-8");
                reader = new BufferedReader(fileReader);
                StringBuilder builder = new StringBuilder();
                String line;
                // boolean isReady = reader.ready();
                while ((line = reader.readLine()) != null) {
                    logger.info("字幕：{}", line);
                    builder.append(line + "\n");
                }
                MainApp.subtitleOverlay.geFlayTopCloudByBtnSubTitle(builder);
            } catch (FileNotFoundException e) {
                MainApp.subtitleOverlay.showStatusMessage("⚠️ 检查字幕文件", "文件未找到", pausedDuration);
            } catch (UnsupportedEncodingException e) {
                MainApp.subtitleOverlay.showStatusMessage("⚠️ 检查字幕文件", "未知编码文件", pausedDuration);
            } catch (Exception e) {
                MainApp.subtitleOverlay.showStatusMessage("❌️ 错误字幕文件", "字幕文件输出错误", pausedDuration);
            } finally {
                if (reader != null) {
                    try {
                        reader.close();
                    } catch (IOException e) {
                        MainApp.subtitleOverlay.showStatusMessage("❌️ 错误", e.getMessage(), pausedDuration);
                    }
                }
            }
        }
    }

    /**
     * 自动嵌入字幕到视频
     */
    public void autoSubToVideo(List<SubtitleItem> subList) {
        // &#^#& ffmpeg 嵌入到视频里 （可选）弹框提示用户是否嵌入字幕到视频中
        logger.info("{}", ArrayUtils.toString(subList));
        boolean isEmbedding = MainApp.subtitleOverlay.showAlertMsg("嵌入字幕", "是否开启自动嵌入字幕到视频中？");
        if (isEmbedding) {
            // 重新赋值 List 中
            if (!subList.isEmpty()) {
                subtitles = subList;
                // 重新保存修改的内容
                exportSrtFile();
            }

            String userHomeDir = System.getProperty("user.home");
            File recFiles = new File(userHomeDir + "\\Videos\\RecOns屏幕录制");
            if (!recFiles.exists()) {
                recFiles.mkdir();
            }
            // String logFile = ".\\ffmpeg\\log\\ffmpeg-" + System.currentTimeMillis() +
            // ".log";
            String newRecFilePath = userHomeDir + "\\Videos\\RecOns屏幕录制\\RecOns_" + timestamp + ".mp4";
            String ffmpegCommand = "SrtSubtitle -i " + outputVideoPath + " -vf subtitles=recordings/"
                    + file_suffix
                    + timestamp + ".srt" + " -y " + newRecFilePath;
            Thread ffmpegThread = new Thread(() -> {
                try {
                    powershell = new JavaPowershell();
                    String powershellCommand = powershell.powershellCommand(ffmpegCommand);
                    if (powershellCommand != null) {
                        MainApp.subtitleOverlay.show();
                        MainApp.subtitleOverlay.showStatusMessage(powershellCommand, "字幕视频：我的电脑\\视频\\RecOns屏幕录制 目录下", pausedDuration);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
            ffmpegThread.setDaemon(true);
            ffmpegThread.start();
        }
    }

    /**
     * 程序退出时清理资源
     */
    public void shutdown() {
        if (isRecording) {
            stopRecording();
        }
        voskASR.close();
    }

    /**
     * 导出SRT字幕文件
     */
    private void exportSrtFile() {
        try {
            if (subtitles.isEmpty()) {
                return;
            }
            SrtWriter.write(subtitles, outputSrtPath);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 启动时间更新线程
     */
    private void startTimeUpdateThread() {
        timeUpdateThread = new Thread(() -> {
            while (isRecording) {
                if (!isPaused) {
                    long currentTime = getCurrentRecordingTime();
                    Platform.runLater(() -> {
                        // &#^#& 显示流体运时间
                        MainApp.subtitleOverlay.updateSubtitle(currentTime);
                        // &#^#& 静音超过阈值自动断句
                        if (currentSentence.length() > 0 &&
                                System.currentTimeMillis() - lastFinalResultTime > SILENCE_THRESHOLD_MS) {
                            // &#^#& 强制断句
                            SubtitleItem item = new SubtitleItem();
                            String text = currentSentence.toString().trim();
                            if (!text.endsWith("。")) {
                                text += "。";
                            }
                            item.setText(text);
                            item.setStartTime(sentenceStartTime);
                            item.setEndTime(currentTime);
                            subtitles.add(item);
                            // &#^#& 静态调用
                            MainApp.subtitleOverlay.showFinalText(text);
                            currentSentence.setLength(0);
                            sentenceStartTime = currentTime;
                        }
                    });
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }, "Time-Update-Thread");
        timeUpdateThread.setDaemon(true);
        timeUpdateThread.start();
    }

    /**
     * 获取当前录制时长（毫秒）
     */
    public long getCurrentRecordingTime() {
        if (!isRecording) {
            return 0;
        }
        long currentPausedTime = isPaused ? (System.currentTimeMillis() - lastPauseTime) : 0;
        return System.currentTimeMillis() - recordingStartTime - pausedDuration - currentPausedTime;
    }

    /**
     * 清理资源
     */
    private void cleanup() {
        if (audioLine != null) {
            try {
                audioLine.stop();
                audioLine.close();
            } catch (Exception ignored) {
            }
            audioLine = null;
        }
    }

    /**
     * 是否录制
     */
    public boolean isRecording() {
        return isRecording;
    }

    /**
     * 是否暂停
     */
    public boolean isPaused() {
        return isPaused;
    }

    /**
     * 设置ASR模型路径
     */
    public void setModelPath(String modelPath) {
        voskASR.setModelPath(modelPath);
    }

    /**
     * 初始化语音识别器
     */
    public boolean initASR() {
        return voskASR.init();
    }

}