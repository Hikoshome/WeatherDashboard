package com.itheima.flinkpro.demo;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class WeatherTestPipelineLauncher {
    public static void main(String[] args) throws Exception {
        System.out.println("======================================");
        System.out.println("  Weather test demo launcher started");
        System.out.println("  Backend: http://localhost:" + WeatherTestConfig.BACKEND_PORT);
        System.out.println("  Frontend: http://localhost:" + WeatherTestConfig.FRONTEND_PORT);
        System.out.println("======================================");

        WeatherTestTopicBootstrap.ensureTopics();
        WeatherTestTopicBootstrap.clearRedisKeys();

        startAsync("weather-test-backend", () -> WeatherTestBackendApplication.main(new String[0]));
        TimeUnit.SECONDS.sleep(3);

        startAsync("weather-test-flink", () -> ProvinceWeatherEventTimeDemoJob.main(new String[0]));
        TimeUnit.SECONDS.sleep(3);

        startAsync("weather-test-producer", () -> MockWeatherRealtimeProducer.main(new String[0]));

        CountDownLatch keepAlive = new CountDownLatch(1);
        keepAlive.await();
    }

    private static void startAsync(String name, LauncherTask task) {
        Thread thread = new Thread(() -> {
            try {
                System.out.println("[weather-test] starting " + name);
                task.run();
            } catch (Throwable t) {
                System.err.println("[weather-test] " + name + " failed: " + t.getMessage());
                t.printStackTrace(System.err);
            }
        }, name);
        thread.setDaemon(false);
        thread.start();
    }

    @FunctionalInterface
    private interface LauncherTask {
        void run() throws Exception;
    }
}
