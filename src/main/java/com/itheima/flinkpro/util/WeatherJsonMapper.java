package com.itheima.flinkpro.util;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.itheima.flinkpro.model.WeatherEnvelope;
import com.itheima.flinkpro.model.WeatherForecastDailySnapshot;
import com.itheima.flinkpro.model.WeatherForecastPayload;
import com.itheima.flinkpro.model.WeatherHistoryDailySnapshot;
import com.itheima.flinkpro.model.WeatherHistoryHourlySnapshot;
import com.itheima.flinkpro.model.WeatherHistoryPayload;
import com.itheima.flinkpro.model.WeatherNowSnapshot;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;

import java.time.LocalDate;
import java.util.ArrayList;

public final class WeatherJsonMapper {
    private WeatherJsonMapper() {
    }

    public static WeatherEnvelope<WeatherNowSnapshot> buildNowEnvelope(String cityId, String cityName, String rawJson) {
        JSONObject root = parse(rawJson);
        WeatherEnvelope<WeatherNowSnapshot> envelope = new WeatherEnvelope<>();
        envelope.dataType = "NOW";
        envelope.scopeType = "CITY";
        envelope.provinceName = WeatherPlatformConfig.PROVINCE_NAME;
        envelope.cityId = cityId;
        envelope.cityName = cityName;
        envelope.sourceCode = root.getString("code");
        envelope.sourceFxLink = root.getString("fxLink");
        envelope.sourceUpdateTime = root.getString("updateTime");
        envelope.ts = System.currentTimeMillis();

        JSONObject now = root.getJSONObject("now");
        if (now != null) {
            WeatherNowSnapshot payload = new WeatherNowSnapshot();
            payload.obsTime = now.getString("obsTime");
            payload.temp = now.getString("temp");
            payload.feelsLike = now.getString("feelsLike");
            payload.icon = now.getString("icon");
            payload.text = now.getString("text");
            payload.wind360 = now.getString("wind360");
            payload.windDir = now.getString("windDir");
            payload.windScale = now.getString("windScale");
            payload.windSpeed = now.getString("windSpeed");
            payload.humidity = now.getString("humidity");
            payload.precip = now.getString("precip");
            payload.pressure = now.getString("pressure");
            payload.vis = now.getString("vis");
            payload.cloud = now.getString("cloud");
            payload.dew = now.getString("dew");
            envelope.payload = payload;
        }
        return envelope;
    }

    public static WeatherEnvelope<WeatherHistoryPayload> buildHistoryEnvelope(String cityId, String cityName, LocalDate queryDate, String rawJson) {
        JSONObject root = parse(rawJson);
        WeatherEnvelope<WeatherHistoryPayload> envelope = new WeatherEnvelope<>();
        envelope.dataType = "HISTORY";
        envelope.scopeType = "CITY";
        envelope.provinceName = WeatherPlatformConfig.PROVINCE_NAME;
        envelope.cityId = cityId;
        envelope.cityName = cityName;
        envelope.queryDate = queryDate.toString();
        envelope.sourceCode = root.getString("code");
        envelope.sourceFxLink = root.getString("fxLink");
        envelope.ts = System.currentTimeMillis();

        WeatherHistoryPayload payload = new WeatherHistoryPayload();

        JSONObject daily = root.getJSONObject("weatherDaily");
        if (daily != null) {
            WeatherHistoryDailySnapshot dailySnapshot = new WeatherHistoryDailySnapshot();
            dailySnapshot.date = daily.getString("date");
            dailySnapshot.sunrise = daily.getString("sunrise");
            dailySnapshot.sunset = daily.getString("sunset");
            dailySnapshot.moonrise = daily.getString("moonrise");
            dailySnapshot.moonset = daily.getString("moonset");
            dailySnapshot.moonPhase = daily.getString("moonPhase");
            dailySnapshot.tempMax = daily.getString("tempMax");
            dailySnapshot.tempMin = daily.getString("tempMin");
            dailySnapshot.humidity = daily.getString("humidity");
            dailySnapshot.precip = daily.getString("precip");
            dailySnapshot.pressure = daily.getString("pressure");
            payload.daily = dailySnapshot;
        }

        JSONArray hourlyArray = root.getJSONArray("weatherHourly");
        if (hourlyArray != null) {
            payload.hourly = new ArrayList<>(hourlyArray.size());
            for (int i = 0; i < hourlyArray.size(); i++) {
                JSONObject item = hourlyArray.getJSONObject(i);
                if (item == null) {
                    continue;
                }
                WeatherHistoryHourlySnapshot hourly = new WeatherHistoryHourlySnapshot();
                hourly.time = item.getString("time");
                hourly.temp = item.getString("temp");
                hourly.icon = item.getString("icon");
                hourly.text = item.getString("text");
                hourly.wind360 = item.getString("wind360");
                hourly.windDir = item.getString("windDir");
                hourly.windScale = item.getString("windScale");
                hourly.windSpeed = item.getString("windSpeed");
                hourly.humidity = item.getString("humidity");
                hourly.precip = item.getString("precip");
                hourly.pressure = item.getString("pressure");
                payload.hourly.add(hourly);
            }
        }

        envelope.payload = payload;
        return envelope;
    }

