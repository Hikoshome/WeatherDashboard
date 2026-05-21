package com.itheima.flinkpro.task;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.itheima.flinkpro.model.WeatherCityEvent;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.RedisUtil;
import org.apache.flink.api.common.restartstrategy.RestartStrategies;
import org.apache.flink.api.common.state.MapState;
import org.apache.flink.api.common.state.MapStateDescriptor;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.functions.MapFunction;
import org.apache.flink.api.common.serialization.SimpleStringSchema;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.connector.kafka.sink.KafkaRecordSerializationSchema;
import org.apache.flink.connector.kafka.sink.KafkaSink;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.CheckpointingMode;
import org.apache.flink.streaming.api.datastream.SingleOutputStreamOperator;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.environment.CheckpointConfig;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;
import org.apache.flink.streaming.api.windowing.assigners.TumblingProcessingTimeWindows;
import org.apache.flink.streaming.api.windowing.time.Time;
import org.apache.flink.streaming.api.windowing.windows.TimeWindow;
import org.apache.flink.streaming.api.functions.windowing.AllWindowFunction;
import org.apache.flink.util.Collector;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;

public class ProvinceWeatherAggregationJob {
    private static final long CHECKPOINT_INTERVAL_MS = 30_000L;
    private static final long CHECKPOINT_TIMEOUT_MS = 60_000L;
    private static final long PROVINCE_STATE_TIMER_INTERVAL_MS = 60_000L;

    public static void main(String[] args) throws Exception {
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.setParallelism(1);
        configureCheckpoint(env);

        KafkaSource<String> source = KafkaSource.<String>builder()
                .setBootstrapServers(WeatherPlatformConfig.KAFKA_BROKERS)
                .setTopics(WeatherPlatformConfig.TOPIC_REAL_TIME, WeatherPlatformConfig.TOPIC_WARNING)
                .setGroupId("weather-province-aggregation")
                .setStartingOffsets(OffsetsInitializer.latest())
                .setValueOnlyDeserializer(new SimpleStringSchema())
                .build();

        DataStream<String> sourceStream = env.fromSource(
                source,
                WatermarkStrategy.noWatermarks(),
                "weather-realtime-warning-source")
                .uid("weather-realtime-warning-source");

        DataStream<WeatherCityEvent> parsedStream = sourceStream
                .map(new WeatherEventMapper())
                .name("weather-event-parser")
                .uid("weather-event-parser")
                .filter(event -> event != null)
                .name("weather-event-valid-filter")
                .uid("weather-event-valid-filter");

        DataStream<WeatherCityEvent> eventTimeStream = parsedStream
                .assignTimestampsAndWatermarks(
                        WatermarkStrategy
                                .<WeatherCityEvent>forBoundedOutOfOrderness(Duration.ofSeconds(30))
                                .withTimestampAssigner((event, recordTimestamp) -> normalizeEventTime(event.ts)))
                .name("weather-event-time-watermark")
                .uid("weather-event-time-watermark");

        DataStream<String> cityMetricStream = parsedStream
                .filter(event -> "NOW".equals(event.eventType) && event.temp != null)
                .name("city-metric-now-filter")
                .uid("city-metric-now-filter")
                .map(event -> {
                    JSONObject obj = new JSONObject();
                    obj.put("provinceName", event.provinceName);
                    obj.put("cityId", event.cityId);
                    obj.put("cityName", event.cityName);
                    obj.put("ts", event.ts);
                    obj.put("temp", round(event.temp));
                    obj.put("humidity", round(event.humidity));
                    obj.put("windSpeed", round(event.windSpeed));
                    obj.put("precip", round(event.precip));
                    obj.put("text", event.text);
                    return obj.toJSONString();
                })
                .name("city-metric-json-map")
                .uid("city-metric-json-map");

        DataStream<String> provinceSummaryStream = parsedStream
                .windowAll(TumblingProcessingTimeWindows.of(Time.minutes(1)))
                .apply(new ProvinceSummaryWindowFunction())
                .name("province-summary-processing-time-window")
                .uid("province-summary-processing-time-window");

        DataStream<String> provinceTrendStream = parsedStream
                .windowAll(TumblingProcessingTimeWindows.of(Time.minutes(1)))
                .apply(new ProvinceTrendWindowFunction())
                .name("province-trend-processing-time-window")
                .uid("province-trend-processing-time-window");

        SingleOutputStreamOperator<String> provinceStateStream = eventTimeStream
                .filter(event -> "NOW".equals(event.eventType) && event.temp != null)
                .name("province-state-now-filter")
                .uid("province-state-now-filter")
                .keyBy(event -> WeatherPlatformConfig.PROVINCE_NAME)
                .process(new ProvinceLatestStateFunction())
                .name("province-latest-mapstate")
                .uid("province-latest-mapstate");

        cityMetricStream
                .sinkTo(createKafkaSink(WeatherPlatformConfig.TOPIC_CITY_METRIC))
                .name("kafka-city-metric-sink")
                .uid("kafka-city-metric-sink");
        provinceSummaryStream
                .sinkTo(createKafkaSink(WeatherPlatformConfig.TOPIC_PROVINCE_SUMMARY))
                .name("kafka-province-summary-sink")
                .uid("kafka-province-summary-sink");
        provinceTrendStream
                .sinkTo(createKafkaSink(WeatherPlatformConfig.TOPIC_PROVINCE_TREND))
                .name("kafka-province-trend-sink")
                .uid("kafka-province-trend-sink");
        provinceStateStream
                .sinkTo(createKafkaSink(WeatherPlatformConfig.TOPIC_PROVINCE_STATE))
                .name("kafka-province-state-sink")
                .uid("kafka-province-state-sink");

        cityMetricStream
                .addSink(new RedisWeatherSink(WeatherPlatformConfig.TOPIC_CITY_METRIC))
                .name("redis-city-metric-sink")
                .uid("redis-city-metric-sink");
        provinceSummaryStream
                .addSink(new RedisWeatherSink(WeatherPlatformConfig.TOPIC_PROVINCE_SUMMARY))
                .name("redis-province-summary-sink")
                .uid("redis-province-summary-sink");
        provinceTrendStream
                .addSink(new RedisWeatherSink(WeatherPlatformConfig.TOPIC_PROVINCE_TREND))
                .name("redis-province-trend-sink")
                .uid("redis-province-trend-sink");
        provinceStateStream
                .addSink(new RedisWeatherSink(WeatherPlatformConfig.TOPIC_PROVINCE_STATE))
                .name("redis-province-state-sink")
                .uid("redis-province-state-sink");

        env.execute("province-weather-aggregation-job");
    }

