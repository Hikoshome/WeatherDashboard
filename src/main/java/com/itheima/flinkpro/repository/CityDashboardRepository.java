package com.itheima.flinkpro.repository;

import com.itheima.flinkpro.model.WeatherHistoryDailySnapshot;
import com.itheima.flinkpro.model.WeatherHistoryHourlySnapshot;
import com.itheima.flinkpro.model.WeatherForecastDailySnapshot;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.RedisUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class CityDashboardRepository {

    public CityMeta findCityMeta(String cityId) {
        String sql = "SELECT city_id, city_name, province_name FROM weather_city_meta WHERE city_id = ?";
        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cityId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    CityMeta meta = new CityMeta();
                    meta.cityId = rs.getString("city_id");
                    meta.cityName = rs.getString("city_name");
                    meta.provinceName = rs.getString("province_name");
                    return meta;
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to query city meta", e);
        }
        return null;
    }

    public String getRedisValue(String key) {
        return RedisUtil.get(key);
    }

    public List<WeatherHistoryHourlySnapshot> listHourlyTrend(String cityId, int limit) {
        String recentSql = "SELECT weather_time, temp, text, wind360, wind_dir, wind_scale, wind_speed, humidity, precip, pressure "
                + "FROM weather_history_hourly WHERE city_id = ? AND weather_time >= DATE_SUB(NOW(), INTERVAL ? HOUR) "
                + "ORDER BY weather_time ASC";
        String fallbackSql = "SELECT weather_time, temp, text, wind360, wind_dir, wind_scale, wind_speed, humidity, precip, pressure "
                + "FROM weather_history_hourly WHERE city_id = ? ORDER BY weather_time DESC LIMIT ?";
        List<WeatherHistoryHourlySnapshot> result = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             PreparedStatement recentPs = conn.prepareStatement(recentSql);
             PreparedStatement fallbackPs = conn.prepareStatement(fallbackSql)) {
            recentPs.setString(1, cityId);
            recentPs.setInt(2, limit);
            try (ResultSet rs = recentPs.executeQuery()) {
                while (rs.next()) {
                    result.add(mapHourlyRow(rs));
                }
            }
            // Historical hourly data is ingested by day. During daytime, NOW()-24h may return too few rows.
            // Fall back to latest 24 rows to keep the chart complete.
            if (result.size() < 12) {
                result.clear();
                fallbackPs.setString(1, cityId);
                fallbackPs.setInt(2, limit);
                try (ResultSet rs = fallbackPs.executeQuery()) {
                    while (rs.next()) {
                        result.add(mapHourlyRow(rs));
                    }
                }
                java.util.Collections.reverse(result);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to query hourly trend", e);
        }
        return result;
    }

    public List<WeatherHistoryHourlySnapshot> listHourlyTrendByDays(String cityId, int days) {
        String sql = "SELECT weather_time, temp, text, wind360, wind_dir, wind_scale, wind_speed, humidity, precip, pressure "
                + "FROM weather_history_hourly WHERE city_id = ? AND weather_time >= DATE_SUB(NOW(), INTERVAL ? DAY) "
                + "ORDER BY weather_time ASC";
        List<WeatherHistoryHourlySnapshot> result = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cityId);
            ps.setInt(2, days);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapHourlyRow(rs));
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to query hourly trend by days", e);
        }
        return result;
    }

    private WeatherHistoryHourlySnapshot mapHourlyRow(ResultSet rs) throws java.sql.SQLException {
        WeatherHistoryHourlySnapshot item = new WeatherHistoryHourlySnapshot();
        item.time = rs.getTimestamp("weather_time") == null ? null : rs.getTimestamp("weather_time").toString();
        item.temp = toStr(rs.getBigDecimal("temp"));
        item.text = rs.getString("text");
        item.wind360 = toStr(rs.getBigDecimal("wind360"));
        item.windDir = rs.getString("wind_dir");
        item.windScale = rs.getString("wind_scale");
        item.windSpeed = toStr(rs.getBigDecimal("wind_speed"));
        item.humidity = toStr(rs.getBigDecimal("humidity"));
        item.precip = toStr(rs.getBigDecimal("precip"));
        item.pressure = toStr(rs.getBigDecimal("pressure"));
        return item;
    }

    public List<WeatherHistoryDailySnapshot> listDailyHistory(String cityId, int limit) {
        String sql = "SELECT weather_date, sunrise, sunset, moonrise, moonset, moon_phase, temp_max, temp_min, humidity, precip, pressure "
                + "FROM weather_history_daily WHERE city_id = ? ORDER BY weather_date DESC LIMIT ?";
        List<WeatherHistoryDailySnapshot> result = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cityId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    WeatherHistoryDailySnapshot item = new WeatherHistoryDailySnapshot();
                    item.date = rs.getDate("weather_date") == null ? null : rs.getDate("weather_date").toString();
                    item.sunrise = rs.getString("sunrise");
                    item.sunset = rs.getString("sunset");
                    item.moonrise = rs.getString("moonrise");
                    item.moonset = rs.getString("moonset");
                    item.moonPhase = rs.getString("moon_phase");
                    item.tempMax = toStr(rs.getBigDecimal("temp_max"));
                    item.tempMin = toStr(rs.getBigDecimal("temp_min"));
                    item.humidity = toStr(rs.getBigDecimal("humidity"));
                    item.precip = toStr(rs.getBigDecimal("precip"));
                    item.pressure = toStr(rs.getBigDecimal("pressure"));
                    result.add(item);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to query daily history", e);
        }
        java.util.Collections.reverse(result);
        return result;
    }

    public List<WeatherForecastDailySnapshot> listDailyForecast(String cityId, String forecastDays, int limit) {
        String sql = "SELECT fx_date, sunrise, sunset, moonrise, moonset, moon_phase, moon_phase_icon, temp_max, temp_min, "
                + "icon_day, text_day, icon_night, text_night, wind360_day, wind_dir_day, wind_scale_day, wind_speed_day, "
                + "wind360_night, wind_dir_night, wind_scale_night, wind_speed_night, humidity, precip, pressure, vis, cloud, uv_index "
                + "FROM weather_forecast_daily WHERE city_id = ? AND forecast_days = ? AND fx_date >= CURDATE() ORDER BY fx_date ASC LIMIT ?";
        List<WeatherForecastDailySnapshot> result = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cityId);
            ps.setString(2, forecastDays);
            ps.setInt(3, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    WeatherForecastDailySnapshot item = new WeatherForecastDailySnapshot();
                    item.fxDate = rs.getDate("fx_date") == null ? null : rs.getDate("fx_date").toString();
                    item.sunrise = rs.getString("sunrise");
                    item.sunset = rs.getString("sunset");
                    item.moonrise = rs.getString("moonrise");
                    item.moonset = rs.getString("moonset");
                    item.moonPhase = rs.getString("moon_phase");
                    item.moonPhaseIcon = rs.getString("moon_phase_icon");
                    item.tempMax = toStr(rs.getBigDecimal("temp_max"));
                    item.tempMin = toStr(rs.getBigDecimal("temp_min"));
                    item.iconDay = rs.getString("icon_day");
                    item.textDay = rs.getString("text_day");
                    item.iconNight = rs.getString("icon_night");
                    item.textNight = rs.getString("text_night");
                    item.wind360Day = toStr(rs.getBigDecimal("wind360_day"));
                    item.windDirDay = rs.getString("wind_dir_day");
                    item.windScaleDay = rs.getString("wind_scale_day");
                    item.windSpeedDay = toStr(rs.getBigDecimal("wind_speed_day"));
                    item.wind360Night = toStr(rs.getBigDecimal("wind360_night"));
                    item.windDirNight = rs.getString("wind_dir_night");
                    item.windScaleNight = rs.getString("wind_scale_night");
                    item.windSpeedNight = toStr(rs.getBigDecimal("wind_speed_night"));
                    item.humidity = toStr(rs.getBigDecimal("humidity"));
                    item.precip = toStr(rs.getBigDecimal("precip"));
                    item.pressure = toStr(rs.getBigDecimal("pressure"));
                    item.vis = toStr(rs.getBigDecimal("vis"));
                    item.cloud = toStr(rs.getBigDecimal("cloud"));
                    item.uvIndex = toStr(rs.getBigDecimal("uv_index"));
                    result.add(item);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to query forecast trend", e);
        }
        return result;
    }

    private String toStr(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    public static class CityMeta {
        public String cityId;
        public String cityName;
        public String provinceName;
    }
}

