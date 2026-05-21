package com.itheima.flinkpro.util;

import com.itheima.flinkpro.platform.WeatherPlatformConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public final class WeatherDatabaseInitializer {
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);

    private WeatherDatabaseInitializer() {
    }

    public static void ensureInitialized() {
        if (INITIALIZED.get()) {
            return;
        }
        synchronized (WeatherDatabaseInitializer.class) {
            if (INITIALIZED.get()) {
                return;
            }
            createDatabase();
            createTables();
            seedCityMeta();
            INITIALIZED.set(true);
        }
    }

    private static void createDatabase() {
        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_BASE_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE DATABASE IF NOT EXISTS " + WeatherPlatformConfig.MYSQL_DATABASE
                    + " DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to create database", e);
        }
    }

    private static void createTables() {
        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS weather_city_meta ("
                    + "city_id VARCHAR(20) PRIMARY KEY,"
                    + "city_name VARCHAR(50) NOT NULL,"
                    + "province_name VARCHAR(50) NOT NULL,"
                    + "display_order INT NOT NULL,"
                    + "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            stmt.execute("CREATE TABLE IF NOT EXISTS weather_history_daily ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                    + "city_id VARCHAR(20) NOT NULL,"
                    + "city_name VARCHAR(50) NOT NULL,"
                    + "province_name VARCHAR(50) NOT NULL,"
                    + "weather_date DATE NOT NULL,"
                    + "sunrise VARCHAR(10) NULL,"
                    + "sunset VARCHAR(10) NULL,"
                    + "moonrise VARCHAR(10) NULL,"
                    + "moonset VARCHAR(10) NULL,"
                    + "moon_phase VARCHAR(30) NULL,"
                    + "temp_max DECIMAL(6,2) NULL,"
                    + "temp_min DECIMAL(6,2) NULL,"
                    + "humidity DECIMAL(6,2) NULL,"
                    + "precip DECIMAL(8,2) NULL,"
                    + "pressure DECIMAL(8,2) NULL,"
                    + "source_code VARCHAR(10) NULL,"
                    + "source_fx_link VARCHAR(255) NULL,"
                    + "raw_json LONGTEXT NULL,"
                    + "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "UNIQUE KEY uk_city_date (city_id, weather_date),"
                    + "KEY idx_weather_date (weather_date)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            stmt.execute("CREATE TABLE IF NOT EXISTS weather_history_hourly ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                    + "city_id VARCHAR(20) NOT NULL,"
                    + "city_name VARCHAR(50) NOT NULL,"
                    + "province_name VARCHAR(50) NOT NULL,"
                    + "weather_date DATE NOT NULL,"
                    + "weather_time DATETIME NOT NULL,"
                    + "temp DECIMAL(6,2) NULL,"
                    + "icon VARCHAR(20) NULL,"
                    + "text VARCHAR(50) NULL,"
                    + "wind360 DECIMAL(8,2) NULL,"
                    + "wind_dir VARCHAR(30) NULL,"
                    + "wind_scale VARCHAR(10) NULL,"
                    + "wind_speed DECIMAL(8,2) NULL,"
                    + "humidity DECIMAL(6,2) NULL,"
                    + "precip DECIMAL(8,2) NULL,"
                    + "pressure DECIMAL(8,2) NULL,"
                    + "source_code VARCHAR(10) NULL,"
                    + "source_fx_link VARCHAR(255) NULL,"
                    + "raw_json LONGTEXT NULL,"
                    + "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "UNIQUE KEY uk_city_time (city_id, weather_time),"
                    + "KEY idx_city_date (city_id, weather_date),"
                    + "KEY idx_weather_time (weather_time)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            stmt.execute("CREATE TABLE IF NOT EXISTS weather_forecast_daily ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                    + "city_id VARCHAR(20) NOT NULL,"
                    + "city_name VARCHAR(50) NOT NULL,"
                    + "province_name VARCHAR(50) NOT NULL,"
                    + "forecast_days VARCHAR(4) NOT NULL,"
                    + "fx_date DATE NOT NULL,"
                    + "sunrise VARCHAR(10) NULL,"
                    + "sunset VARCHAR(10) NULL,"
                    + "moonrise VARCHAR(10) NULL,"
                    + "moonset VARCHAR(10) NULL,"
                    + "moon_phase VARCHAR(30) NULL,"
                    + "moon_phase_icon VARCHAR(10) NULL,"
                    + "temp_max DECIMAL(6,2) NULL,"
                    + "temp_min DECIMAL(6,2) NULL,"
                    + "icon_day VARCHAR(20) NULL,"
                    + "text_day VARCHAR(50) NULL,"
                    + "icon_night VARCHAR(20) NULL,"
                    + "text_night VARCHAR(50) NULL,"
                    + "wind360_day DECIMAL(8,2) NULL,"
                    + "wind_dir_day VARCHAR(30) NULL,"
                    + "wind_scale_day VARCHAR(10) NULL,"
                    + "wind_speed_day DECIMAL(8,2) NULL,"
                    + "wind360_night DECIMAL(8,2) NULL,"
                    + "wind_dir_night VARCHAR(30) NULL,"
                    + "wind_scale_night VARCHAR(10) NULL,"
                    + "wind_speed_night DECIMAL(8,2) NULL,"
                    + "humidity DECIMAL(6,2) NULL,"
                    + "precip DECIMAL(8,2) NULL,"
                    + "pressure DECIMAL(8,2) NULL,"
                    + "vis DECIMAL(8,2) NULL,"
                    + "cloud DECIMAL(8,2) NULL,"
                    + "uv_index DECIMAL(6,2) NULL,"
                    + "source_code VARCHAR(10) NULL,"
                    + "source_fx_link VARCHAR(255) NULL,"
                    + "raw_json LONGTEXT NULL,"
                    + "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "UNIQUE KEY uk_city_days_date (city_id, forecast_days, fx_date),"
                    + "KEY idx_fx_date (fx_date),"
                    + "KEY idx_city_days (city_id, forecast_days)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to create tables", e);
        }
    }

    private static void seedCityMeta() {
        try (Connection conn = DriverManager.getConnection(
                WeatherPlatformConfig.MYSQL_URL,
                WeatherPlatformConfig.MYSQL_USER,
                WeatherPlatformConfig.MYSQL_PASSWORD);
             Statement stmt = conn.createStatement()) {
            int order = 1;
            for (Map.Entry<String, String> entry : WeatherPlatformConfig.CITY_MAP.entrySet()) {
                String sql = "INSERT INTO weather_city_meta(city_id, city_name, province_name, display_order) VALUES ('"
                        + entry.getKey() + "', '"
                        + entry.getValue() + "', '"
                        + WeatherPlatformConfig.PROVINCE_NAME + "', "
                        + order++
                        + ") ON DUPLICATE KEY UPDATE city_name=VALUES(city_name), province_name=VALUES(province_name), display_order=VALUES(display_order)";
                stmt.execute(sql);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to seed city meta", e);
        }
    }
}
