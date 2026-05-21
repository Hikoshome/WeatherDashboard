package com.itheima.flinkpro.util;

import com.itheima.flinkpro.model.WeatherEnvelope;
import com.itheima.flinkpro.model.WeatherForecastDailySnapshot;
import com.itheima.flinkpro.model.WeatherForecastPayload;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public final class WeatherForecastRepository {
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private WeatherForecastRepository() {
    }

    public static void save(WeatherEnvelope<WeatherForecastPayload> envelope, String rawJson) {
        if (envelope == null || envelope.payload == null || envelope.payload.daily == null || envelope.payload.daily.isEmpty()) {
            return;
        }
        insertDaily(envelope, rawJson);
    }

    private static void insertDaily(WeatherEnvelope<WeatherForecastPayload> envelope, String rawJson) {
        String sql = "INSERT INTO weather_forecast_daily("
                + "city_id, city_name, province_name, forecast_days, fx_date, sunrise, sunset, moonrise, moonset, moon_phase, "
                + "moon_phase_icon, temp_max, temp_min, icon_day, text_day, icon_night, text_night, wind360_day, wind_dir_day, "
                + "wind_scale_day, wind_speed_day, wind360_night, wind_dir_night, wind_scale_night, wind_speed_night, humidity, "
                + "precip, pressure, vis, cloud, uv_index, source_code, source_fx_link, raw_json"
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE "
                + "sunrise=VALUES(sunrise), sunset=VALUES(sunset), moonrise=VALUES(moonrise), moonset=VALUES(moonset), "
                + "moon_phase=VALUES(moon_phase), moon_phase_icon=VALUES(moon_phase_icon), temp_max=VALUES(temp_max), "
                + "temp_min=VALUES(temp_min), icon_day=VALUES(icon_day), text_day=VALUES(text_day), icon_night=VALUES(icon_night), "
                + "text_night=VALUES(text_night), wind360_day=VALUES(wind360_day), wind_dir_day=VALUES(wind_dir_day), "
                + "wind_scale_day=VALUES(wind_scale_day), wind_speed_day=VALUES(wind_speed_day), wind360_night=VALUES(wind360_night), "
                + "wind_dir_night=VALUES(wind_dir_night), wind_scale_night=VALUES(wind_scale_night), wind_speed_night=VALUES(wind_speed_night), "
                + "humidity=VALUES(humidity), precip=VALUES(precip), pressure=VALUES(pressure), vis=VALUES(vis), cloud=VALUES(cloud), "
                + "uv_index=VALUES(uv_index), source_code=VALUES(source_code), source_fx_link=VALUES(source_fx_link), raw_json=VALUES(raw_json)";

        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (WeatherForecastDailySnapshot daily : envelope.payload.daily) {
                ps.setString(1, envelope.cityId);
                ps.setString(2, envelope.cityName);
                ps.setString(3, envelope.provinceName);
                ps.setString(4, envelope.queryDate);
                ps.setDate(5, java.sql.Date.valueOf(LocalDate.parse(daily.fxDate, DATE_FORMATTER)));
                ps.setString(6, daily.sunrise);
                ps.setString(7, daily.sunset);
                ps.setString(8, daily.moonrise);
                ps.setString(9, daily.moonset);
                ps.setString(10, daily.moonPhase);
                ps.setString(11, daily.moonPhaseIcon);
                ps.setBigDecimal(12, toDecimal(daily.tempMax));
                ps.setBigDecimal(13, toDecimal(daily.tempMin));
                ps.setString(14, daily.iconDay);
                ps.setString(15, daily.textDay);
                ps.setString(16, daily.iconNight);
                ps.setString(17, daily.textNight);
                ps.setBigDecimal(18, toDecimal(daily.wind360Day));
                ps.setString(19, daily.windDirDay);
                ps.setString(20, daily.windScaleDay);
                ps.setBigDecimal(21, toDecimal(daily.windSpeedDay));
                ps.setBigDecimal(22, toDecimal(daily.wind360Night));
                ps.setString(23, daily.windDirNight);
                ps.setString(24, daily.windScaleNight);
                ps.setBigDecimal(25, toDecimal(daily.windSpeedNight));
                ps.setBigDecimal(26, toDecimal(daily.humidity));
                ps.setBigDecimal(27, toDecimal(daily.precip));
                ps.setBigDecimal(28, toDecimal(daily.pressure));
                ps.setBigDecimal(29, toDecimal(daily.vis));
                ps.setBigDecimal(30, toDecimal(daily.cloud));
                ps.setBigDecimal(31, toDecimal(daily.uvIndex));
                ps.setString(32, envelope.sourceCode);
                ps.setString(33, envelope.sourceFxLink);
                ps.setString(34, rawJson);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to insert forecast daily", e);
        }
    }

    private static BigDecimal toDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value);
        } catch (Exception e) {
            return null;
        }
    }
}
