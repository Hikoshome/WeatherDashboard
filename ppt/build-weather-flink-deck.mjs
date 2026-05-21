import { mkdir, writeFile } from "node:fs/promises";
import path from "node:path";

const artifact = await import(
  "file:///C:/Users/admin/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/@oai/artifact-tool/dist/artifact_tool.mjs"
);
const jsx = await import(
  "file:///C:/Users/admin/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/@oai/artifact-tool/dist/presentation-jsx/index.mjs"
);

const {
  Presentation,
  PresentationFile,
  column,
  row,
  grid,
  layers,
  panel,
  text,
  shape,
  rule,
  fill,
  hug,
  fixed,
  wrap,
  fr,
} = artifact;
const { stroke } = jsx;

const OUT_DIR = "ppt/output";
const PREVIEW_DIR = "ppt/preview";
await mkdir(OUT_DIR, { recursive: true });
await mkdir(PREVIEW_DIR, { recursive: true });

const W = 1920;
const H = 1080;

const C = {
  bg: "#F6F8FB",
  bg2: "#ECF4F9",
  panel: "#FFFFFF",
  panel2: "#F8FBFD",
  panel3: "#EEF4F9",
  line: "#C8D9E4",
  cyan: "#2CD9C5",
  blue: "#4EA3FF",
  green: "#64C98B",
  yellow: "#D5A700",
  red: "#E16D6D",
  purple: "#8B78F7",
  text: "#102033",
  muted: "#536273",
  dim: "#748596",
  codeBg: "#F8FAFC",
  codeBorder: "#D5E0EA",
  warm: "#FFF5D7",
  ink: "#1C2F43",
  white: "#FFFFFF",
};

const FONT = "Microsoft YaHei";
const CODE_FONT = "Cascadia Mono";

function add(slide, node, frame) {
  slide.compose(node, { frame, baseUnit: 8 });
}

function addBackground(slide, section = "") {
  add(
    slide,
    layers({ width: fill, height: fill }, [
      shape({ name: "bg", width: fill, height: fill, fill: "linear(180deg, #FBFDFF, #F3F7FB)" }),
      shape({ name: "wash", width: fixed(760), height: fixed(760), fill: "radial(#E7F3F8, #FBFDFF)" }),
      shape({ name: "top-band", width: fill, height: fixed(12), fill: "linear(90deg, #4EA3FF, #2CD9C5)" }),
      shape({ name: "accent-1", width: fixed(220), height: fixed(2), fill: "#DCE6EE" }),
    ]),
    { left: 0, top: 0, width: W, height: H },
  );
  if (section) {
    add(
      slide,
      text(section, {
        name: "section-label",
        width: wrap(460),
        height: hug,
        style: { typeface: FONT, fontSize: 16, bold: true, color: C.cyan },
      }),
      { left: 86, top: 42, width: 520, height: 28 },
    );
  }
}

function title(slide, titleText, kicker = "", subtitle = "") {
  if (kicker) {
    add(
      slide,
      text(kicker, {
        name: "kicker",
        width: wrap(900),
        height: hug,
        style: { typeface: FONT, fontSize: 16, bold: true, color: C.cyan },
      }),
      { left: 86, top: 72, width: 980, height: 28 },
    );
  }
  add(
    slide,
    text(titleText, {
      name: "slide-title",
      width: wrap(1300),
      height: hug,
      style: { typeface: FONT, fontSize: 50, bold: true, color: C.text },
    }),
    { left: 86, top: 104, width: 1320, height: 96 },
  );
  if (subtitle) {
    add(
      slide,
      text(subtitle, {
        name: "slide-subtitle",
        width: wrap(1220),
        height: hug,
        style: { typeface: FONT, fontSize: 18, color: C.muted },
      }),
      { left: 88, top: 192, width: 1260, height: 44 },
    );
  }
}

function footer(slide, index) {
  add(
    slide,
    text(`辽宁省气象数据管理大屏系统 | Flink 实时计算大作业 | ${String(index).padStart(2, "0")}`, {
      name: "footer",
      width: wrap(760),
      height: hug,
      style: { typeface: FONT, fontSize: 12, color: C.dim },
    }),
    { left: 86, top: 1032, width: 800, height: 20 },
  );
}

function cardNode(heading, body, opts = {}) {
  return panel(
    {
      name: opts.name ?? "card",
      fill: opts.fill ?? C.panel,
      line: opts.line ?? stroke(`1px solid ${opts.border ?? C.line}`),
      borderRadius: opts.radius ?? "rounded",
      padding: { x: opts.px ?? 24, y: opts.py ?? 20 },
      width: fill,
      height: fill,
    },
    column({ width: fill, height: fill, gap: opts.gap ?? 12 }, [
      shape({
        width: fixed(opts.barWidth ?? 44),
        height: fixed(4),
        fill: opts.headingColor ?? C.cyan,
      }),
      text(heading, {
        name: "card-heading",
        width: fill,
        height: hug,
        style: { typeface: FONT, fontSize: opts.headingSize ?? 22, bold: true, color: opts.headingColor ?? C.text },
      }),
      text(body, {
        name: "card-body",
        width: fill,
        height: hug,
        style: { typeface: FONT, fontSize: opts.bodySize ?? 17, color: opts.bodyColor ?? C.muted, lineSpacing: 1.15 },
      }),
    ]),
  );
}

function miniMetric(label, value, color = C.cyan) {
  return panel(
    {
      fill: C.panel,
      line: stroke(`1px solid ${color}`),
      borderRadius: "rounded",
      padding: { x: 22, y: 14 },
      width: fill,
      height: fill,
    },
    column({ width: fill, height: fill, gap: 6 }, [
      text(value, {
        width: fill,
        height: hug,
        style: { typeface: FONT, fontSize: 28, bold: true, color },
      }),
      text(label, {
        width: fill,
        height: hug,
        style: { typeface: FONT, fontSize: 14, color: C.muted },
      }),
    ]),
  );
}

function codeCard(slide, code, caption, frame, opts = {}) {
  add(
    slide,
    panel(
      {
        fill: C.codeBg,
        line: stroke(`1px solid ${C.codeBorder}`),
        borderRadius: "rounded",
        padding: { x: 22, y: 18 },
        width: fill,
        height: fill,
      },
      column({ width: fill, height: fill, gap: 10 }, [
        text(caption, {
          name: "code-caption",
          width: fill,
          height: hug,
          style: { typeface: FONT, fontSize: 16, bold: true, color: opts.color ?? C.cyan },
        }),
        text(code, {
          name: "code",
          width: fill,
          height: hug,
          style: {
            typeface: CODE_FONT,
            fontSize: opts.fontSize ?? 15,
            color: C.ink,
            lineSpacing: opts.lineSpacing ?? 1.02,
          },
        }),
      ]),
    ),
    frame,
  );
}

