package com.itheima.flinkpro.model;

public class WeatherCityEvent {
    public String eventType;
    public String cityId;
    public String cityName;
    public String provinceName;
    public long ts;

    public Double temp;
    public Double humidity;
    public Double windSpeed;
    public Double precip;
    public String text;

    public String warningCode;
    public String warningTitle;
    public String warningLevel;
    public String rawPayload;
}
