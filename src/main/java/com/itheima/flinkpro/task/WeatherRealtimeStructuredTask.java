package com.itheima.flinkpro.task;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itheima.flinkpro.model.WeatherEnvelope;
import com.itheima.flinkpro.model.WeatherNowSnapshot;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.HttpUtil;
import com.itheima.flinkpro.util.KafkaUtil;
import com.itheima.flinkpro.util.WeatherJsonMapper;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;

import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class
WeatherRealtimeStructuredTask {
    private static final KafkaProducer<String, String> PRODUCER = KafkaUtil.getProducer();
    private static final AtomicInteger BATCH_COUNTER = new AtomicInteger(0);

    public static void main(String[] args) {
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "weather-realtime-scheduler");
                thread.setDaemon(false);
                return thread;
            }
        });
        executor.scheduleWithFixedDelay(new RealtimeTask(), 0, 5, TimeUnit.MINUTES);

        System.out.println("======================================");
        System.out.println("  Structured realtime weather task started");
        System.out.println("  Province: " + WeatherPlatformConfig.PROVINCE_NAME);
        System.out.println("  Kafka: " + WeatherPlatformConfig.KAFKA_BROKERS);
        System.out.println("======================================");
    }

    static class RealtimeTask implements Runnable {
        @Override
        public void run() {
            int batchNo = BATCH_COUNTER.incrementAndGet();
            long start = System.currentTimeMillis();
            System.out.println("realtime batch start => batchNo=" + batchNo + ", ts=" + start);
            for (Map.Entry<String, String> entry : WeatherPlatformConfig.CITY_MAP.entrySet()) {
                String cityId = entry.getKey();
                String cityName = entry.getValue();
                try {
                    String nowJson = HttpUtil.getRealTimeWeather(cityId);
                    if (!nowJson.isBlank()) {
                        WeatherEnvelope<WeatherNowSnapshot> envelope = WeatherJsonMapper.buildNowEnvelope(cityId, cityName, nowJson);
                        send(WeatherPlatformConfig.TOPIC_REAL_TIME, cityId, JSON.toJSONString(envelope));
                    }

                    String indicesJson = HttpUtil.getIndicesWeather(cityId);
                    if (!indicesJson.isBlank()) {
                        sendRawEnvelope(WeatherPlatformConfig.TOPIC_INDICES, cityId, cityName, "INDICES", indicesJson);
                    }

                    String warningJson = HttpUtil.getWarningWeather(cityId);
                    if (!warningJson.isBlank()) {
                        sendRawEnvelope(WeatherPlatformConfig.TOPIC_WARNING, cityId, cityName, "WARNING", warningJson);
                    }

                    Thread.sleep(150);
                } catch (Exception e) {
                    System.err.println("realtime ingest failed: " + cityName + " -> " + e.getMessage());
                }
            }
            long end = System.currentTimeMillis();
            System.out.println("realtime batch end => batchNo=" + batchNo + ", costMs=" + (end - start));
        }
    }

    private static void sendRawEnvelope(String topic, String cityId, String cityName, String dataType, String rawJson) {
        JSONObject payload = JSON.parseObject(rawJson);
        WeatherEnvelope<JSONObject> envelope = new WeatherEnvelope<>();
        envelope.dataType = dataType;
        envelope.scopeType = "CITY";
        envelope.provinceName = WeatherPlatformConfig.PROVINCE_NAME;
        envelope.cityId = cityId;
        envelope.cityName = cityName;
        envelope.sourceCode = payload.getString("code");
        envelope.sourceFxLink = payload.getString("fxLink");
        envelope.ts = System.currentTimeMillis();
        envelope.payload = payload;
        send(topic, cityId, JSON.toJSONString(envelope));
    }

    private static void send(String topic, String key, String value) {
        PRODUCER.send(new ProducerRecord<>(topic, key, value));
        PRODUCER.flush();
    }
}
