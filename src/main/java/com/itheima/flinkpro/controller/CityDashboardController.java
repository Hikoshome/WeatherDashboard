package com.itheima.flinkpro.controller;

import com.itheima.flinkpro.model.CityDashboardResponse;
import com.itheima.flinkpro.model.CityIndexItem;
import com.itheima.flinkpro.model.CityWarningItem;
import com.itheima.flinkpro.model.WeatherEnvelope;
import com.itheima.flinkpro.model.WeatherForecastDailySnapshot;
import com.itheima.flinkpro.model.WeatherHistoryDailySnapshot;
import com.itheima.flinkpro.model.WeatherHistoryHourlySnapshot;
import com.itheima.flinkpro.model.WeatherNowSnapshot;
import com.itheima.flinkpro.service.CityDashboardService;
import com.alibaba.fastjson.JSONObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/weather/cities")
public class CityDashboardController {
    private final CityDashboardService service = new CityDashboardService();

    @GetMapping("/{cityId}/dashboard")
    public CityDashboardResponse dashboard(@PathVariable String cityId) {
        return service.buildDashboard(cityId);
    }

    @GetMapping("/{cityId}/current")
    public WeatherEnvelope<WeatherNowSnapshot> current(@PathVariable String cityId) {
        return service.loadCurrentWeather(cityId, null, null);
    }

    @GetMapping("/{cityId}/indices")
    public List<CityIndexItem> indices(@PathVariable String cityId) {
        return service.loadIndices(cityId);
    }

    @GetMapping("/{cityId}/warnings")
    public List<CityWarningItem> warnings(@PathVariable String cityId) {
        return service.loadWarnings(cityId);
    }

    @GetMapping("/{cityId}/trends/24h")
    public List<WeatherHistoryHourlySnapshot> hourlyTrend(@PathVariable String cityId) {
        return service.listHourlyTrend(cityId);
    }

    @GetMapping("/{cityId}/trends/7d")
    public List<WeatherHistoryHourlySnapshot> hourlyTrend7d(@PathVariable String cityId) {
        return service.listHourlyTrend7d(cityId);
    }

    @GetMapping("/{cityId}/forecast/{days}")
    public List<WeatherForecastDailySnapshot> forecast(@PathVariable String cityId, @PathVariable String days) {
        return service.listForecast(cityId, days);
    }

    @GetMapping("/{cityId}/history/7d")
    public List<WeatherHistoryDailySnapshot> dailyHistory(@PathVariable String cityId) {
        return service.listDailyHistory(cityId);
    }

    @PostMapping("/{cityId}/refresh-now")
    public JSONObject refreshNow(@PathVariable String cityId) {
        return service.triggerRealtimeRefresh(cityId);
    }
}
