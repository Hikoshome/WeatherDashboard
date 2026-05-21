package com.itheima.flinkpro.demo;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itheima.flinkpro.model.WeatherCityEvent;
import com.itheima.flinkpro.platform.WeatherPlatformConfig;
import com.itheima.flinkpro.util.RedisUtil;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.restartstrategy.RestartStrategies;
import org.apache.flink.api.common.serialization.SimpleStringSchema;
import org.apache.flink.connector.kafka.sink.KafkaRecordSerializationSchema;
import org.apache.flink.connector.kafka.sink.KafkaSink;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.streaming.api.CheckpointingMode;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.CheckpointConfig;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;
import org.apache.flink.streaming.api.functions.windowing.AllWindowFunction;
import org.apache.flink.streaming.api.windowing.assigners.TumblingEventTimeWindows;
import org.apache.flink.streaming.api.windowing.time.Time;
import org.apache.flink.streaming.api.windowing.windows.TimeWindow;
import org.apache.flink.util.Collector;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ProvinceWeatherEventTimeDemoJob {
    public static void main(String[] args) throws Exception {
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.setParallelism(1);
        env.getConfig().disableClosureCleaner();
        configureCheckpoint(env);

        KafkaSource<String> source = KafkaSource.<String>builder()
                .setBootstrapServers(WeatherPlatformConfig.KAFKA_BROKERS)
                .setTopics(WeatherPlatformConfig.TOPIC_TEST_INPUT)
                .setGroupId("weather-test-event-time-demo")
                .setStartingOffsets(OffsetsInitializer.latest())
                .setValueOnlyDeserializer(new SimpleStringSchema())
                .build();

        DataStream<WeatherCityEvent> parsedStream = env.fromSource(
                        source,
                        WatermarkStrategy.noWatermarks(),
                        "weather-test-source")
                .uid("weather-test-source")
                .map(value -> JSON.parseObject(value, WeatherCityEvent.class))
                .name("weather-test-json-parser")
                .uid("weather-test-json-parser")
                .filter(event -> event != null && "NOW".equals(event.eventType) && event.temp != null)
                .name("weather-test-event-filter")
                .uid("weather-test-event-filter");

        DataStream<WeatherCityEvent> eventTimeStream = parsedStream
                .assignTimestampsAndWatermarks(
                        WatermarkStrategy
                                .<WeatherCityEvent>forBoundedOutOfOrderness(Duration.ofMillis(WeatherTestConfig.WATERMARK_OUT_OF_ORDER_MS))
                                .withTimestampAssigner((event, recordTimestamp) -> event.ts))
                .name("weather-test-watermark")
                .uid("weather-test-watermark");

        DataStream<String> cityMetricStream = eventTimeStream
                .map(ProvinceWeatherEventTimeDemoJob::toCityMetricJson)
                .name("weather-test-city-metric-map")
                .uid("weather-test-city-metric-map");

        DataStream<String> provinceSummaryStream = eventTimeStream
                .windowAll(TumblingEventTimeWindows.of(Time.minutes(WeatherTestConfig.SUMMARY_WINDOW_MINUTES)))
                .apply(new DemoProvinceSummaryWindowFunction())
                .name("weather-test-province-summary-window")
                .uid("weather-test-province-summary-window");

        DataStream<String> provinceTrendStream = eventTimeStream
                .windowAll(TumblingEventTimeWindows.of(Time.seconds(WeatherTestConfig.TREND_WINDOW_SECONDS)))
                .apply(new DemoProvinceTrendWindowFunction())
                .name("weather-test-province-trend-window")
                .uid("weather-test-province-trend-window");

        cityMetricStream
                .sinkTo(createKafkaSink(WeatherPlatformConfig.TOPIC_TEST_CITY_METRIC))
                .name("weather-test-kafka-city-metric-sink")
                .uid("weather-test-kafka-city-metric-sink");
        provinceSummaryStream
                .sinkTo(createKafkaSink(WeatherPlatformConfig.TOPIC_TEST_PROVINCE_SUMMARY))
                .name("weather-test-kafka-summary-sink")
                .uid("weather-test-kafka-summary-sink");
        provinceTrendStream
                .sinkTo(createKafkaSink(WeatherPlatformConfig.TOPIC_TEST_PROVINCE_TREND))
                .name("weather-test-kafka-trend-sink")
                .uid("weather-test-kafka-trend-sink");

        cityMetricStream
                .addSink(new DemoRedisSink(WeatherPlatformConfig.TOPIC_TEST_CITY_METRIC))
                .name("weather-test-redis-city-metric-sink")
                .uid("weather-test-redis-city-metric-sink");
        provinceSummaryStream
                .addSink(new DemoRedisSink(WeatherPlatformConfig.TOPIC_TEST_PROVINCE_SUMMARY))
                .name("weather-test-redis-summary-sink")
                .uid("weather-test-redis-summary-sink");
        provinceTrendStream
                .addSink(new DemoRedisSink(WeatherPlatformConfig.TOPIC_TEST_PROVINCE_TREND))
                .name("weather-test-redis-trend-sink")
                .uid("weather-test-redis-trend-sink");

        env.execute("province-weather-event-time-demo-job");
    }

    private static void configureCheckpoint(StreamExecutionEnvironment env) {
        env.enableCheckpointing(WeatherTestConfig.CHECKPOINT_INTERVAL_MS, CheckpointingMode.AT_LEAST_ONCE);
        env.setRestartStrategy(RestartStrategies.fixedDelayRestart(3, org.apache.flink.api.common.time.Time.seconds(10)));

        CheckpointConfig checkpointConfig = env.getCheckpointConfig();
        checkpointConfig.setCheckpointTimeout(WeatherTestConfig.CHECKPOINT_TIMEOUT_MS);
        checkpointConfig.setMinPauseBetweenCheckpoints(10_000L);
        checkpointConfig.setTolerableCheckpointFailureNumber(3);
        checkpointConfig.setMaxConcurrentCheckpoints(1);
        checkpointConfig.setExternalizedCheckpointCleanup(
                CheckpointConfig.ExternalizedCheckpointCleanup.RETAIN_ON_CANCELLATION);
        checkpointConfig.setCheckpointStorage("file:///D:/Code/Flink-Pro/flink-checkpoints/weather-test-demo");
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

    private static String toCityMetricJson(WeatherCityEvent event) {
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
    }

    private static double round(Double value) {
        if (value == null) {
            return 0d;
        }
        return BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    private static class DemoProvinceSummaryWindowFunction implements AllWindowFunction<WeatherCityEvent, String, TimeWindow> {
        @Override
        public void apply(TimeWindow window, Iterable<WeatherCityEvent> values, Collector<String> out) {
            List<WeatherCityEvent> events = new ArrayList<>();
            for (WeatherCityEvent event : values) {
                if (event != null && event.temp != null) {
                    events.add(event);
                }
            }
            if (events.isEmpty()) {
                return;
            }

            JSONObject summary = new JSONObject();
            summary.put("provinceName", WeatherPlatformConfig.PROVINCE_NAME + " Test");
            summary.put("windowStart", window.getStart());
            summary.put("windowEnd", window.getEnd());
            summary.put("activeCityCount", events.size());

            double avgTemp = events.stream().mapToDouble(e -> e.temp).average().orElse(0d);
            double avgHumidity = events.stream().mapToDouble(e -> e.humidity == null ? 0d : e.humidity).average().orElse(0d);
            double avgWindSpeed = events.stream().mapToDouble(e -> e.windSpeed == null ? 0d : e.windSpeed).average().orElse(0d);
            double totalPrecip = events.stream().mapToDouble(e -> e.precip == null ? 0d : e.precip).sum();
            WeatherCityEvent maxTempCity = events.stream().max(Comparator.comparingDouble(e -> e.temp)).orElse(null);
            WeatherCityEvent minTempCity = events.stream().min(Comparator.comparingDouble(e -> e.temp)).orElse(null);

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
            out.collect(summary.toJSONString());
        }
    }

    private static class DemoProvinceTrendWindowFunction implements AllWindowFunction<WeatherCityEvent, String, TimeWindow> {
        @Override
        public void apply(TimeWindow window, Iterable<WeatherCityEvent> values, Collector<String> out) {
            List<WeatherCityEvent> events = new ArrayList<>();
            for (WeatherCityEvent event : values) {
                if (event != null && event.temp != null) {
                    events.add(event);
                }
            }
            if (events.isEmpty()) {
                return;
            }

            JSONObject trend = new JSONObject();
            trend.put("provinceName", WeatherPlatformConfig.PROVINCE_NAME + " Test");
            trend.put("windowStart", window.getStart());
            trend.put("windowEnd", window.getEnd());
            trend.put("pointTime", window.getEnd());
            trend.put("activeCityCount", events.size());
            trend.put("avgTemp", round(events.stream().mapToDouble(e -> e.temp).average().orElse(0d)));
            trend.put("avgHumidity", round(events.stream().mapToDouble(e -> e.humidity == null ? 0d : e.humidity).average().orElse(0d)));
            trend.put("avgWindSpeed", round(events.stream().mapToDouble(e -> e.windSpeed == null ? 0d : e.windSpeed).average().orElse(0d)));
            trend.put("totalPrecip", round(events.stream().mapToDouble(e -> e.precip == null ? 0d : e.precip).sum()));
            out.collect(trend.toJSONString());
        }
    }

    private static class DemoRedisSink extends RichSinkFunction<String> {
        private final String topic;

        private DemoRedisSink(String topic) {
            this.topic = topic;
        }

        @Override
        public void invoke(String value, Context context) {
            String redisKey = resolveRedisKey(topic, value);
            if (redisKey == null) {
                return;
            }
            if (WeatherPlatformConfig.TOPIC_TEST_PROVINCE_TREND.equals(topic)) {
                RedisUtil.lpushTrim(redisKey, value, WeatherTestConfig.TREND_REDIS_LIMIT);
            } else {
                RedisUtil.set(redisKey, value);
            }
        }

        private String resolveRedisKey(String topic, String value) {
            if (WeatherPlatformConfig.TOPIC_TEST_PROVINCE_SUMMARY.equals(topic)) {
                return WeatherPlatformConfig.REDIS_KEY_TEST_PROVINCE_SUMMARY;
            }
            if (WeatherPlatformConfig.TOPIC_TEST_CITY_METRIC.equals(topic)) {
                JSONObject obj = JSON.parseObject(value);
                String cityId = obj.getString("cityId");
                if (cityId == null || cityId.isBlank()) {
                    return null;
                }
                return WeatherPlatformConfig.REDIS_KEY_TEST_CITY_PREFIX + cityId;
            }
            if (WeatherPlatformConfig.TOPIC_TEST_PROVINCE_TREND.equals(topic)) {
                return WeatherPlatformConfig.REDIS_KEY_TEST_PROVINCE_TREND;
            }
            return null;
        }
    }
}
