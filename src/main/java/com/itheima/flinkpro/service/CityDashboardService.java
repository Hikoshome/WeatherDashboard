package com.itheima.flinkpro.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.itheima.flinkpro.model.CityDashboardResponse;
import com.itheima.flinkpro.model.CityIndexItem;
import com.itheima.flinkpro.model.CityWarningItem;
import com.itheima.flinkpro.model.WeatherEnvelope;
import com.itheima.flinkpro.model.WeatherForecastDailySnapshot;
import com.itheima.flinkpro.model.WeatherHistoryDailySnapshot;
import com.itheima.flinkpro.model.WeatherHistoryHourlySnapshot;
import com.itheima.flinkpro.model.WeatherNowSnapshot;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.repository.CityDashboardRepository;
import com.itheima.flinkpro.util.HttpUtil;
import com.itheima.flinkpro.util.RedisUtil;
import com.itheima.flinkpro.util.WeatherJsonMapper;

import java.util.ArrayList;
import java.util.List;

public class CityDashboardService {
    private final CityDashboardRepository repository = new CityDashboardRepository();

    public CityDashboardResponse buildDashboard(String cityId) {
        CityDashboardRepository.CityMeta meta = repository.findCityMeta(cityId);
        String resolvedCityName = meta == null ? null : meta.cityName;
        String resolvedProvinceName = meta == null ? WeatherPlatformConfig.PROVINCE_NAME : meta.provinceName;

        CityDashboardResponse response = new CityDashboardResponse();
        response.cityId = cityId;
        response.cityName = resolvedCityName;
        response.provinceName = resolvedProvinceName;
        response.currentWeather = loadCurrentWeather(cityId, resolvedCityName, resolvedProvinceName);
        response.indices = loadIndices(cityId);
        response.warnings = loadWarnings(cityId);
        response.hourlyTrend = repository.listHourlyTrend(cityId, 24);
        response.forecastTrend = repository.listDailyForecast(cityId, "7d", 7);
        return response;
    }

    public WeatherEnvelope<WeatherNowSnapshot> loadCurrentWeather(String cityId, String cityName, String provinceName) {
        String raw = repository.getRedisValue(WeatherPlatformConfig.REDIS_KEY_REAL_PREFIX + cityId);
        if (raw != null && !raw.isBlank()) {
            WeatherEnvelope<WeatherNowSnapshot> parsed = parseNowEnvelope(raw);
            if (parsed != null) {
                return parsed;
            }
        }
        WeatherEnvelope<WeatherNowSnapshot> fallback = new WeatherEnvelope<>();
        fallback.cityId = cityId;
        fallback.cityName = cityName;
        fallback.provinceName = provinceName;
        fallback.dataType = "NOW";
        return fallback;
    }

