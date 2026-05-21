package com.itheima.flinkpro.task;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.RedisUtil;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.util.Arrays;
import java.util.Properties;

public class
WeatherKafkaToRedisTask {

    public static void main(String[] args) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, WeatherPlatformConfig.KAFKA_BROKERS);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "weather-redis-structured-group");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props);
        consumer.subscribe(Arrays.asList(
                WeatherPlatformConfig.TOPIC_REAL_TIME,
                WeatherPlatformConfig.TOPIC_INDICES,
                WeatherPlatformConfig.TOPIC_WARNING
        ));

        System.out.println("=== structured raw Kafka to Redis started ===");

        while (true) {
            ConsumerRecords<String, String> records = consumer.poll(100);
            for (ConsumerRecord<String, String> record : records) {
                String redisKey = resolveRedisKey(record.topic(), record.key(), record.value());
                if (redisKey == null) {
                    continue;
                }
                if (WeatherPlatformConfig.TOPIC_PROVINCE_TREND.equals(record.topic())) {
                    RedisUtil.lpushTrim(redisKey, record.value(), 360);
                } else {
                    RedisUtil.set(redisKey, record.value());
                }
                System.out.println("written to redis => " + redisKey);
            }
        }
    }

    private static String resolveRedisKey(String topic, String cityId, String value) {
        if (WeatherPlatformConfig.TOPIC_REAL_TIME.equals(topic)) {
            return WeatherPlatformConfig.REDIS_KEY_REAL_PREFIX + cityId;
        }
        if (WeatherPlatformConfig.TOPIC_INDICES.equals(topic)) {
            return WeatherPlatformConfig.REDIS_KEY_INDEX_PREFIX + cityId;
        }
        if (WeatherPlatformConfig.TOPIC_WARNING.equals(topic)) {
            return WeatherPlatformConfig.REDIS_KEY_WARNING_PREFIX + cityId;
        }
        if (WeatherPlatformConfig.TOPIC_PROVINCE_SUMMARY.equals(topic)) {
            return WeatherPlatformConfig.REDIS_KEY_PROVINCE_SUMMARY;
        }
        if (WeatherPlatformConfig.TOPIC_CITY_METRIC.equals(topic)) {
            return "weather:agg:city:" + safeCityId(value, cityId);
        }
        if (WeatherPlatformConfig.TOPIC_PROVINCE_TREND.equals(topic)) {
            return WeatherPlatformConfig.REDIS_KEY_PROVINCE_TREND;
        }
        return null;
    }

    private static String safeCityId(String value, String fallback) {
        try {
            JSONObject obj = JSON.parseObject(value);
            String cityId = obj.getString("cityId");
            return cityId == null || cityId.isBlank() ? fallback : cityId;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String safeProvinceName(String value) {
        try {
            JSONObject obj = JSON.parseObject(value);
            String provinceName = obj.getString("provinceName");
            return provinceName == null || provinceName.isBlank() ? WeatherPlatformConfig.PROVINCE_NAME : provinceName;
        } catch (Exception e) {
            return WeatherPlatformConfig.PROVINCE_NAME;
        }
    }
}