function callout(slide, textValue, frame, color = C.yellow) {
  add(
    slide,
    panel(
      {
        fill: "#FFF9EA",
        line: stroke(`1.5px solid ${color}`),
        borderRadius: "rounded",
        padding: { x: 22, y: 16 },
        width: fill,
        height: fill,
      },
      text(textValue, {
        width: fill,
        height: hug,
        style: { typeface: FONT, fontSize: 17, bold: true, color: C.text },
      }),
    ),
    frame,
  );
}

function box(slide, label, sub, frame, color = C.cyan, fillColor = C.panel2) {
  add(
    slide,
    panel(
      {
        fill: fillColor,
        line: stroke(`1.2px solid ${color}`),
        borderRadius: "rounded",
        padding: { x: 18, y: 16 },
        width: fill,
        height: fill,
      },
      column({ width: fill, height: fill, gap: 5, align: "center", justify: "center" }, [
        text(label, {
          width: fill,
          height: hug,
          style: { typeface: FONT, fontSize: 17, bold: true, color: C.text, alignment: "center" },
        }),
        text(sub, {
          width: fill,
          height: hug,
          style: { typeface: FONT, fontSize: 12, color: C.muted, alignment: "center" },
        }),
      ]),
    ),
    frame,
  );
}

function connector(slide, x1, y1, x2, y2, label = "", color = C.dim) {
  const isH = Math.abs(y1 - y2) < Math.abs(x1 - x2);
  if (isH) {
    const left = Math.min(x1, x2);
    const width = Math.abs(x2 - x1);
    add(slide, shape({ width: fill, height: fill, fill: color }), { left, top: y1 - 1, width, height: 2 });
    add(
      slide,
      text("→", { width: hug, height: hug, style: { typeface: FONT, fontSize: 14, color } }),
      { left: x2 - 10, top: y2 - 11, width: 22, height: 22 },
    );
  } else {
    const top = Math.min(y1, y2);
    const height = Math.abs(y2 - y1);
    add(slide, shape({ width: fill, height: fill, fill: color }), { left: x1 - 1, top, width: 2, height });
    add(
      slide,
      text("→", { width: hug, height: hug, style: { typeface: FONT, fontSize: 14, color } }),
      { left: x2 - 10, top: y2 - 10, width: 22, height: 22 },
    );
  }
  if (label) {
    add(
      slide,
      text(label, { width: wrap(260), height: hug, style: { typeface: FONT, fontSize: 11, color } }),
      { left: (x1 + x2) / 2 - 90, top: (y1 + y2) / 2 - 22, width: 220, height: 30 },
    );
  }
}

function bulletList(items, fontSize = 21, accent = C.cyan) {
  return column(
    { width: fill, height: fill, gap: 16 },
    items.map((item) =>
      row({ width: fill, height: hug, gap: 12, align: "start" }, [
        text("•", { width: fixed(24), height: hug, style: { typeface: FONT, fontSize: 16, color: accent } }),
        text(item, {
          width: fill,
          height: hug,
          style: { typeface: FONT, fontSize, color: C.text, lineSpacing: 1.15 },
        }),
      ]),
    ),
  );
}

function sectionSlide(presentation, index, label, titleText, points) {
  const slide = presentation.slides.add();
  addBackground(slide, label);
  add(slide, shape({ geometry: "ellipse", width: fixed(520), height: fixed(520), fill: "linear(135deg, #DFF2F6, #C7E6F1)" }), {
    left: 1240,
    top: 230,
    width: 520,
    height: 520,
  });
  add(slide, shape({ width: fill, height: fixed(250), fill: "linear(90deg, #DDEEF5, #CDE7F0)" }), {
    left: 0,
    top: 260,
    width: W,
    height: 250,
  });
  add(
    slide,
    text(String(index).padStart(2, "0"), {
      width: wrap(260),
      height: hug,
      style: { typeface: FONT, fontSize: 96, color: C.ink, alignment: "center" },
    }),
    { left: 1350, top: 350, width: 260, height: 150 },
  );
  add(
    slide,
    text(titleText, {
      width: wrap(1200),
      height: hug,
      style: { typeface: FONT, fontSize: 60, bold: true, color: C.text },
    }),
    { left: 96, top: 360, width: 1240, height: 120 },
  );
  add(
    slide,
    text(points, {
      width: wrap(980),
      height: hug,
      style: { typeface: FONT, fontSize: 24, color: C.muted, lineSpacing: 1.18 },
    }),
    { left: 100, top: 500, width: 1040, height: 150 },
  );
  add(
    slide,
    shape({ width: fixed(420), height: fixed(420), fill: "linear(135deg, #D7EEF5, #EAF6FB)" }),
    { left: 1290, top: 220, width: 420, height: 420 },
  );
  footer(slide, index);
  return slide;
}

