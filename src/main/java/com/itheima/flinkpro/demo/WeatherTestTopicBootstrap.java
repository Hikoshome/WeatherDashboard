package com.itheima.flinkpro.demo;

import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.RedisUtil;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public final class WeatherTestTopicBootstrap {
    private WeatherTestTopicBootstrap() {
    }

    public static void ensureTopics() {
        Properties props = new Properties();
        props.put("bootstrap.servers", WeatherPlatformConfig.KAFKA_BROKERS);
        try (Admin admin = Admin.create(props)) {
            Set<String> existing = admin.listTopics().names().get(10, TimeUnit.SECONDS);
            List<NewTopic> topics = new ArrayList<>();
            addIfMissing(topics, existing, WeatherPlatformConfig.TOPIC_TEST_INPUT);
            addIfMissing(topics, existing, WeatherPlatformConfig.TOPIC_TEST_CITY_METRIC);
            addIfMissing(topics, existing, WeatherPlatformConfig.TOPIC_TEST_PROVINCE_SUMMARY);
            addIfMissing(topics, existing, WeatherPlatformConfig.TOPIC_TEST_PROVINCE_TREND);
            if (!topics.isEmpty()) {
                admin.createTopics(topics).all().get(10, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            throw new RuntimeException("failed to ensure weather test topics", e);
        }
    }

    public static void clearRedisKeys() {
        List<String> keys = new ArrayList<>();
        keys.add(WeatherPlatformConfig.REDIS_KEY_TEST_PROVINCE_SUMMARY);
        keys.add(WeatherPlatformConfig.REDIS_KEY_TEST_PROVINCE_TREND);
        for (String cityId : WeatherPlatformConfig.CITY_MAP.keySet()) {
            keys.add(WeatherPlatformConfig.REDIS_KEY_TEST_CITY_PREFIX + cityId);
        }
        RedisUtil.del(keys.toArray(new String[0]));
    }

    private static void addIfMissing(List<NewTopic> topics, Set<String> existing, String name) {
        if (!existing.contains(name)) {
            topics.add(new NewTopic(name, 1, (short) 1));
        }
    }
}
