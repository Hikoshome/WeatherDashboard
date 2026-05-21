# Flink Checkpoint / Savepoint 操作说明

本文档说明 `ProvinceWeatherAggregationJob` 的 Checkpoint 与 Savepoint 使用方式。

## 当前作业增强点

- Checkpoint 间隔：30 秒
- Checkpoint 模式：AT_LEAST_ONCE
- Checkpoint 存储目录：`file:///D:/Code/Flink-Pro/flink-checkpoints`
- Savepoint 恢复依赖稳定算子 uid，主作业已为 source、解析、watermark、窗口、KafkaSink、RedisSink、MapState 算子配置 uid
- MapState 旁路状态流：
  - Kafka Topic：`weather-province-state`
  - Redis Key：`weather:agg:province:state`

## 打包

```powershell
cd D:\Code\Flink-Pro
$env:JAVA_HOME='C:\Users\admin\.jdks\openjdk-22.0.2'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn -DskipTests package
```

## 提交 Flink 作业

在 Flink 集群环境中执行：

```powershell
flink run `
  -c com.itheima.flinkpro.task.ProvinceWeatherAggregationJob `
  D:\Code\Flink-Pro\target\Flink-Pro-0.0.1-SNAPSHOT.jar
```

提交后在 Flink Web UI 或命令行查看 `jobId`：

```powershell
flink list
```

## 停止作业并生成 Savepoint

```powershell
flink stop `
  --savepointPath file:///D:/Code/Flink-Pro/flink-savepoints `
  <jobId>
```

命令成功后会输出具体 savepoint 路径，例如：

```text
file:/D:/Code/Flink-Pro/flink-savepoints/savepoint-xxxx
```

## 从 Savepoint 恢复

```powershell
flink run `
  -s file:///D:/Code/Flink-Pro/flink-savepoints/savepoint-xxxx `
  -c com.itheima.flinkpro.task.ProvinceWeatherAggregationJob `
  D:\Code\Flink-Pro\target\Flink-Pro-0.0.1-SNAPSHOT.jar
```

## 注意事项

- Redis Sink 不是事务型 sink，因此当前 Checkpoint 语义使用 AT_LEAST_ONCE，更符合实际。
- 修改 Flink 算子链路时尽量保留现有 `.uid(...)` 字符串，否则旧 Savepoint 可能无法恢复。
- 如果只是 IntelliJ 直接运行 `main()`，Checkpoint 可以生效，但 Savepoint 的演示和恢复更适合通过 Flink 集群 `flink run` 执行。
- `weather-province-state` 是新增旁路输出，不替换原来的 `weather-province-summary`、`weather-city-metric`、`weather-province-trend`。
