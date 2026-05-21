package com.itheima.flinkpro.task;

import com.alibaba.fastjson.JSON;
import com.itheima.flinkpro.model.WeatherEnvelope;
import com.itheima.flinkpro.model.WeatherHistoryPayload;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.HttpUtil;
import com.itheima.flinkpro.util.WeatherDatabaseInitializer;
import com.itheima.flinkpro.util.WeatherHistoryRepository;
import com.itheima.flinkpro.util.WeatherJsonMapper;

import java.time.LocalDate;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;

public class WeatherHistoryMysqlTask {
    public static void main(String[] args) {
        WeatherDatabaseInitializer.ensureInitialized();

        Timer timer = new Timer();
        timer.schedule(new HistoryTask(), 0, 24 * 60 * 60 * 1000L);

        System.out.println("======================================");
        System.out.println("  Historical weather mysql task started");
        System.out.println("  Database: " + WeatherPlatformConfig.MYSQL_DATABASE);
        System.out.println("======================================");
    }

    static class HistoryTask extends TimerTask {
        @Override
        public void run() {
            LocalDate queryDate = LocalDate.now().minusDays(1);
            for (Map.Entry<String, String> entry : WeatherPlatformConfig.CITY_MAP.entrySet()) {
                String cityId = entry.getKey();
                String cityName = entry.getValue();
                try {
                    String rawJson = HttpUtil.getHistoricalWeather(cityId, queryDate);
                    if (rawJson.isBlank()) {
                        continue;
                    }
                    WeatherEnvelope<WeatherHistoryPayload> envelope =
                            WeatherJsonMapper.buildHistoryEnvelope(cityId, cityName, queryDate, rawJson);
                    WeatherHistoryRepository.save(envelope, rawJson);
                    System.out.println("history saved: " + cityName + " " + queryDate);
                    Thread.sleep(150);
                } catch (Exception e) {
                    System.err.println("history ingest failed: " + cityName + " -> " + e.getMessage());
                }
            }
        }
    }
}