    public List<CityIndexItem> loadIndices(String cityId) {
        String raw = repository.getRedisValue(WeatherPlatformConfig.REDIS_KEY_INDEX_PREFIX + cityId);
        if (raw == null || raw.isBlank()) {
            return new ArrayList<>();
        }
        JSONObject envelope = JSON.parseObject(raw);
        JSONObject payload = envelope.getJSONObject("payload");
        if (payload == null) {
            return new ArrayList<>();
        }

        JSONArray array = payload.getJSONArray("daily");
        if (array == null || array.isEmpty()) {
            array = payload.getJSONArray("list");
        }
        if (array == null || array.isEmpty()) {
            array = payload.getJSONArray("indices");
        }
        if (array == null || array.isEmpty()) {
            return new ArrayList<>();
        }

        List<CityIndexItem> result = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            JSONObject item = array.getJSONObject(i);
            if (item == null) {
                continue;
            }
            CityIndexItem index = new CityIndexItem();
            index.name = firstNonBlank(item, "name", "title", "type");
            index.category = firstNonBlank(item, "category", "level", "rank");
            index.text = firstNonBlank(item, "text", "desc", "content");
            index.level = firstNonBlank(item, "level", "grade");
            index.type = firstNonBlank(item, "type", "name");
            index.date = firstNonBlank(item, "date", "fxTime", "obsTime");
            result.add(index);
        }
        return result;
    }

    public List<CityWarningItem> loadWarnings(String cityId) {
        CityDashboardRepository.CityMeta meta = repository.findCityMeta(cityId);
        String expectedCityName = meta == null
                ? WeatherPlatformConfig.CITY_MAP.getOrDefault(cityId, null)
                : meta.cityName;

        String ownRaw = repository.getRedisValue(WeatherPlatformConfig.REDIS_KEY_WARNING_PREFIX + cityId);
        List<CityWarningItem> ownWarnings = parseWarningsFromRaw(ownRaw);
        List<CityWarningItem> ownMatched = filterWarningsByCity(ownWarnings, expectedCityName);
        if (!ownMatched.isEmpty()) {
            return ownMatched;
        }

        // Fallback: some city warning keys may be shifted. Scan all city warning keys and return
        // items that clearly match the requested city.
        for (String candidateCityId : WeatherPlatformConfig.CITY_MAP.keySet()) {
            if (candidateCityId.equals(cityId)) {
                continue;
            }
            String raw = repository.getRedisValue(WeatherPlatformConfig.REDIS_KEY_WARNING_PREFIX + candidateCityId);
            List<CityWarningItem> matched = filterWarningsByCity(parseWarningsFromRaw(raw), expectedCityName);
            if (!matched.isEmpty()) {
                return matched;
            }
        }
        return new ArrayList<>();
    }

    public List<WeatherHistoryHourlySnapshot> listHourlyTrend(String cityId) {
        return repository.listHourlyTrend(cityId, 24);
    }

    public List<WeatherHistoryHourlySnapshot> listHourlyTrend7d(String cityId) {
        return repository.listHourlyTrendByDays(cityId, 7);
    }

    public List<WeatherHistoryDailySnapshot> listDailyHistory(String cityId) {
        return repository.listDailyHistory(cityId, 7);
    }

    public List<WeatherForecastDailySnapshot> listForecast(String cityId, String days) {
        return repository.listDailyForecast(cityId, days, "3d".equals(days) ? 3 : 7);
    }

    public JSONObject triggerRealtimeRefresh(String cityId) {
        CityDashboardRepository.CityMeta meta = repository.findCityMeta(cityId);
        String cityName = meta == null ? WeatherPlatformConfig.CITY_MAP.getOrDefault(cityId, cityId) : meta.cityName;

        JSONObject result = new JSONObject();
        int successCount = 0;

        String nowJson = HttpUtil.getRealTimeWeather(cityId);
        if (nowJson != null && !nowJson.isBlank()) {
            WeatherEnvelope<WeatherNowSnapshot> nowEnvelope = WeatherJsonMapper.buildNowEnvelope(cityId, cityName, nowJson);
            RedisUtil.set(WeatherPlatformConfig.REDIS_KEY_REAL_PREFIX + cityId, JSON.toJSONString(nowEnvelope));
            successCount++;
        }

        String indicesJson = HttpUtil.getIndicesWeather(cityId);
        if (indicesJson != null && !indicesJson.isBlank()) {
            RedisUtil.set(
                    WeatherPlatformConfig.REDIS_KEY_INDEX_PREFIX + cityId,
                    JSON.toJSONString(buildRawEnvelope(cityId, cityName, "INDICES", indicesJson))
            );
            successCount++;
        }

        String warningJson = HttpUtil.getWarningWeather(cityId);
        if (warningJson != null && !warningJson.isBlank()) {
            RedisUtil.set(
                    WeatherPlatformConfig.REDIS_KEY_WARNING_PREFIX + cityId,
                    JSON.toJSONString(buildRawEnvelope(cityId, cityName, "WARNING", warningJson))
            );
            successCount++;
        }

        result.put("cityId", cityId);
        result.put("cityName", cityName);
        result.put("success", successCount >= 3);
        result.put("successCount", successCount);
        result.put("message", successCount >= 3 ? "刷新成功" : "部分刷新成功");
        result.put("updatedAt", System.currentTimeMillis());
        return result;
    }

    private WeatherEnvelope<WeatherNowSnapshot> parseNowEnvelope(String raw) {
        try {
            JSONObject envelopeObj = JSON.parseObject(raw);
            WeatherEnvelope<WeatherNowSnapshot> envelope = new WeatherEnvelope<>();
            envelope.dataType = envelopeObj.getString("dataType");
            envelope.scopeType = envelopeObj.getString("scopeType");
            envelope.provinceName = envelopeObj.getString("provinceName");
            envelope.cityId = envelopeObj.getString("cityId");
            envelope.cityName = envelopeObj.getString("cityName");
            envelope.queryDate = envelopeObj.getString("queryDate");
            envelope.sourceCode = envelopeObj.getString("sourceCode");
            envelope.sourceFxLink = envelopeObj.getString("sourceFxLink");
            envelope.sourceUpdateTime = envelopeObj.getString("sourceUpdateTime");
            envelope.ts = envelopeObj.getLongValue("ts");
            JSONObject payloadObj = envelopeObj.getJSONObject("payload");
            if (payloadObj != null) {
                WeatherNowSnapshot payload = new WeatherNowSnapshot();
                payload.obsTime = payloadObj.getString("obsTime");
                payload.temp = payloadObj.getString("temp");
                payload.feelsLike = payloadObj.getString("feelsLike");
                payload.icon = payloadObj.getString("icon");
                payload.text = payloadObj.getString("text");
                payload.wind360 = payloadObj.getString("wind360");
                payload.windDir = payloadObj.getString("windDir");
                payload.windScale = payloadObj.getString("windScale");
                payload.windSpeed = payloadObj.getString("windSpeed");
                payload.humidity = payloadObj.getString("humidity");
                payload.precip = payloadObj.getString("precip");
                payload.pressure = payloadObj.getString("pressure");
                payload.vis = payloadObj.getString("vis");
                payload.cloud = payloadObj.getString("cloud");
                payload.dew = payloadObj.getString("dew");
                envelope.payload = payload;
            }
            return envelope;
        } catch (Exception e) {
            return null;
        }
    }

    private String firstNonBlank(JSONObject item, String... keys) {
        for (String key : keys) {
            String value = item.getString(key);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private WeatherEnvelope<JSONObject> buildRawEnvelope(String cityId, String cityName, String dataType, String rawJson) {
        JSONObject payload = JSON.parseObject(rawJson);
        WeatherEnvelope<JSONObject> envelope = new WeatherEnvelope<>();
        envelope.dataType = dataType;
        envelope.scopeType = "CITY";
        envelope.provinceName = WeatherPlatformConfig.PROVINCE_NAME;
        envelope.cityId = cityId;
        envelope.cityName = cityName;
        envelope.sourceCode = payload == null ? null : payload.getString("code");
        envelope.sourceFxLink = payload == null ? null : payload.getString("fxLink");
        envelope.ts = System.currentTimeMillis();
        envelope.payload = payload;
        return envelope;
    }

    private List<CityWarningItem> parseWarningsFromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ArrayList<>();
        }
        JSONObject envelope;
        try {
            envelope = JSON.parseObject(raw);
        } catch (Exception e) {
            return new ArrayList<>();
        }
        JSONObject payload = envelope.getJSONObject("payload");
        if (payload == null) {
            return new ArrayList<>();
        }

        JSONArray array = payload.getJSONArray("warning");
        if (array == null || array.isEmpty()) {
            array = payload.getJSONArray("warnings");
        }
        if (array == null || array.isEmpty()) {
            array = payload.getJSONArray("list");
        }

        List<CityWarningItem> result = new ArrayList<>();
        if (array != null && !array.isEmpty()) {
            for (int i = 0; i < array.size(); i++) {
                JSONObject item = array.getJSONObject(i);
                if (item == null) {
                    continue;
                }
                CityWarningItem warning = buildWarningItem(item);
                if (isMeaningfulWarning(warning)) {
                    result.add(warning);
                }
            }
            return result;
        }

        CityWarningItem single = buildWarningItem(payload);
        if (isMeaningfulWarning(single)) {
            result.add(single);
        }
        return result;
    }

    private CityWarningItem buildWarningItem(JSONObject item) {
        CityWarningItem warning = new CityWarningItem();
        warning.id = firstNonBlank(item, "id", "code");
        warning.title = firstNonBlank(item, "title", "name", "warningTitle");
        warning.type = firstNonBlank(item, "type", "warningType");
        warning.level = firstNonBlank(item, "level", "severity", "severityName");
        warning.severity = firstNonBlank(item, "severity", "severityName");
        warning.status = firstNonBlank(item, "status", "state");
        warning.pubTime = firstNonBlank(item, "pubTime", "issueTime", "time");
        warning.issueTime = firstNonBlank(item, "issueTime", "pubTime");
        warning.text = firstNonBlank(item, "text", "content", "description");
        return warning;
    }

    private boolean isMeaningfulWarning(CityWarningItem warning) {
        if (warning == null) {
            return false;
        }
        boolean hasCore = notBlank(warning.title) || notBlank(warning.level) || notBlank(warning.type);
        if (hasCore) {
            return true;
        }
        if (!notBlank(warning.text)) {
            return false;
        }
        String text = warning.text.trim();
        return !(text.startsWith("{") && text.endsWith("}"));
    }

    private List<CityWarningItem> filterWarningsByCity(List<CityWarningItem> warnings, String expectedCityName) {
        List<CityWarningItem> result = new ArrayList<>();
        for (CityWarningItem warning : warnings) {
            if (!isMeaningfulWarning(warning)) {
                continue;
            }
            if (matchesExpectedCity(warning, expectedCityName)) {
                result.add(warning);
            }
        }
        return result;
    }

    private boolean matchesExpectedCity(CityWarningItem warning, String expectedCityName) {
        String expectedNorm = normalizeCityName(expectedCityName);
        if (!notBlank(expectedNorm)) {
            return true;
        }
        String text = (safe(warning.title) + " " + safe(warning.text)).trim();
        if (text.isBlank()) {
            return true;
        }
        if (text.contains(expectedCityName) || text.contains(expectedNorm)) {
            return true;
        }
        String mentioned = detectMentionedCity(text);
        if (!notBlank(mentioned)) {
            return true;
        }
        return normalizeCityName(mentioned).equals(expectedNorm);
    }

    private String detectMentionedCity(String text) {
        for (String cityName : WeatherPlatformConfig.CITY_MAP.values()) {
            String cityNorm = normalizeCityName(cityName);
            if (!notBlank(cityNorm)) {
                continue;
            }
            if (text.contains(cityName) || text.contains(cityNorm)) {
                return cityName;
            }
        }
        return null;
    }

    private String normalizeCityName(String cityName) {
        if (cityName == null) {
            return "";
        }
        return cityName.trim()
                .replace("市", "")
                .replace("地区", "")
                .replace("自治州", "")
                .replace("自治县", "")
                .replace("盟", "");
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
