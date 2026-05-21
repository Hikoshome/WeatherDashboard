package com.itheima.flinkpro.util;

import com.itheima.flinkpro.model.WeatherEnvelope;
import com.itheima.flinkpro.model.WeatherHistoryHourlySnapshot;
import com.itheima.flinkpro.model.WeatherHistoryPayload;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

public final class WeatherHistoryRepository {
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private WeatherHistoryRepository() {
    }

    public static void save(WeatherEnvelope<WeatherHistoryPayload> envelope, String rawJson) {
        if (envelope == null || envelope.payload == null || envelope.payload.daily == null) {
            return;
        }

        insertDaily(envelope, rawJson);
        insertHourly(envelope, rawJson);
    }

    private static void insertDaily(WeatherEnvelope<WeatherHistoryPayload> envelope, String rawJson) {
        String sql = "INSERT INTO weather_history_daily("
                + "city_id, city_name, province_name, weather_date, sunrise, sunset, moonrise, moonset, moon_phase, "
                + "temp_max, temp_min, humidity, precip, pressure, source_code, source_fx_link, raw_json"
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE "
                + "sunrise=VALUES(sunrise), sunset=VALUES(sunset), moonrise=VALUES(moonrise), moonset=VALUES(moonset), "
                + "moon_phase=VALUES(moon_phase), temp_max=VALUES(temp_max), temp_min=VALUES(temp_min), "
                + "humidity=VALUES(humidity), precip=VALUES(precip), pressure=VALUES(pressure), "
                + "source_code=VALUES(source_code), source_fx_link=VALUES(source_fx_link), raw_json=VALUES(raw_json)";

        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            var daily = envelope.payload.daily;
            ps.setString(1, envelope.cityId);
            ps.setString(2, envelope.cityName);
            ps.setString(3, envelope.provinceName);
            ps.setDate(4, java.sql.Date.valueOf(LocalDate.parse(daily.date, DATE_FORMATTER)));
            ps.setString(5, daily.sunrise);
            ps.setString(6, daily.sunset);
            ps.setString(7, daily.moonrise);
            ps.setString(8, daily.moonset);
            ps.setString(9, daily.moonPhase);
            ps.setBigDecimal(10, toDecimal(daily.tempMax));
            ps.setBigDecimal(11, toDecimal(daily.tempMin));
            ps.setBigDecimal(12, toDecimal(daily.humidity));
            ps.setBigDecimal(13, toDecimal(daily.precip));
            ps.setBigDecimal(14, toDecimal(daily.pressure));
            ps.setString(15, envelope.sourceCode);
            ps.setString(16, envelope.sourceFxLink);
            ps.setString(17, rawJson);
            ps.executeUpdate();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to insert history daily", e);
        }
    }

    private static void insertHourly(WeatherEnvelope<WeatherHistoryPayload> envelope, String rawJson) {
        if (envelope.payload.hourly == null || envelope.payload.hourly.isEmpty()) {
            return;
        }

        String sql = "INSERT INTO weather_history_hourly("
                + "city_id, city_name, province_name, weather_date, weather_time, temp, icon, text, wind360, wind_dir, "
                + "wind_scale, wind_speed, humidity, precip, pressure, source_code, source_fx_link, raw_json"
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE "
                + "temp=VALUES(temp), icon=VALUES(icon), text=VALUES(text), wind360=VALUES(wind360), wind_dir=VALUES(wind_dir), "
                + "wind_scale=VALUES(wind_scale), wind_speed=VALUES(wind_speed), humidity=VALUES(humidity), "
                + "precip=VALUES(precip), pressure=VALUES(pressure), source_code=VALUES(source_code), "
                + "source_fx_link=VALUES(source_fx_link), raw_json=VALUES(raw_json)";

        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (WeatherHistoryHourlySnapshot hourly : envelope.payload.hourly) {
                ps.setString(1, envelope.cityId);
                ps.setString(2, envelope.cityName);
                ps.setString(3, envelope.provinceName);
                LocalDate date = LocalDate.parse(hourly.time.substring(0, 10), DATE_FORMATTER);
                ps.setDate(4, java.sql.Date.valueOf(date));
                ps.setTimestamp(5, Timestamp.valueOf(OffsetDateTime.parse(hourly.time).toLocalDateTime()));
                ps.setBigDecimal(6, toDecimal(hourly.temp));
                ps.setString(7, hourly.icon);
                ps.setString(8, hourly.text);
                ps.setBigDecimal(9, toDecimal(hourly.wind360));
                ps.setString(10, hourly.windDir);
                ps.setString(11, hourly.windScale);
                ps.setBigDecimal(12, toDecimal(hourly.windSpeed));
                ps.setBigDecimal(13, toDecimal(hourly.humidity));
                ps.setBigDecimal(14, toDecimal(hourly.precip));
                ps.setBigDecimal(15, toDecimal(hourly.pressure));
                ps.setString(16, envelope.sourceCode);
                ps.setString(17, envelope.sourceFxLink);
                ps.setString(18, rawJson);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to insert history hourly", e);
        }
    }

    private static java.math.BigDecimal toDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new java.math.BigDecimal(value);
        } catch (Exception e) {
            return null;
        }
    }
}
