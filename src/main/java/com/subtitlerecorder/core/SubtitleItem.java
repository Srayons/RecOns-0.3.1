package com.subtitlerecorder.core;

/**
 * 字幕条目
 */
public class SubtitleItem {
    private int id; // 编号下标
    private long startTime; // 开始时间（毫秒，相对于录制开始）
    private long endTime; // 结束时间（毫秒）
    private String text; // 字幕文本
    private boolean isFinal; // 是否是最终识别结果

    public SubtitleItem() {
    }

    public SubtitleItem(long startTime, long endTime, String text, boolean isFinal) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.text = text;
        this.isFinal = isFinal;
    }

    public long getStartTime() {
        return startTime;
    }

    public void setStartTime(long startTime) {
        this.startTime = startTime;
    }

    public long getEndTime() {
        return endTime;
    }

    public void setEndTime(long endTime) {
        this.endTime = endTime;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public boolean isFinal() {
        return isFinal;
    }

    public void setFinal(boolean aFinal) {
        isFinal = aFinal;
    }

    /**
     * 格式化为SRT时间格式 HH:mm:ss,SSS
     */
    public String formatSrtTime(long timeMs) {
        long hours = timeMs / 3600000;
        long minutes = (timeMs % 3600000) / 60000;
        long seconds = (timeMs % 60000) / 1000;
        long millis = timeMs % 1000;
        return String.format("%02d:%02d:%02d,%03d", hours, minutes, seconds, millis);
    }

    /**
     * 转换字幕时间为 Long 格式
     * 
     * @param srtTime 字幕时间
     * @return
     */
    public long SrtTimeFormat(String srtTime) {
        String HMSs = "";
        String[] srtHMS = srtTime.split(":");
        for (int srt = 0; srt < srtHMS.length; srt++) {
            HMSs += srtHMS[srt];
        }
        System.out.println("HMSs；" + HMSs);
        int indexOf = HMSs.indexOf(",");
        String startHMS = HMSs.substring(0, indexOf);
        System.out.println("startHMS：" + startHMS);
        String endHMS = HMSs.substring(indexOf + 1, HMSs.length());
        System.out.println("endHMS：" + endHMS);
        HMSs = startHMS + endHMS;
        System.out.println("HMSs；" + HMSs);
        return Long.parseLong(HMSs.trim());
    }

    /**
     * 转换为SRT格式字符串
     */
    public String toSrt(int index) {
        return String.format("%d\n%s --> %s\n%s\n\n",
                index,
                formatSrtTime(startTime),
                formatSrtTime(endTime),
                text);
    }

    @Override
    public String toString() {
        return "SubtitleItem [startTime=" + startTime + ", endTime=" + endTime + ", text=" + text + ", isFinal="
                + isFinal + "]";
    }
}
