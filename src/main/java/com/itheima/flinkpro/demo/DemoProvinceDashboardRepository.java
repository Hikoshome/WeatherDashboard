package com.itheima.flinkpro.demo;

import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.RedisUtil;

import java.util.ArrayList;
import java.util.List;

public class DemoProvinceDashboardRepository {
    public String loadProvinceSummaryRaw() {
        return RedisUtil.get(WeatherPlatformConfig.REDIS_KEY_TEST_PROVINCE_SUMMARY);
    }

    public List<String> loadProvinceTrendRaw(int limit) {
        int safeLimit = Math.max(1, limit);
        return RedisUtil.lrange(WeatherPlatformConfig.REDIS_KEY_TEST_PROVINCE_TREND, 0, safeLimit - 1);
    }

    public List<String> loadAllCityMetricRaw() {
        List<String> list = new ArrayList<>();
        for (String cityId : WeatherPlatformConfig.CITY_MAP.keySet()) {
            String raw = RedisUtil.get(WeatherPlatformConfig.REDIS_KEY_TEST_CITY_PREFIX + cityId);
            if (raw != null && !raw.isBlank()) {
                list.add(raw);
            }
        }
        return list;
    }
}
