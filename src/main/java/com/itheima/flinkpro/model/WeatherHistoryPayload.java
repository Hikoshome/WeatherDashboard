package com.itheima.flinkpro.model;

import java.util.ArrayList;
import java.util.List;

public class WeatherHistoryPayload {
    public WeatherHistoryDailySnapshot daily;
    public List<WeatherHistoryHourlySnapshot> hourly = new ArrayList<>();
}