const snippets = {
  source: `KafkaSource<String> source = KafkaSource.<String>builder()
    .setBootstrapServers(WeatherPlatformConfig.KAFKA_BROKERS)
    .setTopics(TOPIC_REAL_TIME, TOPIC_WARNING)
    .setGroupId("weather-province-aggregation")
    .setStartingOffsets(OffsetsInitializer.latest())
    .setValueOnlyDeserializer(new SimpleStringSchema())
    .build();`,
  topology: `DataStream<WeatherCityEvent> parsedStream = sourceStream
    .map(new WeatherEventMapper()).uid("weather-event-parser")
    .filter(event -> event != null).uid("weather-event-valid-filter");

DataStream<String> provinceSummaryStream = parsedStream
    .windowAll(TumblingProcessingTimeWindows.of(Time.minutes(1)))
    .apply(new ProvinceSummaryWindowFunction())
    .uid("province-summary-processing-time-window");`,
  mapper: `if ("NOW".equalsIgnoreCase(dataType) && payload != null) {
    event.eventType = "NOW";
    event.temp = safeDouble(payload.getString("temp"));
    event.humidity = safeDouble(payload.getString("humidity"));
    event.windSpeed = safeDouble(payload.getString("windSpeed"));
    event.precip = safeDouble(payload.getString("precip"));
    event.text = payload.getString("text");
    return event;
}

// WARNING: 兼容 warning / warnings / list，并过滤 code=200 无效预警`,
  summary: `double avgTemp = realtimeEvents.stream()
    .mapToDouble(e -> e.temp).average().orElse(0d);
double avgHumidity = realtimeEvents.stream()
    .mapToDouble(e -> e.humidity == null ? 0d : e.humidity).average().orElse(0d);
double totalPrecip = realtimeEvents.stream()
    .mapToDouble(e -> e.precip == null ? 0d : e.precip).sum();

summary.put("topTempCities", buildTopList(realtimeEvents, ...));
summary.put("weatherDistribution", buildDistribution(realtimeEvents, e -> e.text, ...));
summary.put("warningLevelDistribution", buildWarningDistribution(warningEvents, true));`,
  trend: `JSONObject trend = new JSONObject();
trend.put("pointTime", window.getEnd());
trend.put("activeCityCount", realtimeEvents.size());
trend.put("warningCityCount", uniqueWarningCityCount(warningEvents));
trend.put("avgTemp", round(avgTemp));
trend.put("avgHumidity", round(avgHumidity));
trend.put("avgWindSpeed", round(avgWindSpeed));
trend.put("totalPrecip", round(totalPrecip));

if (TOPIC_PROVINCE_TREND.equals(topic)) {
    RedisUtil.lpushTrim(redisKey, value, 360);
}`,
  cityMetric: `DataStream<String> cityMetricStream = parsedStream
    .filter(event -> "NOW".equals(event.eventType) && event.temp != null)
    .map(event -> {
        JSONObject obj = new JSONObject();
        obj.put("cityId", event.cityId);
        obj.put("cityName", event.cityName);
        obj.put("temp", round(event.temp));
        obj.put("humidity", round(event.humidity));
        obj.put("windSpeed", round(event.windSpeed));
        obj.put("precip", round(event.precip));
        return obj.toJSONString();
    });`,
  state: `private transient MapState<String, String> latestCityState;

public void processElement(WeatherCityEvent event, Context ctx, Collector<String> out) throws Exception {
    latestCityState.put(event.cityId, buildCityState(event).toJSONString());
    long nextMinute = now - now % 60000L + 60000L;
    ctx.timerService().registerProcessingTimeTimer(nextMinute);
}

public void onTimer(long timestamp, OnTimerContext ctx, Collector<String> out) throws Exception {
    for (String raw : latestCityState.values()) { cityStates.add(JSON.parseObject(raw)); }
    snapshot.put("topTempCities", buildTopFromStates(cityStates, "temp", true, 5));
    out.collect(snapshot.toJSONString());
}`,
  sink: `cityMetricStream.sinkTo(createKafkaSink(TOPIC_CITY_METRIC));
provinceSummaryStream.sinkTo(createKafkaSink(TOPIC_PROVINCE_SUMMARY));
provinceTrendStream.sinkTo(createKafkaSink(TOPIC_PROVINCE_TREND));
provinceStateStream.sinkTo(createKafkaSink(TOPIC_PROVINCE_STATE));

provinceSummaryStream.addSink(new RedisWeatherSink(TOPIC_PROVINCE_SUMMARY));
provinceTrendStream.addSink(new RedisWeatherSink(TOPIC_PROVINCE_TREND));`,
  checkpoint: `env.enableCheckpointing(30_000L, CheckpointingMode.AT_LEAST_ONCE);
env.setRestartStrategy(RestartStrategies.fixedDelayRestart(3, Time.seconds(10)));

checkpointConfig.setCheckpointTimeout(60_000L);
checkpointConfig.setMinPauseBetweenCheckpoints(10_000L);
checkpointConfig.setMaxConcurrentCheckpoints(1);
checkpointConfig.setExternalizedCheckpointCleanup(RETAIN_ON_CANCELLATION);
checkpointConfig.setCheckpointStorage("file:///D:/Code/Flink-Pro/flink-checkpoints");`,
  watermark: `DataStream<WeatherCityEvent> eventTimeStream = parsedStream
    .assignTimestampsAndWatermarks(
        WatermarkStrategy
            .<WeatherCityEvent>forBoundedOutOfOrderness(Duration.ofMillis(5000))
            .withTimestampAssigner((event, recordTimestamp) -> event.ts));

eventTimeStream
    .windowAll(TumblingEventTimeWindows.of(Time.minutes(1)))
    .apply(new DemoProvinceSummaryWindowFunction());`,
};

const presentation = Presentation.create({
  slideSize: { width: W, height: H },
});

// 1 Cover
{
  const slide = presentation.slides.add();
  addBackground(slide, "COURSE PROJECT");
  add(slide, shape({ width: fixed(1280), height: fixed(1), fill: "#C8D9E4" }), {
    left: 86,
    top: 286,
    width: 1280,
    height: 1,
  });
  add(
    slide,
    text("辽宁省气象数据管理大屏系统", {
      width: wrap(1420),
      height: hug,
      style: { typeface: FONT, fontSize: 72, bold: true, color: C.text },
    }),
    { left: 86, top: 330, width: 1480, height: 120 },
  );
  add(
    slide,
    text("Flink 实时计算课程大作业答辩", {
      width: wrap(1040),
      height: hug,
      style: { typeface: FONT, fontSize: 36, color: C.cyan },
    }),
    { left: 92, top: 466, width: 1080, height: 64 },
  );
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1), fr(1), fr(1)], columnGap: 18 }, [
      miniMetric("覆盖城市", "14 市", C.cyan),
      miniMetric("实时采集周期", "5 min", C.green),
      miniMetric("省级聚合窗口", "1 min", C.blue),
      miniMetric("容错策略", "Checkpoint", C.yellow),
    ]),
    { left: 90, top: 660, width: 1220, height: 128 },
  );
  add(
    slide,
    text("Java · Apache Flink · Kafka · Redis · MySQL · Spring Boot · Vite/ECharts", {
      width: wrap(1100),
      height: hug,
      style: { typeface: FONT, fontSize: 22, color: C.muted },
    }),
    { left: 94, top: 838, width: 1120, height: 44 },
  );
  footer(slide, 1);
}

// 2 Background
{
  const slide = presentation.slides.add();
  addBackground(slide, "01 DATA BACKGROUND");
  title(slide, "数据背景：省级气象监控需要实时聚合视角", "", "辽宁 14 个地市的天气实况、预警、温湿风降水数据具有强实时性和区域差异。");
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1), fr(1)], columnGap: 26 }, [
      cardNode("业务场景", "省级监控人员需要快速看到全省风险分布、极端天气和预警城市，而不是逐个城市查询。", { headingColor: C.cyan }),
      cardNode("数据特征", "实时 API 数据按城市批量采集，包含 NOW、INDICES、WARNING、FORECAST、HISTORY 等类型。", { headingColor: C.green }),
      cardNode("系统目标", "用 Kafka 承接实时流，用 Flink 做省级计算，用 Redis 支撑前端分钟级刷新。", { headingColor: C.blue }),
    ]),
    { left: 86, top: 316, width: 1500, height: 230 },
  );
  add(
    slide,
    panel(
      { fill: C.panel, line: stroke(`1px solid ${C.line}`), borderRadius: "rounded", padding: { x: 36, y: 28 }, width: fill, height: fill },
      bulletList([
        "城市详情页：当前天气、生活指数、预警、24 小时/7 天趋势、未来预报。",
        "省级总览页：最低/最高温、平均风速、趋势分析、天气分布、预警列表、城市风险矩阵。",
        "课程重点：Flink 实时计算负责省级汇总、趋势、城市指标和 MapState 最新状态。",
      ], 24, C.cyan),
    ),
    { left: 88, top: 610, width: 1500, height: 280 },
  );
  footer(slide, 2);
}