    public static WeatherEnvelope<WeatherForecastPayload> buildForecastEnvelope(String cityId, String cityName, String days, String rawJson) {
        JSONObject root = parse(rawJson);
        WeatherEnvelope<WeatherForecastPayload> envelope = new WeatherEnvelope<>();
        envelope.dataType = "FORECAST";
        envelope.scopeType = "CITY";
        envelope.provinceName = WeatherPlatformConfig.PROVINCE_NAME;
        envelope.cityId = cityId;
        envelope.cityName = cityName;
        envelope.queryDate = days;
        envelope.sourceCode = root.getString("code");
        envelope.sourceFxLink = root.getString("fxLink");
        envelope.sourceUpdateTime = root.getString("updateTime");
        envelope.ts = System.currentTimeMillis();

        WeatherForecastPayload payload = new WeatherForecastPayload();
        JSONArray dailyArray = root.getJSONArray("daily");
        if (dailyArray != null) {
            payload.daily = new ArrayList<>(dailyArray.size());
            for (int i = 0; i < dailyArray.size(); i++) {
                JSONObject item = dailyArray.getJSONObject(i);
                if (item == null) {
                    continue;
                }
                WeatherForecastDailySnapshot daily = new WeatherForecastDailySnapshot();
                daily.fxDate = item.getString("fxDate");
                daily.sunrise = item.getString("sunrise");
                daily.sunset = item.getString("sunset");
                daily.moonrise = item.getString("moonrise");
                daily.moonset = item.getString("moonset");
                daily.moonPhase = item.getString("moonPhase");
                daily.moonPhaseIcon = item.getString("moonPhaseIcon");
                daily.tempMax = item.getString("tempMax");
                daily.tempMin = item.getString("tempMin");
                daily.iconDay = item.getString("iconDay");
                daily.textDay = item.getString("textDay");
                daily.iconNight = item.getString("iconNight");
                daily.textNight = item.getString("textNight");
                daily.wind360Day = item.getString("wind360Day");
                daily.windDirDay = item.getString("windDirDay");
                daily.windScaleDay = item.getString("windScaleDay");
                daily.windSpeedDay = item.getString("windSpeedDay");
                daily.wind360Night = item.getString("wind360Night");
                daily.windDirNight = item.getString("windDirNight");
                daily.windScaleNight = item.getString("windScaleNight");
                daily.windSpeedNight = item.getString("windSpeedNight");
                daily.humidity = item.getString("humidity");
                daily.precip = item.getString("precip");
                daily.pressure = item.getString("pressure");
                daily.vis = item.getString("vis");
                daily.cloud = item.getString("cloud");
                daily.uvIndex = item.getString("uvIndex");
                payload.daily.add(daily);
            }
        }
        envelope.payload = payload;
        return envelope;
    }

    private static JSONObject parse(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return new JSONObject();
        }
        try {
            return JSON.parseObject(rawJson);
        } catch (Exception e) {
            return new JSONObject();
        }
    }
}
