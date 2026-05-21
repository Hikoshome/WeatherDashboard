package com.itheima.flinkpro.model;

public class WeatherEnvelope<T> {
    public String dataType;
    public String scopeType;
    public String provinceName;
    public String cityId;
    public String cityName;
    public String queryDate;
    public String sourceCode;
    public String sourceFxLink;
    public String sourceUpdateTime;
    public long ts;
    public T payload;
}
