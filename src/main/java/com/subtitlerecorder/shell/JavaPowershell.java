package com.subtitlerecorder.shell;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.subtitlerecorder.MainApp;

public class JavaPowershell {

    private final String ffmpegPath = ".\\ffmpeg\\bin\\ffmpeg.exe";
    private static final Logger logger = LoggerFactory.getLogger(JavaPowershell.class);

    public String powershellCommand(String command) {
        List<String> powershells = null;
        // 判断命令类型 SelectBattery 或 SelectBatteryStatus
        switch (command) {
            case "SelectBattery":
                command = command.replace("SelectBattery",
                        "(Get-WmiObject Win32_Battery -ErrorAction SilentlyContinue | Select-Object -Expand EstimatedChargeRemaining) | Out-Host");
                break;
            case "SelectBatteryStatus":
                command = command.replace("SelectBatteryStatus",
                        "(Get-CimInstance Win32_Battery -ErrorAction SilentlyContinue).BatteryStatus");
                break;
            case "SelectVideoVName":
                command = command.replace("SelectVideoVName",
                        "(Get-WmiObject Win32_VideoController -ErrorAction SilentlyContinue).Name");
                break;
            case "StartNotifications":
                command = command.replace("StartNotifications", "Start-Process ms-settings:notifications");
                break;
            default:
                logger.info("自定义命令：{}", command);
                break;
        }

        // 包含 OpenFile 或 ffmpegForSrt
        if (command.contains("OpenFile")) {
            // 打开当前目录下的某个文件（如 \*.srt）
            command = command.replace("OpenFile ", "Invoke-Item ");
        }

        if (command.contains("SrtSubtitle")) {
            command = command.replace("SrtSubtitle", ffmpegPath);
            powershells = List.of(command.split(" "));
        }

        Process p = null;
        BufferedReader reader = null;
        try {
            if (!command.contains("ffmpeg")) {
                // 执行 PowerShell 命令获取电量
                p = Runtime.getRuntime().exec(new String[] { "powershell", "-Command", command });
                reader = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
                return reader.readLine();
            } else {
                // logger.info("执行：{}", ArrayUtils.toString(powershells));

                ProcessBuilder pb = new ProcessBuilder(powershells);
                // 合并标准输出和错误流，便于读取
                pb.redirectErrorStream(true);
                // 将 FFmpeg 的输出打印到控制台，方便调试
                pb.inheritIO();
                p = pb.start();

                MainApp.subtitleOverlay.showStatusMessage("正在嵌入字幕", "请等待11秒...", 11600);
                // 4. 超时防护（防卡死）
                boolean waitFor = p.waitFor(11, TimeUnit.SECONDS);
                if (!waitFor) { // 11秒超时后，强制终止进程
                    p.destroyForcibly();
                    return "嵌入字幕失败，请稍后重试！";
                }
                return "嵌入字幕成功！";
            }
        } catch (Exception e) {
            logger.error("执行 PowerShell 命令出错：{}", e.getMessage());
            e.printStackTrace();
        } finally {
            if (p != null) {
                p.destroyForcibly();
            }
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception e) {
                    logger.error("关闭 BufferedReader 时出错：{}", e.getMessage());
                    e.printStackTrace();
                }
            }
        }
        return "嵌入字幕失败！没有字幕文件生成！请联系管理员！";
    }
}