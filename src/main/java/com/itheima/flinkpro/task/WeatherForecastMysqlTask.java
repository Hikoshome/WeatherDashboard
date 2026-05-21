package com.itheima.flinkpro.task;

import com.itheima.flinkpro.model.WeatherEnvelope;
import com.itheima.flinkpro.model.WeatherForecastPayload;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.HttpUtil;
import com.itheima.flinkpro.util.WeatherDatabaseInitializer;
import com.itheima.flinkpro.util.WeatherForecastRepository;
import com.itheima.flinkpro.util.WeatherJsonMapper;

import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;

public class WeatherForecastMysqlTask {
    public static void main(String[] args) {
        WeatherDatabaseInitializer.ensureInitialized();

        Timer timer = new Timer();
        timer.schedule(new ForecastTask(), 0, 6 * 60 * 60 * 1000L);

        System.out.println("======================================");
        System.out.println("  Weather forecast mysql task started");
        System.out.println("  Database: " + WeatherPlatformConfig.MYSQL_DATABASE);
        System.out.println("======================================");
    }

    static class ForecastTask extends TimerTask {
        @Override
        public void run() {
            for (String days : new String[]{"3d", "7d"}) {
                for (Map.Entry<String, String> entry : WeatherPlatformConfig.CITY_MAP.entrySet()) {
                    String cityId = entry.getKey();
                    String cityName = entry.getValue();
                    try {
                        String rawJson = HttpUtil.getDailyForecastWeather(cityId, days);
                        if (rawJson == null || rawJson.isBlank()) {
                            continue;
                        }
                        WeatherEnvelope<WeatherForecastPayload> envelope =
                                WeatherJsonMapper.buildForecastEnvelope(cityId, cityName, days, rawJson);
                        WeatherForecastRepository.save(envelope, rawJson);
                        System.out.println("forecast saved: " + cityName + " " + days);
                        Thread.sleep(150);
                    } catch (Exception e) {
                        System.err.println("forecast ingest failed: " + cityName + " " + days + " -> " + e.getMessage());
                    }
                }
            }
        }
    }
}
