package com.subtitlerecorder.asr;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.subtitlerecorder.util.ConfigOnLine;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 腾讯云实时语音识别 WebSocket 客户端
 * 文档: https://cloud.tencent.com/document/product/1093/35799
 */
public class TencentRealTimeASR {
    private static final Logger logger = LoggerFactory.getLogger(TencentRealTimeASR.class);

    public interface ASRResultListener {
        void onResult(String text, boolean isFinal);
        void onError(String message);
        void onStart();
        void onStop();
    }

    private WebSocketClient webSocketClient;
    private final AtomicBoolean isConnected = new AtomicBoolean(false);
    private final AtomicBoolean isRecognizing = new AtomicBoolean(false);
    private ASRResultListener resultListener;

    private String appId;
    private String secretId;
    private String secretKey;
    private String engineType;

    private final ByteArrayOutputStream audioBuffer = new ByteArrayOutputStream();
    private ScheduledExecutorService sendExecutor;

    // 音频配置
    private int sampleRate = 16000;
    // private int channels = 1;

    public TencentRealTimeASR() {
        ConfigOnLine config = ConfigOnLine.getInstance();
        this.appId = config.getTencentAppId();
        this.secretId = config.getTencentSecretId();
        this.secretKey = config.getTencentSecretKey();
        this.engineType = config.getAsrEngineType();
    }

    /**
     * 设置识别结果监听器
     */
    public void setResultListener(ASRResultListener listener) {
        this.resultListener = listener;
    }

    /**
     * 设置腾讯云密钥
     */
    public void setCredentials(String appId, String secretId, String secretKey) {
        this.appId = appId;
        this.secretId = secretId;
        this.secretKey = secretKey;
    }

    /**
     * 开始识别
     */
    public void startRecognition() throws Exception {
        if (isRecognizing.get()) {
            return;
        }

        if (appId.contains("YOUR_") || secretId.contains("YOUR_") || secretKey.contains("YOUR_")) {
            throw new Exception("请先在 config.properties 中配置腾讯云密钥！\n获取地址: https://console.cloud.tencent.com/cam/capi");
        }

        String voiceId = UUID.randomUUID().toString().replace("-", "");
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
        long expired = System.currentTimeMillis() / 1000 + 24 * 60 * 60; // 24小时过期

        // 构建签名参数
        Map<String, String> params = new TreeMap<>();
        params.put("secretid", secretId);
        params.put("engine_model_type", engineType);
        params.put("voice_id", voiceId);
        params.put("timestamp", timestamp);
        params.put("expired", String.valueOf(expired));
        params.put("nonce", String.valueOf(new Random().nextInt(1_000_000_000)));
        params.put("volume", "30");
        params.put("voice_format", "pcm");
        params.put("sample_rate", String.valueOf(sampleRate));
        params.put("needvad", "1");
        params.put("vad_silence_time", "1000");
        params.put("hotword_id", "");
        params.put("reinforce_hotword", "0");
        params.put("filter_dirty", "0");
        params.put("filter_modal", "0");
        params.put("filter_punc", "0");
        params.put("convert_num_mode", "1");
        params.put("word_info", "0");
        params.put("first_channel_only", "1");

        // 生成签名
        String signature = generateSignature(params, "asr.cloud.tencent.com", "/asr/v2/" + appId);

        // 构建URL
        StringBuilder urlBuilder = new StringBuilder("wss://asr.cloud.tencent.com/asr/v2/");
        urlBuilder.append(appId);
        urlBuilder.append("?");
        for (Map.Entry<String, String> entry : params.entrySet()) {
            urlBuilder.append(entry.getKey()).append("=").append(java.net.URLEncoder.encode(entry.getValue(), "UTF-8")).append("&");
        }
        urlBuilder.append("signature=").append(java.net.URLEncoder.encode(signature, "UTF-8"));

        String wsUrl = urlBuilder.toString();
        logger.info("连接腾讯云ASR WebSocket...");

        webSocketClient = new WebSocketClient(new URI(wsUrl)) {
            @Override
            public void onOpen(ServerHandshake handshake) {
                logger.info("WebSocket连接已建立");
                isConnected.set(true);
                isRecognizing.set(true);
                startSendingAudio();
                if (resultListener != null) {
                    resultListener.onStart();
                }
            }

            @Override
            public void onMessage(String message) {
                handleMessage(message);
            }

            @Override
            public void onClose(int code, String reason, boolean remote) {
                logger.info("WebSocket连接已关闭: code={}, reason={}", code, reason);
                isConnected.set(false);
                isRecognizing.set(false);
                stopSendingAudio();
                if (resultListener != null) {
                    resultListener.onStop();
                }
            }

            @Override
            public void onError(Exception ex) {
                logger.error("WebSocket错误", ex);
                if (resultListener != null) {
                    resultListener.onError("ASR连接错误: " + ex.getMessage());
                }
            }
        };

        webSocketClient.connect();

        // 等待连接
        int retry = 0;
        while (!isConnected.get() && retry < 50) {
            Thread.sleep(100);
            retry++;
        }

        if (!isConnected.get()) {
            throw new Exception("连接腾讯云ASR服务超时");
        }
    }

