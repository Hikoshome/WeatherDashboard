package com.itheima.flinkpro.demo;

public final class WeatherTestConfig {
    private WeatherTestConfig() {
    }

    public static final int BACKEND_PORT = 8081;
    public static final int FRONTEND_PORT = 5174;
    public static final int EVENTS_PER_SECOND = 14;
    public static final long PRODUCER_INTERVAL_MS = 1_000L;
    public static final long WATERMARK_OUT_OF_ORDER_MS = 5_000L;
    public static final long CHECKPOINT_INTERVAL_MS = 30_000L;
    public static final long CHECKPOINT_TIMEOUT_MS = 60_000L;
    public static final long SUMMARY_WINDOW_MINUTES = 1L;
    public static final long TREND_WINDOW_SECONDS = 5L;
    public static final int TREND_REDIS_LIMIT = 72;
    public static final int DEFAULT_TREND_LIMIT = 24;
}
