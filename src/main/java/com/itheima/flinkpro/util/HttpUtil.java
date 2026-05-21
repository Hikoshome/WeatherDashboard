package com.itheima.flinkpro.util;

import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class HttpUtil {
    private static final OkHttpClient client = new OkHttpClient();
    private static final String DOMAIN = "pk3yfrxawa.re.qweatherapi.com";
    private static final String HISTORY_PATH = "/v7/historical/weather";
    private static final String DAILY_FORECAST_PATH_PREFIX = "/v7/weather/";
    private static final DateTimeFormatter BASIC_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    // 实时天气
    public static String getRealTimeWeather(String location) {
        String url = "https://" + DOMAIN + "/v7/weather/now?location=" + location + "&key=" + WeatherPlatformConfig.WEATHER_API_KEY;
        return get(url);
    }

    // 生活指数
    public static String getIndicesWeather(String location) {
        String url = "https://" + DOMAIN + "/v7/indices/1d?location=" + location + "&key=" + WeatherPlatformConfig.WEATHER_API_KEY + "&type=0";
        return get(url);
    }

    // 预警
    public static String getWarningWeather(String location) {
        String url = "https://" + DOMAIN + "/v7/warning/now?location=" + location + "&key=" + WeatherPlatformConfig.WEATHER_API_KEY;
        return get(url);
    }

    // 历史天气，默认取昨天
    public static String getHistoricalWeather(String location) {
        return getHistoricalWeather(location, LocalDate.now().minusDays(1));
    }

    // 历史天气，支持指定日期（格式 yyyyMMdd）
    public static String getHistoricalWeather(String location, LocalDate date) {
        String url = "https://" + DOMAIN + HISTORY_PATH
                + "?location=" + location
                + "&date=" + BASIC_DATE.format(date)
                + "&key=" + WeatherPlatformConfig.WEATHER_API_KEY;
        return get(url);
    }

    // 每日预报，默认7天
    public static String getDailyForecastWeather(String location) {
        return getDailyForecastWeather(location, "7d");
    }

    // 每日预报，支持3d/7d/10d/15d/30d
    public static String getDailyForecastWeather(String location, String days) {
        String url = "https://" + DOMAIN + DAILY_FORECAST_PATH_PREFIX + days
                + "?location=" + location
                + "&key=" + WeatherPlatformConfig.WEATHER_API_KEY;
        return get(url);
    }

    private static String get(String url) {
        Request request = new Request.Builder().url(url).build();
        try (Response response = client.newCall(request).execute()) {
            if (response.isSuccessful() && response.body() != null) {
                return response.body().string();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "";
    }
}
