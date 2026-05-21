# 天气大屏后端说明文档

## 1. 当前运行状态

当前项目已经完成并验证了三条主链路：

1. 实时展示线：`API -> Kafka -> Redis -> Web`
2. 计算分析线：`Kafka -> Flink -> Kafka -> Redis -> Web`
3. 历史归档线：`历史 API -> MySQL -> Web`

其中：

- 实时采集任务已经可以正常拉取和风天气数据并写入 Kafka。
- Kafka -> Redis 消费端已经可以把实时数据和省级聚合结果写入 Redis。
- Flink 省级聚合任务已经可以消费 Kafka，并把省级汇总、城市指标写回 Kafka，再由 Redis 消费端落 Redis。
- 历史天气任务已经可以把昨天的历史数据写入 MySQL。

## 2. 更新频率

### 2.1 实时采集线

- 拉取周期：每 5 分钟一次
- 任务类：`WeatherRealtimeStructuredTask`
- 作用：按辽宁 14 个城市轮询拉取实时天气、生活指数、预警，并写入 Kafka

### 2.2 Flink 计算线

- 窗口周期：每 1 分钟滚动一次
- 任务类：`ProvinceWeatherAggregationJob`
- 作用：消费实时天气和预警数据，做省级汇总和城市指标聚合，再写入 Kafka

### 2.3 历史归档线

- 执行周期：每天一次
- 查询日期：默认取昨天
- 任务类：`WeatherHistoryMysqlTask`
- 作用：拉取和风天气历史天气接口，直接写入 MySQL

## 3. 启动方式

### 3.1 启动前准备

请先确保以下服务已经启动：

- Kafka
- Redis
- MySQL

建议使用：

- JDK 22
- PowerShell

### 3.2 推荐启动顺序

建议按下面顺序启动，避免消费者错过第一批数据：

1. Kafka -> Redis 消费端
2. Flink 计算任务
3. 历史入库任务
4. 实时采集任务

### 3.3 启动命令

项目里已经准备了脚本，可以直接执行：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-redis.ps1
powershell -ExecutionPolicy Bypass -File .\scripts\run-flink.ps1
powershell -ExecutionPolicy Bypass -File .\scripts\run-history.ps1
powershell -ExecutionPolicy Bypass -File .\scripts\run-realtime.ps1
```

### 3.4 说明

- Flink 在 Java 22 下运行时需要 `--add-opens` 参数，脚本里已经处理。
- 实际运行时，Flink 任务会从 Kafka 读取 `weather-real-time` 和 `weather-warning` 两个 topic。

## 4. 数据库设计

### 4.1 Redis 设计

Redis 主要保存“最新态”和“聚合态”，不承担长期历史存储。

#### 4.1.1 实时数据 key

- `weather:real:{cityId}`
  - 城市实时天气
- `weather:index:{cityId}`
  - 城市生活指数
- `weather:warning:{cityId}`
  - 城市预警信息

#### 4.1.2 聚合数据 key

- `weather:agg:province:summary`
  - 省级总览汇总
- `weather:agg:city:{cityId}`
  - 城市级聚合指标
- `weather:agg:trend:{provinceName}`
  - 省级趋势数据，当前已预留

#### 4.1.3 说明

- 目前已经实际落库使用的是：
  - `weather:real:*`
  - `weather:index:*`
  - `weather:warning:*`
  - `weather:agg:province:summary`
  - `weather:agg:city:*`
- `weather:agg:trend:*` 目前属于预留结构，后续如果继续补趋势 topic 和任务，可以直接接入。

### 4.2 MySQL 设计

数据库名：

- `weather_dashboard`

#### 4.2.1 `weather_city_meta`

城市维表，用于统一维护辽宁 14 市基础信息。

字段：

- `city_id`
- `city_name`
- `province_name`
- `display_order`
- `created_at`
- `updated_at`

用途：

- 省级大屏城市列表
- 市级大屏城市基础信息
- 统一排序

#### 4.2.2 `weather_history_daily`

历史日表，一市一天一条。

字段：

- `id`
- `city_id`
- `city_name`
- `province_name`
- `weather_date`
- `sunrise`
- `sunset`
- `moonrise`
- `moonset`
- `moon_phase`
- `temp_max`
- `temp_min`
- `humidity`
- `precip`
- `pressure`
- `source_code`
- `source_fx_link`
- `raw_json`
- `created_at`

索引/约束：

- `uk_city_date(city_id, weather_date)`
- `idx_weather_date(weather_date)`

用途：

- 近 7 天、近 10 天温度趋势
- 日最高/最低温对比
- 日照时长变化
- 天气统计分析

#### 4.2.3 `weather_history_hourly`

历史小时表，一市一天多条。

字段：

- `id`
- `city_id`
- `city_name`
- `province_name`
- `weather_date`
- `weather_time`
- `temp`
- `icon`
- `text`
- `wind360`
- `wind_dir`
- `wind_scale`
- `wind_speed`
- `humidity`
- `precip`
- `pressure`
- `source_code`
- `source_fx_link`
- `raw_json`
- `created_at`

索引/约束：

- `uk_city_time(city_id, weather_time)`
- `idx_city_date(city_id, weather_date)`
- `idx_weather_time(weather_time)`

用途：

- 近 24 小时温度曲线
- 湿度变化曲线
- 风速、风向变化曲线
- 降水趋势分析

### 4.3 当前表数据量

当前已验证的数据量如下：

- `weather_city_meta`：14 行
- `weather_history_daily`：14 行
- `weather_history_hourly`：336 行

## 5. 数据流程图

```mermaid
flowchart LR
    A[和风天气 API] --> B[实时采集任务]
    B --> C[(Kafka)]
    C --> D[Redis 消费端]
    D --> E[Web 实时大屏]

    C --> F[Flink 省级聚合作业]
    F --> G[(Kafka 聚合 topic)]
    G --> D

    H[和风历史天气 API] --> I[历史入库任务]
    I --> J[(MySQL)]
    J --> K[Web 历史查询]
