# Weather Test Demo 启动说明

## 目标

这条测试链路用于演示：

- mock 连续实时流
- 事件时间窗口
- watermark 乱序容忍
- Kafka -> Flink -> Kafka + Redis
- 独立测试前后端页面

正式链路不受影响。

## Test Topics

- `weather-test-input`
- `weather-test-city-metric`
- `weather-test-province-summary`
- `weather-test-province-trend`

## Test Redis Keys

- `weather:test:city:{cityId}`
- `weather:test:province:summary`
- `weather:test:province:trend:1m`

## 一键启动

```powershell
cd D:\Code\Flink-Pro
scripts\start-weather-test-demo.cmd
```

脚本会自动完成：

- `mvn -s maven-settings.xml -DskipTests compile`
- `dependency:copy-dependencies`
- 启动 `WeatherTestPipelineLauncher`
- 启动前端 `npm run dev:test`

## 停止 Demo

```powershell
cd D:\Code\Flink-Pro
scripts\stop-weather-test-demo.cmd
```

## 如果直接在 IDEA 中运行

- 运行类：`com.itheima.flinkpro.demo.WeatherTestPipelineLauncher`

## 启动 Test 前端

```powershell
cd D:\Code\Flink-Pro\frontend
npm run dev:test
```

## 访问地址

- 后端接口：`http://localhost:8081/api/test/weather/province/dashboard`
- 前端页面：`http://localhost:5174/test.html`

## 说明

- Mock Producer 每秒生成 `14` 条 `WeatherCityEvent`
- Flink 使用 `1` 分钟事件时间滚动窗口
- Watermark 乱序容忍时间为 `5` 秒
- 趋势图读取 `weather:test:province:trend:1m`
