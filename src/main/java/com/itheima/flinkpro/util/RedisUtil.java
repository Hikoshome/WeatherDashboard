package com.itheima.flinkpro.util;

import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

import java.util.List;

public class RedisUtil {

    private static final JedisPool jedisPool;

    static {
        JedisPoolConfig config = new JedisPoolConfig();
        config.setMaxTotal(10);
        config.setMaxIdle(5);
        config.setTestOnBorrow(true);

        // 你的 Redis：127.0.0.1 6379
        jedisPool = new JedisPool(config, WeatherPlatformConfig.REDIS_HOST, WeatherPlatformConfig.REDIS_PORT);
    }

    // 存字符串
    public static void set(String key, String value) {
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.set(key, value);
        }
    }

    // 获取字符串
    public static String get(String key) {
        try (Jedis jedis = jedisPool.getResource()) {
            return jedis.get(key);
        }
    }

    public static void del(String... keys) {
        if (keys == null || keys.length == 0) {
            return;
        }
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.del(keys);
        }
    }

    public static void lpushTrim(String key, String value, int maxSize) {
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.lpush(key, value);
            jedis.ltrim(key, 0, Math.max(0, maxSize - 1));
        }
    }

    public static List<String> lrange(String key, int start, int end) {
        try (Jedis jedis = jedisPool.getResource()) {
            return jedis.lrange(key, start, end);
        }
    }
}