```

## 6. 文件目录职责

### 6.1 `src/main/java/com/itheima/flinkpro/platform`

- `WeatherPlatformConfig`
- 统一配置中心
- 管理 Kafka、Redis、MySQL、API Key、城市映射、Topic 和 Redis Key 常量

### 6.2 `src/main/java/com/itheima/flinkpro/task`

- `WeatherRealtimeStructuredTask`
  - 拉取实时天气、生活指数、预警，写入 Kafka
- `WeatherKafkaToRedisTask`
  - 消费 Kafka，写 Redis
- `ProvinceWeatherAggregationJob`
  - Flink 省级聚合任务
- `WeatherHistoryMysqlTask`
  - 拉取历史天气并写入 MySQL

### 6.3 `src/main/java/com/itheima/flinkpro/util`

- `HttpUtil`
  - 调用和风天气 API
- `KafkaUtil`
  - Kafka Producer 工具
- `RedisUtil`
  - Redis 操作工具
- `WeatherJsonMapper`
  - 把 API 原始 JSON 转成结构化消息
- `WeatherDatabaseInitializer`
  - 自动建库、建表、初始化城市维表
- `WeatherHistoryRepository`
  - 历史数据写入 MySQL

### 6.4 `src/main/java/com/itheima/flinkpro/model`

- `WeatherEnvelope`
  - 统一消息外壳
- `WeatherNowSnapshot`
  - 实时天气结构化模型
- `WeatherHistoryDailySnapshot`
  - 历史日数据模型
- `WeatherHistoryHourlySnapshot`
  - 历史小时数据模型
- `WeatherHistoryPayload`
  - 历史天气载荷模型
- `WeatherCityEvent`
  - Flink 输入事件模型
- `WeatherProvinceSummary`
  - 省级总览模型
- `WeatherRankItem`
  - 排名模型
- `WeatherTrendPoint`
  - 趋势点模型

### 6.5 `scripts`

- `run-realtime.ps1`
  - 启动实时采集任务
- `run-redis.ps1`
  - 启动 Kafka -> Redis 消费端
- `run-flink.ps1`
  - 启动 Flink 省级聚合任务
- `run-history.ps1`
  - 启动历史入库任务

### 6.6 `docs`

- 当前这份说明文档

### 6.7 `homework`

- 练习和测试代码
- 不属于当前天气大屏主链路
- 可以暂时忽略

## 7. 前端可以直接使用的数据

### 7.1 省级总览大屏

可直接使用：

- 省级总览汇总
- 城市实时列表
- 温度 TopN
- 风速 TopN
- 预警列表

### 7.2 市级详情大屏

可直接使用：

- 城市实时天气
- 城市生活指数
- 城市预警
- 城市历史日表
- 城市历史小时表

### 7.3 可做的分析

- 全省平均温度、平均湿度、平均风速
- 最热城市、最冷城市
- 风速最高城市
- 预警城市数
- 近 24 小时温度变化
- 近 7 天/10 天温度趋势
- 风向、风速、降水变化
- 日出日落和日照时长分析
- 城市之间横向对比

## 8. 结论

当前项目已经可以为前端大屏提供数据支撑：

- 实时数据可查
- 省级聚合可查
- 历史天气可查
- Redis 和 MySQL 的结构都已经定好了

后续前端只需要按接口读取对应数据即可。

## 9. IDEA 一键运行入口

如果你想直接在 IDEA 里右键运行，请使用：

- `com.itheima.flinkpro.WeatherPipelineLauncher`

建议在 Run Configuration 里追加这两个 VM options：

- `--add-opens=java.base/java.lang=ALL-UNNAMED`
- `--add-opens=java.base/java.util=ALL-UNNAMED`

这个入口会按顺序启动：

1. Kafka -> Redis
2. Flink 省级聚合
3. 历史天气入库
4. 实时天气采集

## 10. 市级大屏接口

当前已经补齐的市级接口如下：

- `GET /api/weather/cities/{cityId}/dashboard`
  - 返回城市大屏总数据
- `GET /api/weather/cities/{cityId}/current`
  - 返回当前实时天气
- `GET /api/weather/cities/{cityId}/indices`
  - 返回生活指数
- `GET /api/weather/cities/{cityId}/warnings`
  - 返回当前预警
- `GET /api/weather/cities/{cityId}/trends/24h`
  - 返回 24 小时历史趋势
- `GET /api/weather/cities/{cityId}/history/7d`
  - 返回 7 天历史趋势

城市大屏总数据里包含：

- 当前天气
- 生活指数
- 当前预警
- 24 小时温度 / 湿度 / 风速 / 降水趋势
- 7 天历史日数据
