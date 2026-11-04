package com.subtitlerecorder.util;

import java.util.ArrayList;
import java.util.List;

import com.subtitlerecorder.core.gps.GpsProvider;
import com.subtitlerecorder.core.gps.LinuxGpsProvider;
import com.subtitlerecorder.core.gps.MacGpsProvider;
import com.subtitlerecorder.core.gps.OfflineIpGpsProvider;
import com.subtitlerecorder.core.gps.SerialGpsProvider;
import com.subtitlerecorder.core.gps.WindowsGpsProvider;

public class GpsProviderFactory {

    /**
     * 创建当前平台可用的 GPS 提供者
     * 优先级：系统原生 GPS > 串口 GPS > IP 定位（兜底）
     */
    public static GpsProvider create() {
        List<GpsProvider> candidates = new ArrayList<>();

        // 1. 系统原生 GPS
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) {
            candidates.add(new WindowsGpsProvider());
        } else if (os.contains("mac")) {
            candidates.add(new MacGpsProvider());
        } else if (os.contains("linux")) {
            candidates.add(new LinuxGpsProvider());
        }

        // 2. 串口 GPS 模块（自动探测常见端口）
        String[] commonPorts = os.contains("win")
                ? new String[]{"COM3", "COM4", "COM5", "COM6"}
                : new String[]{"/dev/ttyUSB0", "/dev/ttyACM0", "/dev/ttyS0"};
        for (String port : commonPorts) {
            SerialGpsProvider serial = new SerialGpsProvider(port, 9600);
            if (serial.isAvailable()) {
                candidates.add(serial);
                break;
            }
        }

        // 3. 兜底：IP 定位（离线数据库）
        candidates.add(new OfflineIpGpsProvider());

        // 返回第一个可用的
        for (GpsProvider p : candidates) {
            if (p.isAvailable()) {
                System.out.println("使用 GPS 提供者: " + p.getClass().getSimpleName());
                System.out.println("GPS提供者个数："+candidates.size());
                return p;
            }
        }

        throw new RuntimeException("没有可用的 GPS 提供者");
    }
}

