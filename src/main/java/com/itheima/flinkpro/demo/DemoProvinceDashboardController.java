package com.itheima.flinkpro.demo;

import com.itheima.flinkpro.model.ProvinceCityMetric;
import com.itheima.flinkpro.model.ProvinceDashboardResponse;
import com.itheima.flinkpro.model.ProvinceSummarySnapshot;
import com.itheima.flinkpro.model.ProvinceTrendPoint;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@ConditionalOnProperty(name = "weather.demo.enabled", havingValue = "true")
@RequestMapping("/api/test/weather/province")
public class DemoProvinceDashboardController {
    private final DemoProvinceDashboardService service = new DemoProvinceDashboardService();

    @GetMapping("/dashboard")
    public ProvinceDashboardResponse dashboard(
            @RequestParam(value = "trendLimit", required = false, defaultValue = "24") int trendLimit) {
        return service.buildDashboard(trendLimit);
    }

    @GetMapping("/summary")
    public ProvinceSummarySnapshot summary(
            @RequestParam(value = "trendLimit", required = false, defaultValue = "24") int trendLimit) {
        return service.buildDashboard(trendLimit).summary;
    }

    @GetMapping("/trends/1m")
    public List<ProvinceTrendPoint> trend1m(
            @RequestParam(value = "limit", required = false, defaultValue = "24") int limit) {
        return service.buildDashboard(limit).trend1m;
    }

    @GetMapping("/cities/metrics")
    public List<ProvinceCityMetric> cityMetrics(
            @RequestParam(value = "trendLimit", required = false, defaultValue = "24") int trendLimit) {
        return service.buildDashboard(trendLimit).cityMetrics;
    }
}
