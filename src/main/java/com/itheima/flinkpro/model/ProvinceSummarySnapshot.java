package com.itheima.flinkpro.model;

public class ProvinceSummarySnapshot {
    public long windowStart;
    public long windowEnd;
    public Integer activeCityCount;
    public Integer warningCityCount;

    public Double avgTemp;
    public Double avgHumidity;
    public Double avgWindSpeed;
    public Double totalPrecip;

    public Double maxTemp;
    public String maxTempCity;
    public Double minTemp;
    public String minTempCity;
}
