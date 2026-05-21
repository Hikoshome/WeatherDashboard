package com.itheima.flinkpro.demo;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itheima.flinkpro.model.ProvinceCityMetric;
import com.itheima.flinkpro.model.ProvinceDashboardResponse;
import com.itheima.flinkpro.model.ProvinceSummarySnapshot;
import com.itheima.flinkpro.model.ProvinceTrendPoint;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DemoProvinceDashboardService {
    private final DemoProvinceDashboardRepository repository = new DemoProvinceDashboardRepository();

    public ProvinceDashboardResponse buildDashboard(int trendLimit) {
        ProvinceDashboardResponse response = new ProvinceDashboardResponse();
        response.provinceName = WeatherPlatformConfig.PROVINCE_NAME + " Test";
        response.generatedAt = System.currentTimeMillis();

        JSONObject summaryObj = parseObject(repository.loadProvinceSummaryRaw());
        if (summaryObj != null) {
            response.summary = parseSummary(summaryObj);
        }
        response.trend1m = parseTrend(repository.loadProvinceTrendRaw(Math.max(1, trendLimit)));
        response.cityMetrics = parseCityMetrics(repository.loadAllCityMetricRaw());
        return response;
    }

    private JSONObject parseObject(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return JSON.parseObject(raw);
        } catch (Exception e) {
            return null;
        }
    }

    private ProvinceSummarySnapshot parseSummary(JSONObject obj) {
        ProvinceSummarySnapshot s = new ProvinceSummarySnapshot();
        s.windowStart = obj.getLongValue("windowStart");
        s.windowEnd = obj.getLongValue("windowEnd");
        s.activeCityCount = obj.getInteger("activeCityCount");
        s.avgTemp = obj.getDouble("avgTemp");
        s.avgHumidity = obj.getDouble("avgHumidity");
        s.avgWindSpeed = obj.getDouble("avgWindSpeed");
        s.totalPrecip = obj.getDouble("totalPrecip");
        s.maxTemp = obj.getDouble("maxTemp");
        s.maxTempCity = obj.getString("maxTempCity");
        s.minTemp = obj.getDouble("minTemp");
        s.minTempCity = obj.getString("minTempCity");
        return s;
    }

    private List<ProvinceTrendPoint> parseTrend(List<String> rawList) {
        List<ProvinceTrendPoint> list = new ArrayList<>();
        for (String raw : rawList) {
            JSONObject obj = parseObject(raw);
            if (obj == null) {
                continue;
            }
            ProvinceTrendPoint point = new ProvinceTrendPoint();
            point.pointTime = obj.getLongValue("pointTime");
            point.activeCityCount = obj.getInteger("activeCityCount");
            point.avgTemp = obj.getDouble("avgTemp");
            point.avgHumidity = obj.getDouble("avgHumidity");
            point.avgWindSpeed = obj.getDouble("avgWindSpeed");
            point.totalPrecip = obj.getDouble("totalPrecip");
            list.add(point);
        }
        Collections.reverse(list);
        return list;
    }

    private List<ProvinceCityMetric> parseCityMetrics(List<String> rawList) {
        List<ProvinceCityMetric> list = new ArrayList<>();
        for (String raw : rawList) {
            JSONObject obj = parseObject(raw);
            if (obj == null) {
                continue;
            }
            ProvinceCityMetric item = new ProvinceCityMetric();
            item.cityId = obj.getString("cityId");
            item.cityName = obj.getString("cityName");
            item.ts = obj.getLong("ts");
            item.temp = obj.getDouble("temp");
            item.humidity = obj.getDouble("humidity");
            item.windSpeed = obj.getDouble("windSpeed");
            item.precip = obj.getDouble("precip");
            item.text = obj.getString("text");
            list.add(item);
        }
        return list;
    }
}