// 3 Goals and scope
{
  const slide = presentation.slides.add();
  addBackground(slide, "02 PROJECT SCOPE");
  title(slide, "项目目标：完整大屏系统，而不是单点 Flink Demo", "", "项目由采集、消息队列、实时计算、缓存/数据库、后端接口和前端大屏组成。");
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1)], rows: [fr(1), fr(1)], columnGap: 24, rowGap: 24 }, [
      cardNode("实时采集", "WeatherRealtimeStructuredTask 每 5 分钟轮询 14 市，写入 Kafka 原始 Topic。", { headingColor: C.green }),
      cardNode("Flink 计算", "ProvinceWeatherAggregationJob 消费实况和预警，形成 summary / trend / cityMetric / state。", { headingColor: C.cyan }),
      cardNode("低延迟服务", "Redis 存最新态和聚合态，Spring Boot API 从 Redis/MySQL 读取后返回给前端。", { headingColor: C.blue }),
      cardNode("长期数据", "预报和历史天气进入 MySQL，支撑城市详情页趋势和未来预报。", { headingColor: C.yellow }),
    ]),
    { left: 90, top: 304, width: 1500, height: 530 },
  );
  callout(slide, "答辩重点：Flink 负责“省级实时计算”这一核心链路。", { left: 90, top: 876, width: 950, height: 72 }, C.cyan);
  footer(slide, 3);
}

// 4 Corrected architecture
{
  const slide = presentation.slides.add();
  addBackground(slide, "03 ARCHITECTURE");
  title(slide, "总体架构：Flink 双写 Kafka 与 Redis", "", "Kafka 聚合 Topic 是旁路输出；Spring Boot 后端主读 Redis 聚合缓存和 MySQL。");
  const y = 320;
  box(slide, "和风天气 API", "实况 / 指数 / 预警 / 预报 / 历史", { left: 70, top: y + 120, width: 180, height: 96 }, C.green, C.panel);
  box(slide, "实时采集任务", "WeatherRealtimeStructuredTask", { left: 314, top: y + 40, width: 230, height: 88 }, C.green, C.panel);
  box(slide, "Kafka 原始 Topic", "real-time / indices / warning", { left: 604, top: y + 40, width: 240, height: 88 }, C.blue, C.panel);
  box(slide, "Flink 省级实时计算", "ProvinceWeatherAggregationJob", { left: 900, top: y + 40, width: 280, height: 88 }, C.cyan, C.panel);
  box(slide, "Kafka 聚合 Topic", "metric / summary / trend / state", { left: 1238, top: y - 10, width: 250, height: 82 }, C.purple, C.panel);
  box(slide, "Redis 聚合缓存", "agg:summary / trend / city / state", { left: 1238, top: y + 108, width: 250, height: 92 }, C.cyan, C.panel);
  box(slide, "Spring Boot API", "读取 Redis + MySQL", { left: 960, top: y + 300, width: 250, height: 88 }, C.yellow, "#FFF9EA");
  box(slide, "前端大屏", "province.js / app.js + ECharts", { left: 1290, top: y + 300, width: 260, height: 88 }, C.blue, C.panel);
  box(slide, "预报/历史任务", "ForecastMysqlTask / HistoryMysqlTask", { left: 314, top: y + 250, width: 250, height: 92 }, C.green, C.panel);
  box(slide, "MySQL", "weather_dashboard", { left: 624, top: y + 255, width: 190, height: 82 }, C.yellow, "#FFF9EA");

  connector(slide, 250, y + 168, 314, y + 84, "", C.dim);
  connector(slide, 544, y + 84, 604, y + 84, "", C.dim);
  connector(slide, 844, y + 84, 900, y + 84, "", C.dim);
  connector(slide, 1180, y + 84, 1238, y + 24, "旁路验证 / 扩展", C.purple);
  connector(slide, 1180, y + 84, 1238, y + 152, "主服务缓存", C.cyan);
  connector(slide, 1370, y + 182, 1085, y + 300, "", C.cyan);
  connector(slide, 1213, y + 344, 1290, y + 344, "", C.dim);
  connector(slide, 250, y + 168, 314, y + 296, "", C.dim);
  connector(slide, 564, y + 296, 624, y + 296, "", C.dim);
  connector(slide, 814, y + 296, 960, y + 344, "", C.yellow);
  callout(slide, "Kafka 聚合 Topic 保留为调试/扩展输出；当前后端 API 的实时聚合数据来自 Redis。", { left: 86, top: 895, width: 1220, height: 78 }, C.yellow);
  footer(slide, 4);
}

// 5 Data flows
{
  const slide = presentation.slides.add();
  addBackground(slide, "04 DATA FLOWS");
  title(slide, "三条数据流：采集、计算、归档分别服务不同页面", "", "实时展示要快，历史/预报要稳，Flink 聚合要形成省级视角。");
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1), fr(1)], columnGap: 22 }, [
      cardNode("数据流一：实时采集与城市缓存", "API → Kafka 原始 Topic → KafkaToRedis → Redis city cache → 城市详情页。用于当前天气、生活指数和预警。", { headingColor: C.green, bodySize: 19 }),
      cardNode("数据流二：Flink 省级实时计算", "Kafka real-time/warning → Flink → Kafka 聚合 Topic + Redis 聚合缓存 → 省级大屏。", { headingColor: C.cyan, bodySize: 19 }),
      cardNode("数据流三：预报/历史 MySQL 入库", "Forecast/History API → MySQL weather_dashboard → Spring Boot → 城市趋势和未来预报。", { headingColor: C.yellow, bodySize: 19 }),
    ]),
    { left: 86, top: 310, width: 1510, height: 270 },
  );
  add(
    slide,
    panel(
      { fill: C.panel, line: stroke(`1px solid ${C.line}`), borderRadius: "rounded", padding: { x: 34, y: 28 }, width: fill, height: fill },
      grid({ width: fill, height: fill, columns: [fr(1.1), fr(1.2), fr(1.1), fr(1.3)], columnGap: 20 }, [
        cardNode("输入 Topic", "weather-real-time\nweather-warning", { fill: C.panel2, headingColor: C.blue, bodySize: 20, line: stroke(`1px solid ${C.line}`) }),
        cardNode("Flink 输出", "weather-city-metric\nweather-province-summary\nweather-province-trend\nweather-province-state", { fill: C.panel2, headingColor: C.cyan, bodySize: 18, line: stroke(`1px solid ${C.line}`) }),
        cardNode("Redis Key", "weather:agg:city:*\nweather:agg:province:*", { fill: C.panel2, headingColor: C.green, bodySize: 20, line: stroke(`1px solid ${C.line}`) }),
        cardNode("页面用途", "省级指标卡 / 趋势图\n天气分布 / 预警列表\n城市散点 / 风险矩阵", { fill: C.panel2, headingColor: C.yellow, bodySize: 18, line: stroke(`1px solid ${C.line}`) }),
      ]),
    ),
    { left: 86, top: 645, width: 1510, height: 250 },
  );
  footer(slide, 5);
}

