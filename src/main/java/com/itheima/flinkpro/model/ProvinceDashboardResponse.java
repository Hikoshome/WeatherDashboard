package com.itheima.flinkpro.model;

import java.util.ArrayList;
import java.util.List;

public class ProvinceDashboardResponse {
    public String provinceName;
    public long generatedAt;

    public ProvinceSummarySnapshot summary = new ProvinceSummarySnapshot();
    public List<ProvinceTrendPoint> trend1m = new ArrayList<>();
    public List<ProvinceCityMetric> cityMetrics = new ArrayList<>();

    public List<WeatherRankItem> topTempCities = new ArrayList<>();
    public List<WeatherRankItem> topHumidityCities = new ArrayList<>();
    public List<WeatherRankItem> topWindCities = new ArrayList<>();
    public List<WeatherRankItem> topPrecipCities = new ArrayList<>();

    public List<ProvinceDistributionItem> weatherDistribution = new ArrayList<>();
    public List<ProvinceDistributionItem> warningLevelDistribution = new ArrayList<>();
    public List<ProvinceDistributionItem> warningCodeDistribution = new ArrayList<>();
    public List<ProvinceWarningItem> warnings = new ArrayList<>();
}
