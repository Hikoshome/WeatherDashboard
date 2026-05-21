package com.itheima.flinkpro.demo;

import com.alibaba.fastjson.JSON;
import com.itheima.flinkpro.model.WeatherCityEvent;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.KafkaUtil;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class MockWeatherRealtimeProducer {
    private static final KafkaProducer<String, String> PRODUCER = KafkaUtil.getProducer();
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static final AtomicLong BATCH_COUNTER = new AtomicLong(0L);
    private static final Random RANDOM = new Random();
    private static final List<Map.Entry<String, String>> CITIES = new ArrayList<>(WeatherPlatformConfig.CITY_MAP.entrySet());
    private static final String[] WEATHER_TEXTS = {"晴", "多云", "阴", "小雨", "阵雨"};
    private static final long SIMULATION_START_MS = initSimulationStart();

    private MockWeatherRealtimeProducer() {
    }

    public static void main(String[] args) {
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "weather-test-producer");
                thread.setDaemon(false);
                return thread;
            }
        });
        executor.scheduleAtFixedRate(MockWeatherRealtimeProducer::safeEmitBatch, 0, WeatherTestConfig.PRODUCER_INTERVAL_MS, TimeUnit.MILLISECONDS);
        System.out.println("[weather-test] mock producer started, topic=" + WeatherPlatformConfig.TOPIC_TEST_INPUT
                + ", rate=" + WeatherTestConfig.EVENTS_PER_SECOND + "/s");
    }

    private static void safeEmitBatch() {
        try {
            emitBatch();
        } catch (Throwable t) {
            System.err.println("[weather-test] mock producer batch failed: " + t.getMessage());
            t.printStackTrace(System.err);
        }
    }

    private static void emitBatch() {
        long batchNo = BATCH_COUNTER.getAndIncrement();
        long baseTs = SIMULATION_START_MS + batchNo * WeatherTestConfig.PRODUCER_INTERVAL_MS;
        for (int i = 0; i < CITIES.size(); i++) {
            Map.Entry<String, String> city = CITIES.get(i);
            WeatherCityEvent event = new WeatherCityEvent();
            event.eventType = "NOW";
            event.provinceName = WeatherPlatformConfig.PROVINCE_NAME;
            event.cityId = city.getKey();
            event.cityName = city.getValue();
            event.ts = baseTs - jitterMillis(batchNo, i);
            event.temp = round(tempValue(batchNo, i));
            event.humidity = round(humidityValue(batchNo, i));
            event.windSpeed = round(windValue(batchNo, i));
            event.precip = round(precipValue(batchNo, i));
            event.text = WEATHER_TEXTS[(int) ((batchNo + i) % WEATHER_TEXTS.length)];
            event.rawPayload = "mock";
            PRODUCER.send(new ProducerRecord<>(WeatherPlatformConfig.TOPIC_TEST_INPUT, event.cityId, JSON.toJSONString(event)));
        }
        PRODUCER.flush();
        System.out.println("[weather-test] mock batch sent => batchNo=" + batchNo
                + ", eventCount=" + CITIES.size()
                + ", baseTs=" + baseTs);
    }

    private static long initSimulationStart() {
        long now = System.currentTimeMillis();
        long seconds = (now / 1_000L) % 60L;
        long deltaSeconds = Math.floorMod(seconds - 50L, 60L);
        return now - deltaSeconds * 1_000L;
    }

    private static long jitterMillis(long batchNo, int cityIndex) {
        long pattern = (batchNo + cityIndex) % 7L;
        if (pattern == 0L) {
            return 4_000L;
        }
        if (pattern == 3L) {
            return 2_000L;
        }
        return RANDOM.nextInt(500);
    }

    private static double tempValue(long batchNo, int cityIndex) {
        double phase = (batchNo + cityIndex * 1.7) / 9.0;
        return 14.0 + cityIndex * 0.35 + Math.sin(phase) * 7.5 + RANDOM.nextDouble() * 1.2;
    }

    private static double humidityValue(long batchNo, int cityIndex) {
        double phase = (batchNo + cityIndex * 0.9) / 11.0;
        return 45.0 + Math.cos(phase) * 18.0 + RANDOM.nextDouble() * 3.0;
    }

    private static double windValue(long batchNo, int cityIndex) {
        double phase = (batchNo + cityIndex * 1.3) / 8.0;
        return 2.5 + Math.abs(Math.sin(phase)) * 7.5 + RANDOM.nextDouble();
    }

    private static double precipValue(long batchNo, int cityIndex) {
        if ((batchNo + cityIndex) % 9L != 0L) {
            return 0.0;
        }
        return RANDOM.nextDouble() * 4.0;
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