// 6 Feature overview
{
  const slide = presentation.slides.add();
  addBackground(slide, "05 FEATURE MAP");
  title(slide, "功能模块：省级总览由 Flink 聚合结果驱动", "", "运行截图和现场演示页只保留占位，PPT 主体集中解释实时计算逻辑。");
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1)], rows: [fr(1), fr(1), fr(1)], columnGap: 22, rowGap: 18 }, [
      cardNode("M-01 城市实时天气与生活指数", "原始 Redis city cache：weather:real:{cityId} / weather:index:{cityId}", { headingColor: C.green, bodySize: 17 }),
      cardNode("M-02 省级实时汇总指标", "Flink summary：最低/最高温、平均温湿风、降水合计、预警城市数。", { headingColor: C.cyan, bodySize: 17 }),
      cardNode("M-03 省级趋势分析", "Flink trend：每分钟输出 avgTemp / humidity / wind / precip 趋势点。", { headingColor: C.blue, bodySize: 17 }),
      cardNode("M-04 天气分布与预警分析", "Flink 按 text / warningLevel / warningCode 分组统计并输出列表。", { headingColor: C.purple, bodySize: 17 }),
      cardNode("M-05 城市指标与风险展示", "Flink cityMetric + MapState state；前端再计算风险分值。", { headingColor: C.yellow, bodySize: 17 }),
      cardNode("M-06 预报与历史趋势", "MySQL forecast/history 表支撑城市页未来预报和历史趋势。", { headingColor: C.green, bodySize: 17 }),
    ]),
    { left: 88, top: 305, width: 1510, height: 600 },
  );
  footer(slide, 6);
}

sectionSlide(
  presentation,
  7,
  "FLINK CORE",
  "Flink 省级实时计算作业",
  "后续页面围绕 ProvinceWeatherAggregationJob 展开：Source、解析、窗口、状态、Sink、容错与水位线预留。",
);

// 8 Flink topology
{
  const slide = presentation.slides.add();
  addBackground(slide, "06 FLINK TOPOLOGY");
  title(slide, "Flink 作业拓扑：一条输入流，四类输出结果", "", "实况 NOW 与预警 WARNING 统一为 WeatherCityEvent，再分流到窗口、状态和城市指标。");
  box(slide, "Kafka Source", "weather-real-time / weather-warning", { left: 780, top: 270, width: 360, height: 82 }, C.blue);
  box(slide, "WeatherEventMapper", "JSON 解析 + 过滤无效预警", { left: 780, top: 392, width: 360, height: 82 }, C.cyan);
  box(slide, "WeatherCityEvent", "统一事件模型", { left: 780, top: 514, width: 360, height: 82 }, C.green);
  connector(slide, 960, 352, 960, 392, "", C.dim);
  connector(slide, 960, 474, 960, 514, "", C.dim);

  box(slide, "Summary 窗口", "1 分钟处理时间窗口", { left: 155, top: 695, width: 300, height: 92 }, C.cyan);
  box(slide, "Trend 窗口", "1 分钟趋势点", { left: 575, top: 695, width: 300, height: 92 }, C.blue);
  box(slide, "CityMetric", "城市指标提取", { left: 995, top: 695, width: 300, height: 92 }, C.green);
  box(slide, "MapState", "每城最新状态", { left: 1415, top: 695, width: 300, height: 92 }, C.yellow);
  connector(slide, 960, 596, 305, 695, "", C.dim);
  connector(slide, 960, 596, 725, 695, "", C.dim);
  connector(slide, 960, 596, 1145, 695, "", C.dim);
  connector(slide, 960, 596, 1565, 695, "", C.dim);
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1), fr(1), fr(1)], columnGap: 18 }, [
      miniMetric("输出", "summary", C.cyan),
      miniMetric("输出", "trend", C.blue),
      miniMetric("输出", "cityMetric", C.green),
      miniMetric("输出", "province-state", C.yellow),
    ]),
    { left: 150, top: 835, width: 1565, height: 105 },
  );
  footer(slide, 8);
}

// 9 Source code
{
  const slide = presentation.slides.add();
  addBackground(slide, "07 SOURCE");
  title(slide, "Kafka Source：只消费省级计算需要的两类实时数据", "", "生活指数、预报、历史不进入当前 Flink 主作业，避免无关数据增加窗口负担。");
  codeCard(slide, snippets.source, "核心代码：KafkaSource 订阅 weather-real-time / weather-warning", { left: 86, top: 310, width: 930, height: 360 }, { fontSize: 20 });
  add(
    slide,
    panel({ fill: C.panel, line: stroke(`1px solid ${C.line}`), borderRadius: "rounded", padding: { x: 30, y: 24 }, width: fill, height: fill },
      bulletList([
        "groupId 固定为 weather-province-aggregation，方便独立管理省级计算位点。",
        "OffsetsInitializer.latest() 适合大屏实时展示：作业启动后关注最新事件。",
        "反序列化为 String，后续统一在 WeatherEventMapper 中解析 JSON。",
        "Source 和后续算子均设置 uid，支持 Savepoint 恢复时状态映射稳定。",
      ], 20, C.cyan)),
    { left: 1060, top: 310, width: 530, height: 400 },
  );
  callout(slide, "输入边界清晰：Flink 作业只处理 NOW 实况和 WARNING 预警。", { left: 86, top: 735, width: 1020, height: 72 }, C.green);
  footer(slide, 9);
}

