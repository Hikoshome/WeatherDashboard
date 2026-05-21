package com.itheima.flinkpro.controller;

import com.itheima.flinkpro.model.ProvinceCityMetric;
import com.itheima.flinkpro.model.ProvinceDashboardResponse;
import com.itheima.flinkpro.model.ProvinceSummarySnapshot;
import com.itheima.flinkpro.model.ProvinceTrendPoint;
import com.itheima.flinkpro.service.ProvinceDashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/weather/province")
public class ProvinceDashboardController {
    private final ProvinceDashboardService service = new ProvinceDashboardService();

    @GetMapping("/dashboard")
    public ProvinceDashboardResponse dashboard(
            @RequestParam(value = "trendLimit", required = false, defaultValue = "60") int trendLimit) {
        return service.buildDashboard(trendLimit);
    }

    @GetMapping("/summary")
    public ProvinceSummarySnapshot summary() {
        return service.loadSummary();
    }

    @GetMapping("/trends/1m")
    public List<ProvinceTrendPoint> trend1m(
            @RequestParam(value = "limit", required = false, defaultValue = "60") int limit) {
        return service.loadTrend(limit);
    }

    @GetMapping("/cities/metrics")
    public List<ProvinceCityMetric> cityMetrics() {
        return service.loadCityMetrics();
    }
}