    private static void configureCheckpoint(StreamExecutionEnvironment env) {
        env.enableCheckpointing(CHECKPOINT_INTERVAL_MS, CheckpointingMode.AT_LEAST_ONCE);
        env.setRestartStrategy(RestartStrategies.fixedDelayRestart(3, org.apache.flink.api.common.time.Time.seconds(10)));

        CheckpointConfig checkpointConfig = env.getCheckpointConfig();
        checkpointConfig.setCheckpointTimeout(CHECKPOINT_TIMEOUT_MS);
        checkpointConfig.setMinPauseBetweenCheckpoints(10_000L);
        checkpointConfig.setTolerableCheckpointFailureNumber(3);
        checkpointConfig.setMaxConcurrentCheckpoints(1);
        checkpointConfig.setExternalizedCheckpointCleanup(
                CheckpointConfig.ExternalizedCheckpointCleanup.RETAIN_ON_CANCELLATION);
        checkpointConfig.setCheckpointStorage("file:///D:/Code/Flink-Pro/flink-checkpoints");
    }

    private static KafkaSink<String> createKafkaSink(String topic) {
        return KafkaSink.<String>builder()
                .setBootstrapServers(WeatherPlatformConfig.KAFKA_BROKERS)
                .setRecordSerializer(KafkaRecordSerializationSchema.builder()
                        .setTopic(topic)
                        .setValueSerializationSchema(new SimpleStringSchema())
                        .build())
                .build();
    }

    private static long normalizeEventTime(long ts) {
        long now = System.currentTimeMillis();
        if (ts <= 0) {
            return now;
        }
        if (ts < 1_000_000_000_000L) {
            return ts * 1000L;
        }
        return ts;
    }