// 10 Event model
{
  const slide = presentation.slides.add();
  addBackground(slide, "08 EVENT MODEL");
  title(slide, "统一事件模型：把第三方 JSON 转成 WeatherCityEvent", "", "统一模型是后续窗口聚合、分布统计和状态保存的基础。");
  codeCard(slide, snippets.mapper, "核心代码：NOW / WARNING 分支解析", { left: 86, top: 300, width: 960, height: 445 }, { fontSize: 17 });
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1)], rows: [fr(1), fr(1)], columnGap: 18, rowGap: 18 }, [
      cardNode("NOW 字段", "temp / humidity / windSpeed / precip / text", { headingColor: C.green, bodySize: 19 }),
      cardNode("WARNING 字段", "warningCode / warningTitle / warningLevel", { headingColor: C.red, bodySize: 19 }),
      cardNode("兼容处理", "warning / warnings / list 三种数组字段", { headingColor: C.cyan, bodySize: 19 }),
      cardNode("脏数据策略", "解析异常或无效预警直接过滤，不进入聚合", { headingColor: C.yellow, bodySize: 19 }),
    ]),
    { left: 1085, top: 300, width: 510, height: 445 },
  );
  footer(slide, 10);
}

// 11 Time semantics
{
  const slide = presentation.slides.add();
  addBackground(slide, "09 TIME SEMANTICS");
  title(slide, "时间语义：正式展示用处理时间，水位线能力保留", "", "这是答辩时容易被问到的点：正式项目主展示窗口不是事件时间窗口。");
  codeCard(slide, snippets.topology, "正式主链路：TumblingProcessingTimeWindows.of(Time.minutes(1))", { left: 86, top: 304, width: 930, height: 360 }, { fontSize: 18 });
  add(
    slide,
    panel({ fill: C.panel, line: stroke(`1px solid ${C.yellow}`), borderRadius: "rounded", padding: { x: 30, y: 26 }, width: fill, height: fill },
      column({ width: fill, height: fill, gap: 18 }, [
        text("为什么不用事件时间驱动主展示？", { width: fill, height: hug, style: { typeface: FONT, fontSize: 26, bold: true, color: C.yellow } }),
        bulletList([
          "天气 API 是周期批量拉取，14 市数据到达节奏由采集任务控制。",
          "省级大屏更关心稳定分钟级刷新，而不是复杂乱序补偿。",
          "项目保留 WatermarkStrategy 分支，为测试链路和后续扩展做准备。",
        ], 22, C.yellow),
      ])),
    { left: 1060, top: 304, width: 535, height: 360 },
  );
  callout(slide, "答辩口径：正式主展示为处理时间窗口；测试 demo 使用事件时间 + Watermark 演示乱序容忍。", { left: 86, top: 732, width: 1250, height: 78 }, C.cyan);
  footer(slide, 11);
}

// 12 Summary logic
{
  const slide = presentation.slides.add();
  addBackground(slide, "10 SUMMARY");
  title(slide, "省级汇总 summary：每分钟生成一份全省聚合快照", "", "这是省级顶部指标、天气分布、预警列表和多个排名卡片的数据来源。");
  codeCard(slide, snippets.summary, "核心代码：ProvinceSummaryWindowFunction", { left: 86, top: 295, width: 1010, height: 470 }, { fontSize: 16 });
  add(
    slide,
    panel({ fill: C.panel, line: stroke(`1px solid ${C.line}`), borderRadius: "rounded", padding: { x: 26, y: 22 }, width: fill, height: fill },
      bulletList([
        "基础统计：平均温度、平均湿度、平均风速、降水合计。",
        "极值统计：maxTemp/minTemp 与对应城市。",
        "Top 榜：温度、湿度、风速、降水排名。",
        "分布统计：天气现象、预警等级、预警编码。",
        "输出位置：weather-province-summary + weather:agg:province:summary。",
      ], 20, C.cyan)),
    { left: 1132, top: 295, width: 465, height: 470 },
  );
  footer(slide, 12);
}

// 13 Trend logic
{
  const slide = presentation.slides.add();
  addBackground(slide, "11 TREND");
  title(slide, "省级趋势 trend：Redis List 保存最近趋势点", "", "趋势图的目标不是保存全量历史，而是给大屏提供最近一段时间的变化方向。");
  codeCard(slide, snippets.trend, "核心代码：ProvinceTrendWindowFunction + Redis lpushTrim", { left: 86, top: 295, width: 1000, height: 480 }, { fontSize: 15, lineSpacing: 0.96 });
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1)], rows: [fr(1), fr(1)], columnGap: 18, rowGap: 18 }, [
      miniMetric("趋势颗粒度", "1 min", C.blue),
      miniMetric("Redis 保留", "360 点", C.cyan),
      miniMetric("指标", "温湿风降水", C.green),
      miniMetric("语义", "AT_LEAST_ONCE", C.yellow),
    ]),
    { left: 1130, top: 295, width: 470, height: 290 },
  );
  callout(slide, "趋势列表异常恢复时可能出现重复点，课程项目可接受；生产可按 pointTime 做幂等去重。", { left: 1130, top: 620, width: 470, height: 110 }, C.yellow);
  footer(slide, 13);
}

// 14 City metric
{
  const slide = presentation.slides.add();
  addBackground(slide, "12 CITY METRIC");
  title(slide, "城市指标 cityMetric：省级图表的城市明细层", "", "Flink 过滤 NOW 事件，提取城市温湿风降水，为散点图、极值卡片和风险矩阵提供基础。");
  codeCard(slide, snippets.cityMetric, "核心代码：cityMetricStream 提取城市级指标", { left: 86, top: 305, width: 940, height: 410 }, { fontSize: 17 });
  add(
    slide,
    panel({ fill: C.panel, line: stroke(`1px solid ${C.line}`), borderRadius: "rounded", padding: { x: 32, y: 26 }, width: fill, height: fill },
      column({ width: fill, height: fill, gap: 18 }, [
        text("输出用途", { width: fill, height: hug, style: { typeface: FONT, fontSize: 28, bold: true, color: C.green } }),
        bulletList([
          "Redis Key：weather:agg:city:{cityId}",
          "前端散点图：温度为 X，湿度为 Y，风速影响点大小/颜色。",
          "城市极值卡片：前端从 cityMetrics 中挑选最高/最低温、最大风速等。",
          "风险热力矩阵：前端结合温湿偏离、风速和预警状态计算风险分。",
        ], 21, C.green),
      ])),
    { left: 1070, top: 305, width: 525, height: 410 },
  );
  footer(slide, 14);
}

