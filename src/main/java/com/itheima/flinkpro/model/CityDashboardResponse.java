package com.itheima.flinkpro.model;

import java.util.ArrayList;
import java.util.List;

public class CityDashboardResponse {
    public String cityId;
    public String cityName;
    public String provinceName;
    public WeatherEnvelope<WeatherNowSnapshot> currentWeather;
    public List<CityIndexItem> indices = new ArrayList<>();
    public List<CityWarningItem> warnings = new ArrayList<>();
    public List<WeatherHistoryHourlySnapshot> hourlyTrend = new ArrayList<>();
    public List<WeatherForecastDailySnapshot> forecastTrend = new ArrayList<>();
}
