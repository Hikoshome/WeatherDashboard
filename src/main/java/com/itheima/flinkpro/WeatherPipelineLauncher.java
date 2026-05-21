package com.itheima.flinkpro;

import com.itheima.flinkpro.task.ProvinceWeatherAggregationJob;
import com.itheima.flinkpro.task.WeatherForecastMysqlTask;
import com.itheima.flinkpro.task.WeatherHistoryMysqlTask;
import com.itheima.flinkpro.task.WeatherKafkaToRedisTask;
import com.itheima.flinkpro.task.WeatherRealtimeStructuredTask;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * One-click launcher for the weather pipeline.
 *
 * Run this class directly from IntelliJ IDEA to start:
 * - Kafka -> Redis
 * - Flink province aggregation
 * - 3d/7d forecast ingest
 * - historical MySQL ingest
 * - realtime ingest
 */
public class WeatherPipelineLauncher {

    public static void main(String[] args) throws Exception {
        System.out.println("======================================");
        System.out.println("  Weather pipeline launcher started");
        System.out.println("  Start order: Redis -> Flink -> History -> Realtime");
        System.out.println("======================================");

        startAsync("weather-kafka-to-redis", () -> WeatherKafkaToRedisTask.main(new String[0]));
        TimeUnit.SECONDS.sleep(3);

        startAsync("weather-flink-aggregation", () -> ProvinceWeatherAggregationJob.main(new String[0]));
        TimeUnit.SECONDS.sleep(3);

        startAsync("weather-forecast-mysql", () -> WeatherForecastMysqlTask.main(new String[0]));
        TimeUnit.SECONDS.sleep(3);

        startAsync("weather-history-mysql", () -> WeatherHistoryMysqlTask.main(new String[0]));
        TimeUnit.SECONDS.sleep(3);

        startAsync("weather-realtime", () -> WeatherRealtimeStructuredTask.main(new String[0]));

        CountDownLatch keepAlive = new CountDownLatch(1);
        keepAlive.await();
    }

    private static void startAsync(String name, LauncherTask task) {
        Thread thread = new Thread(() -> {
            try {
                System.out.println("[launcher] starting " + name);
                task.run();
            } catch (Throwable t) {
                System.err.println("[launcher] " + name + " failed: " + t.getMessage());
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