// 15 MapState
{
  const slide = presentation.slides.add();
  addBackground(slide, "13 STATE");
  title(slide, "MapState：保存每城最新状态", "", "keyed state + 定时器输出全省快照，是项目中体现 Flink 状态编程能力的核心逻辑。");
  codeCard(slide, snippets.state, "核心代码：ProvinceLatestStateFunction", { left: 86, top: 286, width: 1040, height: 560 }, { fontSize: 15 });
  add(
    slide,
    panel({ fill: C.panel, line: stroke(`1px solid ${C.yellow}`), borderRadius: "rounded", padding: { x: 30, y: 24 }, width: fill, height: fill },
      bulletList([
        "keyBy 省份后，MapState<String, String> 以 cityId 保存最新城市状态。",
        "每个 NOW 事件到达时覆盖对应 cityId 的状态。",
        "处理时间定时器每分钟扫描 MapState，输出全省最新快照。",
        "状态受 Checkpoint/Savepoint 保护，恢复后保留各城市最新状态。",
      ], 21, C.yellow)),
    { left: 1160, top: 286, width: 435, height: 560 },
  );
  footer(slide, 15);
}

// 16 Sink strategy
{
  const slide = presentation.slides.add();
  addBackground(slide, "14 SINK STRATEGY");
  title(slide, "Sink 策略：Kafka 做旁路，Redis 做服务缓存", "", "这也是第一张架构图需要修正的核心逻辑。");
  codeCard(slide, snippets.sink, "核心代码：四类结果 KafkaSink + RedisWeatherSink 双写", { left: 86, top: 300, width: 960, height: 405 }, { fontSize: 17 });
  box(slide, "Kafka 聚合 Topic", "调试 / 验证 / 后续扩展消费者", { left: 1120, top: 318, width: 380, height: 96 }, C.purple, C.panel);
  box(slide, "Redis 聚合缓存", "Spring Boot API 主读取路径", { left: 1120, top: 475, width: 380, height: 96 }, C.cyan);
  connector(slide, 1310, 414, 1310, 475, "不是后端主路径", C.dim);
  callout(slide, "准确表述：Flink 同时写 Kafka 和 Redis；当前后端接口实时聚合数据从 Redis 读取。", { left: 1085, top: 635, width: 520, height: 106 }, C.cyan);
  footer(slide, 16);
}

// 17 Fault tolerance
{
  const slide = presentation.slides.add();
  addBackground(slide, "15 FAULT TOLERANCE");
  title(slide, "容错策略：Checkpoint + 稳定 uid + Savepoint 恢复", "", "课程项目不追求复杂 exactly-once，但明确说明 AT_LEAST_ONCE 与 Redis Sink 的取舍。");
  codeCard(slide, snippets.checkpoint, "核心代码：configureCheckpoint", { left: 86, top: 292, width: 1000, height: 488 }, { fontSize: 15, lineSpacing: 0.96 });
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1)], rows: [fr(1), fr(1)], columnGap: 18, rowGap: 18 }, [
      miniMetric("间隔", "30s", C.cyan),
      miniMetric("语义", "AT_LEAST_ONCE", C.yellow),
      miniMetric("重启", "3 × 10s", C.green),
      miniMetric("状态恢复", "uid + savepoint", C.blue),
    ]),
    { left: 1130, top: 292, width: 470, height: 290 },
  );
  callout(slide, "Redis 最新值类 SET 适合 AT_LEAST_ONCE；趋势 List 可接受少量重复，后续可按 pointTime 去重。", { left: 1130, top: 620, width: 470, height: 114 }, C.yellow);
  footer(slide, 17);
}

// 18 Watermark demo
{
  const slide = presentation.slides.add();
  addBackground(slide, "16 WATERMARK");
  title(slide, "Watermark：正式链路预留能力，测试链路实际演示", "", "第二张图可以保留，但答辩时要主动说明正式主展示窗口的处理时间口径。");
  codeCard(slide, snippets.watermark, "测试项目核心代码：ProvinceWeatherEventTimeDemoJob", { left: 86, top: 292, width: 980, height: 410 }, { fontSize: 17 });
  add(
    slide,
    panel({ fill: C.panel, line: stroke(`1px solid ${C.cyan}`), borderRadius: "rounded", padding: { x: 32, y: 26 }, width: fill, height: fill },
      column({ width: fill, height: fill, gap: 20 }, [
        text("答辩解释口径", { width: fill, height: hug, style: { typeface: FONT, fontSize: 28, bold: true, color: C.cyan } }),
        bulletList([
          "正式项目：summary/trend 使用处理时间窗口，保证大屏稳定刷新。",
          "正式代码：保留 eventTimeStream 和 WatermarkStrategy 分支。",
          "测试 demo：使用 5 秒乱序容忍 + 事件时间滚动窗口。",
          "意义：说明项目具备事件时间扩展能力，但没有强行套用到主展示链路。",
        ], 20, C.cyan),
      ])),
    { left: 1105, top: 292, width: 500, height: 410 },
  );
  footer(slide, 18);
}

// 19 Backend API relation
{
  const slide = presentation.slides.add();
  addBackground(slide, "17 SERVING LAYER");
  title(slide, "后端服务层：从 Redis/MySQL 组织页面响应", "", "Flink 输出不是直接给前端，而是先进入缓存，再由 Spring Boot API 统一封装。");
  box(slide, "Redis 聚合缓存", "summary / trend / cityMetric / state", { left: 170, top: 360, width: 370, height: 112 }, C.cyan);
  box(slide, "MySQL", "history / forecast / city_meta", { left: 170, top: 590, width: 370, height: 112 }, C.yellow, C.panel);
  box(slide, "ProvinceDashboardService", "解析 JSON → 组装响应", { left: 740, top: 460, width: 400, height: 112 }, C.blue);
  box(slide, "Spring Boot API", "/api/weather/province/dashboard", { left: 1320, top: 460, width: 420, height: 112 }, C.green);
  connector(slide, 540, 416, 740, 516, "", C.cyan);
  connector(slide, 540, 646, 740, 516, "", C.yellow);
  connector(slide, 1140, 516, 1320, 516, "", C.dim);
  add(
    slide,
    panel({ fill: C.panel, line: stroke(`1px solid ${C.line}`), borderRadius: "rounded", padding: { x: 34, y: 24 }, width: fill, height: fill },
      bulletList([
        "ProvinceDashboardController 提供 /dashboard、/summary、/trends/1m、/cities/metrics。",
        "ProvinceDashboardRepository 读取 Redis 聚合 key，不直接消费 Kafka。",
        "CityDashboardService 读取 Redis 城市缓存和 MySQL 预报/历史表。",
      ], 19, C.cyan)),
    { left: 170, top: 770, width: 1180, height: 180 },
  );
  footer(slide, 19);
}

