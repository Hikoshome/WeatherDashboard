package homework;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.serialization.SimpleStringSchema;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.Collector;

import java.util.Arrays;
import java.util.List;

public class FlinkDataCleanTask {

    // Kafka 配置
    private static final String KAFKA_BROKERS = "192.168.88.105:9092";
    private static final String TOPIC = "test1";

    // 预设合法商品ID
    private static final List<String> VALID_ITEM_IDS = Arrays.asList("i_1", "i_2", "i_3", "i_4", "i_5", "i_6", "i_7");

    public static void main(String[] args) throws Exception {
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.setParallelism(1);

        // Kafka 数据源
        KafkaSource<String> kafkaSource = KafkaSource.<String>builder()
                .setBootstrapServers(KAFKA_BROKERS)
                .setTopics(TOPIC)
                .setGroupId("flink-group")
                .setStartingOffsets(OffsetsInitializer.latest())
                .setValueOnlyDeserializer(new SimpleStringSchema())
                .build();

        DataStream<String> inputStream = env.fromSource(kafkaSource, WatermarkStrategy.noWatermarks(), "Kafka Source");

        // ================== 核心：清洗 + 打印 二合一，彻底避开反射 ==================
        inputStream.process(new CleanAndPrintProcessFunction());

        // 执行
        env.execute("数据清洗任务");
    }

    // ================== 清洗函数内部直接打印，不使用 Flink print() ==================
    public static class CleanAndPrintProcessFunction extends ProcessFunction<String, Void> {
        private static final ObjectMapper MAPPER = new ObjectMapper();

        @Override
        public void processElement(String jsonStr, Context ctx, Collector<Void> out) {
            try {
                // 空值过滤
                if (jsonStr == null || jsonStr.isBlank()) return;

                JsonNode node = MAPPER.readTree(jsonStr);

                // 安全获取字段
                String userId = getStr(node, "user_id");
                String itemId = getStr(node, "item_id");
                String action = getStr(node, "action");
                double amount = node.has("amount") ? node.get("amount").asDouble() : -1;

                // ================== 清洗规则（完全按你的任务要求） ==================
                if (userId.isBlank()) return;
                if (!VALID_ITEM_IDS.contains(itemId)) return;
                if (!"click".equals(action) && !"purchase".equals(action)) return;
                if (amount < 0) return;

                // ================== 直接打印！不使用 Flink print()，彻底避开反射 ==================
                System.out.println("合法数据：" + jsonStr);

            } catch (Exception ignored) {
                // 异常数据丢弃
            }
        }

        // 安全获取字符串
        private String getStr(JsonNode node, String field) {
            return node.has(field) && !node.get(field).isNull() ? node.get(field).asText() : "";
        }
    }
}