package com.itheima.flinkpro.platform;

import java.util.LinkedHashMap;
import java.util.Map;

public final class WeatherPlatformConfig {
    private WeatherPlatformConfig() {
    }

    public static final String PROVINCE_NAME = "\u8fbd\u5b81\u7701";

    public static final String KAFKA_BROKERS = "192.168.88.105:9092";

    public static final String MYSQL_HOST = "localhost";
    public static final int MYSQL_PORT = 3306;
    public static final String MYSQL_DATABASE = "weather_dashboard";
    public static final String MYSQL_USER = "root";
    public static final String MYSQL_PASSWORD = "123456";
    public static final String MYSQL_BASE_URL = "jdbc:mysql://localhost:3306/?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=utf8";
    public static final String MYSQL_URL = "jdbc:mysql://localhost:3306/" + MYSQL_DATABASE + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=utf8";

    public static final String REDIS_HOST = "127.0.0.1";
    public static final int REDIS_PORT = 6379;

    public static final String WEATHER_API_KEY = "37e8c957eb564290bee80089204d3346";
    public static final String WEATHER_API_HOST = "pk3yfrxawa.re.qweatherapi.com";

    public static final Map<String, String> CITY_MAP = new LinkedHashMap<>();

    static {
        CITY_MAP.put("101070101", "\u6c88\u9633");
        CITY_MAP.put("101070201", "\u5927\u8fde");
        CITY_MAP.put("101070301", "\u978d\u5c71");
        CITY_MAP.put("101070401", "\u629a\u987a");
        CITY_MAP.put("101070501", "\u672c\u6eaa");
        CITY_MAP.put("101070601", "\u4e39\u4e1c");
        CITY_MAP.put("101070701", "\u9526\u5dde");
        CITY_MAP.put("101070801", "\u8425\u53e3");
        CITY_MAP.put("101070901", "\u961c\u65b0");
        CITY_MAP.put("101071001", "\u8fbd\u9633");
        CITY_MAP.put("101071101", "\u76d8\u9526");
        CITY_MAP.put("101071201", "\u94c1\u5cad");
        CITY_MAP.put("101071301", "\u671d\u9633");
        CITY_MAP.put("101071401", "\u846b\u82a6\u5c9b");
    }

    public static final String TOPIC_REAL_TIME = "weather-real-time";
    public static final String TOPIC_INDICES = "weather-indices";
    public static final String TOPIC_WARNING = "weather-warning";
    public static final String TOPIC_PROVINCE_SUMMARY = "weather-province-summary";
    public static final String TOPIC_CITY_METRIC = "weather-city-metric";
    public static final String TOPIC_PROVINCE_TREND = "weather-province-trend";
    public static final String TOPIC_PROVINCE_STATE = "weather-province-state";
    public static final String TOPIC_TEST_INPUT = "weather-test-input";
    public static final String TOPIC_TEST_PROVINCE_SUMMARY = "weather-test-province-summary";
    public static final String TOPIC_TEST_CITY_METRIC = "weather-test-city-metric";
    public static final String TOPIC_TEST_PROVINCE_TREND = "weather-test-province-trend";

    public static final String REDIS_KEY_REAL_PREFIX = "weather:real:";
    public static final String REDIS_KEY_INDEX_PREFIX = "weather:index:";
    public static final String REDIS_KEY_WARNING_PREFIX = "weather:warning:";
    public static final String REDIS_KEY_PROVINCE_SUMMARY = "weather:agg:province:summary";
    public static final String REDIS_KEY_PROVINCE_TREND = "weather:agg:province:trend:1m";
    public static final String REDIS_KEY_PROVINCE_STATE = "weather:agg:province:state";
    public static final String REDIS_KEY_TEST_CITY_PREFIX = "weather:test:city:";
    public static final String REDIS_KEY_TEST_PROVINCE_SUMMARY = "weather:test:province:summary";
    public static final String REDIS_KEY_TEST_PROVINCE_TREND = "weather:test:province:trend:1m";
    public static final String REDIS_KEY_PROVINCE_RANK_TEMP = "weather:agg:province:rank:temp";
    public static final String REDIS_KEY_PROVINCE_RANK_HUMIDITY = "weather:agg:province:rank:humidity";
    public static final String REDIS_KEY_PROVINCE_RANK_WIND = "weather:agg:province:rank:wind";
    public static final String REDIS_KEY_PROVINCE_RANK_PRECIP = "weather:agg:province:rank:precip";
    public static final String REDIS_KEY_PROVINCE_WEATHER_DIST = "weather:agg:province:weather:dist";
    public static final String REDIS_KEY_PROVINCE_WARNING_STATS = "weather:agg:province:warning:stats";
    public static final String REDIS_KEY_PROVINCE_TREND_1H = "weather:agg:province:trend:1h";
}