    /**
     * 处理识别结果消息
     */
    private void handleMessage(String message) {
        try {
            JsonObject json = JsonParser.parseString(message).getAsJsonObject();
            int code = json.get("code").getAsInt();

            if (code != 0) {
                String errMsg = json.has("message") ? json.get("message").getAsString() : "未知错误";
                logger.error("ASR返回错误: code={}, message={}", code, errMsg);
                if (resultListener != null) {
                    resultListener.onError("识别错误: " + errMsg);
                }
                return;
            }

            int isFinal = json.has("final") ? json.get("final").getAsInt() : 0;
            if (isFinal == 1) {
                // 识别结束
                logger.info("识别结束");
                return;
            }

            if (json.has("result")) {
                JsonObject result = json.getAsJsonObject("result");
                if (result.has("slice_type")) {
                    int sliceType = result.get("slice_type").getAsInt();
                    String text = result.get("voice_text_str").getAsString();

                    // slice_type: 0=开始, 1=中间, 2=结束
                    boolean finalResult = (sliceType == 2);

                    if (!text.trim().isEmpty() && resultListener != null) {
                        resultListener.onResult(text, finalResult);
                    }
                }
            }
        } catch (Exception e) {
            logger.error("解析ASR消息失败: " + message, e);
        }
    }

    /**
     * 写入音频数据（会异步发送）
     */
    public void writeAudio(byte[] data, int offset, int length) {
        if (!isConnected.get()) {
            return;
        }
        synchronized (audioBuffer) {
            audioBuffer.write(data, offset, length);
        }
    }

    /**
     * 定时发送音频数据
     */
    private void startSendingAudio() {
        audioBuffer.reset();
        sendExecutor = Executors.newSingleThreadScheduledExecutor();

        // 每200ms发送一次音频数据（符合腾讯云1:1实时率要求）
        sendExecutor.scheduleAtFixedRate(() -> {
            if (!isConnected.get()) {
                return;
            }

            byte[] dataToSend;
            synchronized (audioBuffer) {
                if (audioBuffer.size() == 0) {
                    return;
                }
                // 16k采样率 16bit 单声道 200ms = 6400字节
                int packetSize = sampleRate * 2 * 200 / 1000; // 6400
                byte[] buf = audioBuffer.toByteArray();

                if (buf.length >= packetSize) {
                    dataToSend = Arrays.copyOf(buf, packetSize);
                    audioBuffer.reset();
                    // 保留剩余数据
                    if (buf.length > packetSize) {
                        audioBuffer.write(buf, packetSize, buf.length - packetSize);
                    }
                } else {
                    return; // 数据不足，等待下一次
                }
            }

            try {
                webSocketClient.send(dataToSend);
            } catch (Exception e) {
                logger.error("发送音频数据失败", e);
            }
        }, 0, 200, TimeUnit.MILLISECONDS);
    }

    private void stopSendingAudio() {
        if (sendExecutor != null) {
            sendExecutor.shutdown();
            sendExecutor = null;
        }
    }

    /**
     * 停止识别
     */
    public void stopRecognition() {
        isRecognizing.set(false);
        stopSendingAudio();

        if (webSocketClient != null && isConnected.get()) {
            try {
                // 发送结束标记
                webSocketClient.send("{\"type\":\"end\"}");
                Thread.sleep(200);
                webSocketClient.close();
            } catch (Exception e) {
                logger.error("关闭ASR连接失败", e);
            }
        }
        isConnected.set(false);
    }

    /**
     * 生成腾讯云签名
     */
    private String generateSignature(Map<String, String> params, String serverHost, String serverPath) throws Exception {
        // 1. 拼接参数
        List<String> paramList = new ArrayList<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            paramList.add(entry.getKey() + "=" + entry.getValue());
        }
        String paramStr = String.join("&", paramList);

        // 2. 拼接签名原文字符串
        String signStr = "GET" + serverHost + serverPath + "?" + paramStr;

        // 3. HMAC-SHA1 加密
        SecretKeySpec signingKey = new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA1");
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(signingKey);
        byte[] rawHmac = mac.doFinal(signStr.getBytes(StandardCharsets.UTF_8));

        // 4. Base64编码
        return Base64.getEncoder().encodeToString(rawHmac);
    }

    public boolean isRecognizing() {
        return isRecognizing.get();
    }

    public void setSampleRate(int sampleRate) {
        this.sampleRate = sampleRate;
    }

    public void setEngineType(String engineType) {
        this.engineType = engineType;
    }
}