// 20 Key code index
{
  const slide = presentation.slides.add();
  addBackground(slide, "18 CODE INDEX");
  title(slide, "关键代码索引：答辩时可按功能定位源码", "", "PPT 已贴核心片段，必要时可以现场打开对应文件。");
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1)], rows: [fr(1), fr(1), fr(1)], columnGap: 24, rowGap: 18 }, [
      cardNode("Source 与拓扑", "ProvinceWeatherAggregationJob.java\nmain() / KafkaSource / parsedStream", { headingColor: C.blue, bodySize: 18 }),
      cardNode("事件解析", "WeatherEventMapper\nNOW / WARNING 兼容解析与无效预警过滤", { headingColor: C.cyan, bodySize: 18 }),
      cardNode("窗口汇总", "ProvinceSummaryWindowFunction\n省级汇总、分布、排名、预警列表", { headingColor: C.green, bodySize: 18 }),
      cardNode("趋势输出", "ProvinceTrendWindowFunction\n每分钟趋势点 + Redis List", { headingColor: C.blue, bodySize: 18 }),
      cardNode("状态编程", "ProvinceLatestStateFunction\nMapState + ProcessingTimeTimer", { headingColor: C.yellow, bodySize: 18 }),
      cardNode("测试水位线", "ProvinceWeatherEventTimeDemoJob\nWatermarkStrategy + EventTimeWindows", { headingColor: C.purple, bodySize: 18 }),
    ]),
    { left: 88, top: 300, width: 1510, height: 590 },
  );
  footer(slide, 20);
}

// 21 Placeholder slide
{
  const slide = presentation.slides.add();
  addBackground(slide, "19 DEMO MATERIALS");
  title(slide, "项目管理与运行演示：预留截图页", "", "你后续可以把 Git 仓库截图、运行截图、前端页面截图直接替换到占位框。");
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1)], columnGap: 28 }, [
      panel({ fill: C.panel, line: stroke(`2px dashed ${C.cyan}`), borderRadius: "rounded", padding: { x: 34, y: 30 }, width: fill, height: fill },
        column({ width: fill, height: fill, gap: 18, align: "center", justify: "center" }, [
          text("Git 仓库截图占位", { width: fill, height: hug, style: { typeface: FONT, fontSize: 34, bold: true, color: C.cyan, alignment: "center" } }),
          text("建议放：提交记录 / 分支 / 仓库首页 / 小组协作截图", { width: fill, height: hug, style: { typeface: FONT, fontSize: 20, color: C.muted, alignment: "center" } }),
        ])),
      panel({ fill: C.panel, line: stroke(`2px dashed ${C.green}`), borderRadius: "rounded", padding: { x: 34, y: 30 }, width: fill, height: fill },
        column({ width: fill, height: fill, gap: 18, align: "center", justify: "center" }, [
          text("运行/演示截图占位", { width: fill, height: hug, style: { typeface: FONT, fontSize: 34, bold: true, color: C.green, alignment: "center" } }),
          text("建议放：省级大屏 / 城市详情 / Kafka Topic / Redis Key / Flink 运行日志", { width: fill, height: hug, style: { typeface: FONT, fontSize: 20, color: C.muted, alignment: "center" } }),
        ])),
    ]),
    { left: 88, top: 320, width: 1510, height: 500 },
  );
  callout(slide, "现场演示部分不在 PPT 中展开，答辩时可直接切到系统页面和命令窗口。", { left: 88, top: 865, width: 1050, height: 72 }, C.yellow);
  footer(slide, 21);
}

// 22 Summary
{
  const slide = presentation.slides.add();
  addBackground(slide, "20 SUMMARY");
  title(slide, "总结：用 Flink 把城市实时数据转成省级可视化指标", "", "项目价值在于把采集、计算、缓存、服务和大屏打通，并能解释每个实时指标从哪里来。");
  add(
    slide,
    grid({ width: fill, height: fill, columns: [fr(1), fr(1), fr(1)], columnGap: 24 }, [
      cardNode("已实现", "API 采集、Kafka 流转、Flink 省级聚合、Redis/MySQL 存储、Spring Boot API、前端大屏。", { headingColor: C.green, bodySize: 20 }),
      cardNode("Flink 重点", "统一事件模型、处理时间窗口、MapState 最新状态、Kafka/Redis 双写、Checkpoint/Savepoint。", { headingColor: C.cyan, bodySize: 20 }),
      cardNode("后续优化", "配置外置、脏数据侧输出、趋势幂等去重、Redis Sink 连接池和监控告警。", { headingColor: C.yellow, bodySize: 20 }),
    ]),
    { left: 88, top: 330, width: 1510, height: 280 },
  );
  add(
    slide,
    panel({ fill: C.panel, line: stroke(`1px solid ${C.cyan}`), borderRadius: "rounded", padding: { x: 42, y: 34 }, width: fill, height: fill },
      text("答辩主线：背景需求 → 架构链路 → Flink 实时计算 → 状态与容错 → 页面指标来源 → 演示验证", {
        width: fill,
        height: hug,
        style: { typeface: FONT, fontSize: 34, bold: true, color: C.text, alignment: "center" },
      })),
    { left: 180, top: 720, width: 1320, height: 140 },
  );
  footer(slide, 22);
}

const pptxBlob = await PresentationFile.exportPptx(presentation);
const pptxPath = path.join(OUT_DIR, "辽宁省气象管理大屏系统Flink大作业答辩.pptx");
await pptxBlob.save(pptxPath);

const layoutSummaries = [];
for (let i = 0; i < presentation.slides.items.length; i += 1) {
  const slide = presentation.slides.items[i];
  const n = String(i + 1).padStart(2, "0");
  const png = await slide.export({ format: "png" });
  const pngPath = path.join(PREVIEW_DIR, `slide-${n}.png`);
  await writeFile(pngPath, Buffer.from(await png.arrayBuffer()));
  const layout = await slide.export({ format: "layout" });
  const layoutJson = JSON.parse(await layout.text());
  layoutSummaries.push({
    slide: i + 1,
    elementCount: layoutJson.elements?.length ?? layoutJson.slide?.elements?.length ?? null,
    file: `slide-${n}.png`,
  });
}

await writeFile(path.join(OUT_DIR, "layout-summary.json"), JSON.stringify(layoutSummaries, null, 2), "utf8");
console.log(JSON.stringify({
  pptxPath,
  slideCount: presentation.slides.items.length,
  previewDir: PREVIEW_DIR,
  layoutSummary: path.join(OUT_DIR, "layout-summary.json"),
}, null, 2));
