package com.itheima.flinkpro.repository;

import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.RedisUtil;

import java.util.ArrayList;
import java.util.List;

public class ProvinceDashboardRepository {

    public String loadProvinceSummaryRaw() {
        return RedisUtil.get(WeatherPlatformConfig.REDIS_KEY_PROVINCE_SUMMARY);
    }

    public List<String> loadProvinceTrendRaw(int limit) {
        int safeLimit = Math.max(1, limit);
        return RedisUtil.lrange(WeatherPlatformConfig.REDIS_KEY_PROVINCE_TREND, 0, safeLimit - 1);
    }

    public List<String> loadAllCityMetricRaw() {
        List<String> list = new ArrayList<>();
        for (String cityId : WeatherPlatformConfig.CITY_MAP.keySet()) {
            String key = "weather:agg:city:" + cityId;
            String raw = RedisUtil.get(key);
            if (raw != null && !raw.isBlank()) {
                list.add(raw);
            }
        }
        return list;
    }
}