    private static Double safeDouble(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(value);
        } catch (Exception e) {
            return null;
        }
    }

    private static double round(Double value) {
        if (value == null) {
            return 0d;
        }
        return BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    private static int uniqueWarningCityCount(List<WeatherCityEvent> warningEvents) {
        Set<String> cityIds = new HashSet<>();
        for (WeatherCityEvent event : warningEvents) {
            if (event.cityId != null && !event.cityId.isBlank()) {
                cityIds.add(event.cityId);
            }
        }
        return cityIds.size();
    }

    private static JSONObject buildCityState(WeatherCityEvent event) {
        JSONObject obj = new JSONObject();
        obj.put("provinceName", event.provinceName);
        obj.put("cityId", event.cityId);
        obj.put("cityName", event.cityName);
        obj.put("ts", event.ts);
        obj.put("temp", round(event.temp));
        obj.put("humidity", round(event.humidity));
        obj.put("windSpeed", round(event.windSpeed));
        obj.put("precip", round(event.precip));
        obj.put("text", event.text);
        return obj;
    }

    private static class ProvinceLatestStateFunction extends KeyedProcessFunction<String, WeatherCityEvent, String> {
        private transient MapState<String, String> latestCityState;

        @Override
        public void open(Configuration parameters) {
            MapStateDescriptor<String, String> descriptor = new MapStateDescriptor<>(
                    "latest-city-weather-state",
                    String.class,
                    String.class);
            latestCityState = getRuntimeContext().getMapState(descriptor);
        }

        @Override
        public void processElement(WeatherCityEvent event, Context ctx, Collector<String> out) throws Exception {
            if (event.cityId == null || event.cityId.isBlank()) {
                return;
            }
            latestCityState.put(event.cityId, buildCityState(event).toJSONString());

            long now = ctx.timerService().currentProcessingTime();
            long nextMinute = now - now % PROVINCE_STATE_TIMER_INTERVAL_MS + PROVINCE_STATE_TIMER_INTERVAL_MS;
            ctx.timerService().registerProcessingTimeTimer(nextMinute);
        }

        @Override
        public void onTimer(long timestamp, OnTimerContext ctx, Collector<String> out) throws Exception {
            JSONArray cityStates = new JSONArray();
            for (String raw : latestCityState.values()) {
                JSONObject obj = JSON.parseObject(raw);
                if (obj != null) {
                    cityStates.add(obj);
                }
            }
            if (cityStates.isEmpty()) {
                return;
            }

            JSONObject snapshot = new JSONObject();
            snapshot.put("provinceName", WeatherPlatformConfig.PROVINCE_NAME);
            snapshot.put("pointTime", timestamp);
            snapshot.put("cityCount", cityStates.size());
            snapshot.put("cityStates", cityStates);
            snapshot.put("topTempCities", buildTopFromStates(cityStates, "temp", true, 5));
            snapshot.put("lowTempCities", buildTopFromStates(cityStates, "temp", false, 5));
            snapshot.put("topWindCities", buildTopFromStates(cityStates, "windSpeed", true, 5));
            snapshot.put("topPrecipCities", buildTopFromStates(cityStates, "precip", true, 5));
            out.collect(snapshot.toJSONString());
            ctx.timerService().registerProcessingTimeTimer(timestamp + PROVINCE_STATE_TIMER_INTERVAL_MS);
        }

        private JSONArray buildTopFromStates(JSONArray cityStates, String fieldName, boolean desc, int limit) {
            List<JSONObject> rows = new ArrayList<>();
            for (int i = 0; i < cityStates.size(); i++) {
                JSONObject obj = cityStates.getJSONObject(i);
                if (obj != null && obj.get(fieldName) != null) {
                    rows.add(obj);
                }
            }

            rows.sort((a, b) -> {
                double left = a.getDoubleValue(fieldName);
                double right = b.getDoubleValue(fieldName);
                return desc ? Double.compare(right, left) : Double.compare(left, right);
            });

            JSONArray result = new JSONArray();
            int max = Math.min(limit, rows.size());
            for (int i = 0; i < max; i++) {
                JSONObject row = rows.get(i);
                JSONObject item = new JSONObject();
                item.put("rankNum", i + 1);
                item.put("cityId", row.getString("cityId"));
                item.put("cityName", row.getString("cityName"));
                item.put(fieldName, row.getDoubleValue(fieldName));
                item.put("ts", row.getLongValue("ts"));
                result.add(item);
            }
            return result;
        }
    }

    private static class WeatherEventMapper implements MapFunction<String, WeatherCityEvent> {
        @Override
        public WeatherCityEvent map(String value) {
            try {
                JSONObject envelope = JSON.parseObject(value);
                String dataType = envelope.getString("dataType");
                String cityId = envelope.getString("cityId");
                String cityName = envelope.getString("cityName");
                String provinceName = envelope.getString("provinceName");
                long ts = envelope.getLongValue("ts");
                JSONObject payload = envelope.getJSONObject("payload");

                if ("NOW".equalsIgnoreCase(dataType) && payload != null) {
                    WeatherCityEvent event = new WeatherCityEvent();
                    event.eventType = "NOW";
                    event.cityId = cityId;
                    event.cityName = cityName;
                    event.provinceName = provinceName;
                    event.ts = ts;
                    event.temp = safeDouble(payload.getString("temp"));
                    event.humidity = safeDouble(payload.getString("humidity"));
                    event.windSpeed = safeDouble(payload.getString("windSpeed"));
                    event.precip = safeDouble(payload.getString("precip"));
                    event.text = payload.getString("text");
                    event.rawPayload = payload.toJSONString();
                    return event;
                }

                if ("WARNING".equalsIgnoreCase(dataType) && payload != null) {
                    WeatherCityEvent event = new WeatherCityEvent();
                    event.eventType = "WARNING";
                    event.cityId = cityId;
                    event.cityName = cityName;
                    event.provinceName = provinceName;
                    event.ts = ts;

                    JSONObject warningObj = null;
                    JSONArray warningArray = payload.getJSONArray("warning");
                    if (warningArray == null || warningArray.isEmpty()) {
                        warningArray = payload.getJSONArray("warnings");
                    }
                    if (warningArray == null || warningArray.isEmpty()) {
                        warningArray = payload.getJSONArray("list");
                    }
                    if (warningArray != null && !warningArray.isEmpty()) {
                        warningObj = warningArray.getJSONObject(0);
                    }

                    if (warningObj != null) {
                        event.warningCode = warningObj.getString("code") != null
                                ? warningObj.getString("code")
                                : warningObj.getString("id");
                        event.warningTitle = warningObj.getString("title") != null
                                ? warningObj.getString("title")
                                : warningObj.getString("name");
                        event.warningLevel = warningObj.getString("level") != null
                                ? warningObj.getString("level")
                                : (warningObj.getString("severity") != null
                                ? warningObj.getString("severity")
                                : warningObj.getString("severityName"));
                    } else {
                        String payloadCode = payload.getString("code");
                        String payloadTitle = payload.getString("title");
                        String payloadLevel = payload.getString("severity") != null
                                ? payload.getString("severity")
                                : payload.getString("severityName");

                        // code=200 or empty title/level usually means "no active warning", skip aggregation.
                        boolean noRealWarning = (payloadCode == null || payloadCode.isBlank() || "200".equals(payloadCode))
                                && (payloadTitle == null || payloadTitle.isBlank())
                                && (payloadLevel == null || payloadLevel.isBlank());
                        if (noRealWarning) {
                            return null;
                        }

                        event.warningCode = payloadCode;
                        event.warningTitle = payloadTitle;
                        event.warningLevel = payloadLevel;
                    }

                    boolean invalidWarning = (event.warningTitle == null || event.warningTitle.isBlank())
                            && (event.warningLevel == null || event.warningLevel.isBlank())
                            && (event.warningCode == null || event.warningCode.isBlank() || "200".equals(event.warningCode));
                    if (invalidWarning) {
                        return null;
                    }
                    event.rawPayload = payload.toJSONString();
                    return event;
                }
            } catch (Exception ignored) {
            }
            return null;
        }
    }

    private static class ProvinceSummaryWindowFunction implements AllWindowFunction<WeatherCityEvent, String, TimeWindow> {
        @Override
        public void apply(TimeWindow window, Iterable<WeatherCityEvent> values, Collector<String> out) {
            List<WeatherCityEvent> realtimeEvents = new ArrayList<>();
            List<WeatherCityEvent> warningEvents = new ArrayList<>();

            for (WeatherCityEvent event : values) {
                if (event == null) {
                    continue;
                }
                if ("NOW".equals(event.eventType) && event.temp != null) {
                    realtimeEvents.add(event);
                } else if ("WARNING".equals(event.eventType)) {
                    warningEvents.add(event);
                }
            }

            if (realtimeEvents.isEmpty() && warningEvents.isEmpty()) {
                return;
            }

            JSONObject summary = new JSONObject();
            summary.put("provinceName", WeatherPlatformConfig.PROVINCE_NAME);
            summary.put("windowStart", window.getStart());
            summary.put("windowEnd", window.getEnd());
            summary.put("activeCityCount", realtimeEvents.size());
            summary.put("warningCityCount", uniqueWarningCityCount(warningEvents));

            if (!realtimeEvents.isEmpty()) {
                double avgTemp = realtimeEvents.stream().mapToDouble(e -> e.temp).average().orElse(0d);
                double avgHumidity = realtimeEvents.stream().mapToDouble(e -> e.humidity == null ? 0d : e.humidity).average().orElse(0d);
                double avgWindSpeed = realtimeEvents.stream().mapToDouble(e -> e.windSpeed == null ? 0d : e.windSpeed).average().orElse(0d);
                double totalPrecip = realtimeEvents.stream().mapToDouble(e -> e.precip == null ? 0d : e.precip).sum();

                WeatherCityEvent maxTempCity = realtimeEvents.stream()
                        .max(Comparator.comparingDouble(e -> e.temp))
                        .orElse(null);
                WeatherCityEvent minTempCity = realtimeEvents.stream()
                        .min(Comparator.comparingDouble(e -> e.temp))
                        .orElse(null);

                summary.put("avgTemp", round(avgTemp));
                summary.put("avgHumidity", round(avgHumidity));
                summary.put("avgWindSpeed", round(avgWindSpeed));
                summary.put("totalPrecip", round(totalPrecip));
                if (maxTempCity != null) {
                    summary.put("maxTemp", round(maxTempCity.temp));
                    summary.put("maxTempCity", maxTempCity.cityName);
                }
                if (minTempCity != null) {
                    summary.put("minTemp", round(minTempCity.temp));
                    summary.put("minTempCity", minTempCity.cityName);
                }

                summary.put("topTempCities", buildTopList(realtimeEvents, Comparator.comparingDouble(e -> e.temp), true));
                summary.put("topHumidityCities", buildTopList(realtimeEvents, e -> e.humidity, "humidity"));
                summary.put("topWindCities", buildTopList(realtimeEvents, Comparator.comparingDouble(e -> e.windSpeed == null ? 0d : e.windSpeed), true));
                summary.put("topPrecipCities", buildTopList(realtimeEvents, e -> e.precip, "precip"));
                summary.put("weatherDistribution", buildDistribution(realtimeEvents, e -> e.text, "text", "weatherDistribution"));
                summary.put("warningLevelDistribution", buildWarningDistribution(warningEvents, true));
                summary.put("warningCodeDistribution", buildWarningDistribution(warningEvents, false));
                summary.put("cityMetrics", buildCityMetrics(realtimeEvents));
            }

            if (!warningEvents.isEmpty()) {
                summary.put("warnings", buildWarningList(warningEvents));
            }

            out.collect(summary.toJSONString());
        }

        private JSONObject buildTrendPoint(TimeWindow window, List<WeatherCityEvent> realtimeEvents, List<WeatherCityEvent> warningEvents) {
            JSONObject trend = new JSONObject();
            trend.put("provinceName", WeatherPlatformConfig.PROVINCE_NAME);
            trend.put("windowStart", window.getStart());
            trend.put("windowEnd", window.getEnd());
            trend.put("pointTime", window.getEnd());
            trend.put("activeCityCount", realtimeEvents.size());
            trend.put("warningCityCount", uniqueWarningCityCount(warningEvents));

            if (!realtimeEvents.isEmpty()) {
                double avgTemp = realtimeEvents.stream().mapToDouble(e -> e.temp).average().orElse(0d);
                double avgHumidity = realtimeEvents.stream().mapToDouble(e -> e.humidity == null ? 0d : e.humidity).average().orElse(0d);
                double avgWindSpeed = realtimeEvents.stream().mapToDouble(e -> e.windSpeed == null ? 0d : e.windSpeed).average().orElse(0d);
                double totalPrecip = realtimeEvents.stream().mapToDouble(e -> e.precip == null ? 0d : e.precip).sum();
                trend.put("avgTemp", round(avgTemp));
                trend.put("avgHumidity", round(avgHumidity));
                trend.put("avgWindSpeed", round(avgWindSpeed));
                trend.put("totalPrecip", round(totalPrecip));
            }

            return trend;
        }

        private JSONArray buildWarningList(List<WeatherCityEvent> warningEvents) {
            JSONArray array = new JSONArray();
            for (WeatherCityEvent event : warningEvents) {
                JSONObject obj = new JSONObject();
                obj.put("cityId", event.cityId);
                obj.put("cityName", event.cityName);
                obj.put("warningCode", event.warningCode);
                obj.put("warningTitle", event.warningTitle);
                obj.put("warningLevel", event.warningLevel);
                array.add(obj);
            }
            return array;
        }

        private JSONArray buildWarningDistribution(List<WeatherCityEvent> warningEvents, boolean byLevel) {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (WeatherCityEvent event : warningEvents) {
                String key = byLevel ? event.warningLevel : event.warningCode;
                if (key == null || key.isBlank()) {
                    key = "UNKNOWN";
                }
                counts.put(key, counts.getOrDefault(key, 0) + 1);
            }
            return mapToCountArray(counts, byLevel ? "warningLevel" : "warningCode", byLevel ? "warningLevelDistribution" : "warningCodeDistribution");
        }

        private JSONArray buildDistribution(List<WeatherCityEvent> events,
                                            java.util.function.Function<WeatherCityEvent, String> selector,
                                            String fieldName,
                                            String metricName) {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (WeatherCityEvent event : events) {
                String key = selector.apply(event);
                if (key == null || key.isBlank()) {
                    key = "UNKNOWN";
                }
                counts.put(key, counts.getOrDefault(key, 0) + 1);
            }
            return mapToCountArray(counts, fieldName, metricName);
        }

        private JSONArray mapToCountArray(Map<String, Integer> counts, String fieldName, String metricName) {
            List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
            entries.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

            JSONArray array = new JSONArray();
            for (Map.Entry<String, Integer> entry : entries) {
                JSONObject obj = new JSONObject();
                obj.put(fieldName, entry.getKey());
                obj.put("count", entry.getValue());
                obj.put("metricName", metricName);
                array.add(obj);
            }
            return array;
        }

        private JSONArray buildCityMetrics(List<WeatherCityEvent> realtimeEvents) {
            JSONArray array = new JSONArray();
            for (WeatherCityEvent event : realtimeEvents) {
                JSONObject obj = new JSONObject();
                obj.put("cityId", event.cityId);
                obj.put("cityName", event.cityName);
                obj.put("temp", round(event.temp));
                obj.put("humidity", round(event.humidity));
                obj.put("windSpeed", round(event.windSpeed));
                obj.put("precip", round(event.precip));
                obj.put("text", event.text);
                array.add(obj);
            }
            return array;
        }

        private JSONArray buildTopList(List<WeatherCityEvent> events, Comparator<WeatherCityEvent> comparator, boolean desc) {
            List<WeatherCityEvent> sorted = new ArrayList<>(events);
            if (desc) {
                sorted.sort(comparator.reversed());
            } else {
                sorted.sort(comparator);
            }

            JSONArray array = new JSONArray();
            int limit = Math.min(5, sorted.size());
            for (int i = 0; i < limit; i++) {
                WeatherCityEvent event = sorted.get(i);
                JSONObject obj = new JSONObject();
                obj.put("rankNum", i + 1);
                obj.put("cityId", event.cityId);
                obj.put("cityName", event.cityName);
                obj.put("temp", round(event.temp));
                obj.put("humidity", round(event.humidity));
                obj.put("windSpeed", round(event.windSpeed));
                array.add(obj);
            }
            return array;
        }

        private JSONArray buildTopList(List<WeatherCityEvent> events, java.util.function.Function<WeatherCityEvent, Double> metricGetter, String metricName) {
            List<WeatherCityEvent> sorted = new ArrayList<>(events);
            sorted.sort(Comparator.comparingDouble((WeatherCityEvent e) -> safeValue(metricGetter.apply(e))).reversed());

            JSONArray array = new JSONArray();
            int limit = Math.min(5, sorted.size());
            for (int i = 0; i < limit; i++) {
                WeatherCityEvent event = sorted.get(i);
                JSONObject obj = new JSONObject();
                obj.put("rankNum", i + 1);
                obj.put("cityId", event.cityId);
                obj.put("cityName", event.cityName);
                obj.put(metricName, round(metricGetter.apply(event)));
                obj.put("humidity", round(event.humidity));
                obj.put("windSpeed", round(event.windSpeed));
                obj.put("temp", round(event.temp));
                obj.put("precip", round(event.precip));
                array.add(obj);
            }
            return array;
        }

        private double safeValue(Double value) {
            return value == null ? 0d : value;
        }

    }

    private static class ProvinceTrendWindowFunction implements AllWindowFunction<WeatherCityEvent, String, TimeWindow> {
        @Override
        public void apply(TimeWindow window, Iterable<WeatherCityEvent> values, Collector<String> out) {
            List<WeatherCityEvent> realtimeEvents = new ArrayList<>();
            List<WeatherCityEvent> warningEvents = new ArrayList<>();

            for (WeatherCityEvent event : values) {
                if (event == null) {
                    continue;
                }
                if ("NOW".equals(event.eventType) && event.temp != null) {
                    realtimeEvents.add(event);
                } else if ("WARNING".equals(event.eventType)) {
                    warningEvents.add(event);
                }
            }

            if (realtimeEvents.isEmpty() && warningEvents.isEmpty()) {
                return;
            }

            JSONObject trend = new JSONObject();
            trend.put("provinceName", WeatherPlatformConfig.PROVINCE_NAME);
            trend.put("windowStart", window.getStart());
            trend.put("windowEnd", window.getEnd());
            trend.put("pointTime", window.getEnd());
            trend.put("activeCityCount", realtimeEvents.size());
            trend.put("warningCityCount", uniqueWarningCityCount(warningEvents));

            if (!realtimeEvents.isEmpty()) {
                double avgTemp = realtimeEvents.stream().mapToDouble(e -> e.temp).average().orElse(0d);
                double avgHumidity = realtimeEvents.stream().mapToDouble(e -> e.humidity == null ? 0d : e.humidity).average().orElse(0d);
                double avgWindSpeed = realtimeEvents.stream().mapToDouble(e -> e.windSpeed == null ? 0d : e.windSpeed).average().orElse(0d);
                double totalPrecip = realtimeEvents.stream().mapToDouble(e -> e.precip == null ? 0d : e.precip).sum();
                trend.put("avgTemp", round(avgTemp));
                trend.put("avgHumidity", round(avgHumidity));
                trend.put("avgWindSpeed", round(avgWindSpeed));
                trend.put("totalPrecip", round(totalPrecip));
            }

            out.collect(trend.toJSONString());
        }
    }

    private static class RedisWeatherSink extends RichSinkFunction<String> {
        private final String topic;

        private RedisWeatherSink(String topic) {
            this.topic = topic;
        }

        @Override
        public void invoke(String value, Context context) {
            String redisKey = resolveRedisKey(topic, value);
            if (redisKey == null) {
                return;
            }
            if (WeatherPlatformConfig.TOPIC_PROVINCE_TREND.equals(topic)) {
                RedisUtil.lpushTrim(redisKey, value, 360);
            } else {
                RedisUtil.set(redisKey, value);
            }
        }

        private String resolveRedisKey(String topic, String value) {
            if (WeatherPlatformConfig.TOPIC_PROVINCE_SUMMARY.equals(topic)) {
                return WeatherPlatformConfig.REDIS_KEY_PROVINCE_SUMMARY;
            }
            if (WeatherPlatformConfig.TOPIC_CITY_METRIC.equals(topic)) {
                String cityId = resolveCityId(value);
                return cityId == null ? null : "weather:agg:city:" + cityId;
            }
            if (WeatherPlatformConfig.TOPIC_PROVINCE_TREND.equals(topic)) {
                return WeatherPlatformConfig.REDIS_KEY_PROVINCE_TREND;
            }
            if (WeatherPlatformConfig.TOPIC_PROVINCE_STATE.equals(topic)) {
                return WeatherPlatformConfig.REDIS_KEY_PROVINCE_STATE;
            }
            return null;
        }

        private String resolveCityId(String value) {
            try {
                JSONObject obj = JSON.parseObject(value);
                String cityId = obj.getString("cityId");
                return cityId == null || cityId.isBlank() ? null : cityId;
            } catch (Exception e) {
                return null;
            }
        }
    }
}
