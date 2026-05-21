package com.itheima.flinkpro.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.itheima.flinkpro.model.ProvinceCityMetric;
import com.itheima.flinkpro.model.ProvinceDashboardResponse;
import com.itheima.flinkpro.model.ProvinceDistributionItem;
import com.itheima.flinkpro.model.ProvinceSummarySnapshot;
import com.itheima.flinkpro.model.ProvinceTrendPoint;
import com.itheima.flinkpro.model.ProvinceWarningItem;
import com.itheima.flinkpro.model.WeatherRankItem;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.repository.ProvinceDashboardRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ProvinceDashboardService {
    private final ProvinceDashboardRepository repository = new ProvinceDashboardRepository();

    public ProvinceDashboardResponse buildDashboard(int trendLimit) {
        ProvinceDashboardResponse response = new ProvinceDashboardResponse();
        response.provinceName = WeatherPlatformConfig.PROVINCE_NAME;
        response.generatedAt = System.currentTimeMillis();

        String summaryRaw = repository.loadProvinceSummaryRaw();
        JSONObject summaryObj = parseObject(summaryRaw);
        if (summaryObj != null) {
            response.summary = parseSummary(summaryObj);
            response.topTempCities = parseRank(summaryObj.getJSONArray("topTempCities"), "temp", "温度", response.summary.windowEnd);
            response.topHumidityCities = parseRank(summaryObj.getJSONArray("topHumidityCities"), "humidity", "湿度", response.summary.windowEnd);
            response.topWindCities = parseRank(summaryObj.getJSONArray("topWindCities"), "windSpeed", "风速", response.summary.windowEnd);
            response.topPrecipCities = parseRank(summaryObj.getJSONArray("topPrecipCities"), "precip", "降水", response.summary.windowEnd);
            response.weatherDistribution = parseDistribution(summaryObj.getJSONArray("weatherDistribution"), "text");
            response.warningLevelDistribution = parseDistribution(summaryObj.getJSONArray("warningLevelDistribution"), "warningLevel");
            response.warningCodeDistribution = parseDistribution(summaryObj.getJSONArray("warningCodeDistribution"), "warningCode");
            response.warnings = parseWarnings(summaryObj.getJSONArray("warnings"));
        }

        response.trend1m = parseTrend(repository.loadProvinceTrendRaw(Math.max(1, trendLimit)));
        response.cityMetrics = parseCityMetrics(repository.loadAllCityMetricRaw());
        return response;
    }

    public ProvinceSummarySnapshot loadSummary() {
        JSONObject obj = parseObject(repository.loadProvinceSummaryRaw());
        return obj == null ? new ProvinceSummarySnapshot() : parseSummary(obj);
    }

    public List<ProvinceTrendPoint> loadTrend(int limit) {
        return parseTrend(repository.loadProvinceTrendRaw(Math.max(1, limit)));
    }

    public List<ProvinceCityMetric> loadCityMetrics() {
        return parseCityMetrics(repository.loadAllCityMetricRaw());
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
        s.warningCityCount = obj.getInteger("warningCityCount");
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
            ProvinceTrendPoint p = new ProvinceTrendPoint();
            p.pointTime = obj.getLongValue("pointTime");
            p.activeCityCount = obj.getInteger("activeCityCount");
            p.warningCityCount = obj.getInteger("warningCityCount");
            p.avgTemp = obj.getDouble("avgTemp");
            p.avgHumidity = obj.getDouble("avgHumidity");
            p.avgWindSpeed = obj.getDouble("avgWindSpeed");
            p.totalPrecip = obj.getDouble("totalPrecip");
            list.add(p);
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

    private List<WeatherRankItem> parseRank(JSONArray arr, String metricField, String metricName, long statTime) {
        List<WeatherRankItem> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        String statTimeText = String.valueOf(statTime);
        for (int i = 0; i < arr.size(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            if (obj == null) {
                continue;
            }
            WeatherRankItem item = new WeatherRankItem();
            item.rankNum = obj.getIntValue("rankNum");
            item.cityId = obj.getString("cityId");
            item.cityName = obj.getString("cityName");
            item.metricName = metricName;
            item.metricValue = valueToText(obj.get(metricField));
            item.statTime = statTimeText;
            list.add(item);
        }
        return list;
    }

    private List<ProvinceDistributionItem> parseDistribution(JSONArray arr, String nameField) {
        List<ProvinceDistributionItem> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (int i = 0; i < arr.size(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            if (obj == null) {
                continue;
            }
            ProvinceDistributionItem item = new ProvinceDistributionItem();
            item.name = obj.getString(nameField);
            item.count = obj.getInteger("count");
            list.add(item);
        }
        return list;
    }

    private List<ProvinceWarningItem> parseWarnings(JSONArray arr) {
        List<ProvinceWarningItem> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (int i = 0; i < arr.size(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            if (obj == null) {
                continue;
            }
            ProvinceWarningItem item = new ProvinceWarningItem();
            item.cityId = obj.getString("cityId");
            item.cityName = obj.getString("cityName");
            item.warningCode = obj.getString("warningCode");
            item.warningTitle = obj.getString("warningTitle");
            item.warningLevel = obj.getString("warningLevel");
            list.add(item);
        }
        return list;
    }

    private String valueToText(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
