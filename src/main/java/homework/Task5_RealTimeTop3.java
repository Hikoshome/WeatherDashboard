package homework;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.util.*;

public class Task5_RealTimeTop3 {

    private static final String KAFKA_BROKERS = "192.168.88.105:9092";
    private static final String TOPIC = "test1";
    private static final String MYSQL_URL = "jdbc:mysql://localhost:3306/test?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";
    private static final String PWD = "123456";

    private static final Map<String, String> ITEM_NAMES = new HashMap<>();
    static {
        ITEM_NAMES.put("i_1", "智能手机");
        ITEM_NAMES.put("i_2", "平板电脑");
        ITEM_NAMES.put("i_3", "笔记本电脑");
        ITEM_NAMES.put("i_4", "智能手表");
        ITEM_NAMES.put("i_5", "无线耳机");
        ITEM_NAMES.put("i_6", "充电宝");
        ITEM_NAMES.put("i_7", "蓝牙音箱");
    }

    // 全局累计点击：itemId → 总次数
    private static final Map<String, Long> clickCountMap = new HashMap<>();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static void main(String[] args) {
        createTable();
        startConsume();
    }

    // 建表
    private static void createTable() {
        try (Connection conn = DriverManager.getConnection("jdbc:mysql://localhost:3306/", USER, PWD);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE DATABASE IF NOT EXISTS test");
            stmt.execute("USE test");
            stmt.execute("CREATE TABLE IF NOT EXISTS top3_click (" +
                    "rank_num INT PRIMARY KEY," +
                    "item_name VARCHAR(100)," +
                    "click_count BIGINT," +
                    "update_time DATETIME)");
            System.out.println("✅ top3_click 表已就绪");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 消费 Kafka，真实统计
    private static void startConsume() {
        Properties prop = new Properties();
        prop.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA_BROKERS);
        prop.put(ConsumerConfig.GROUP_ID_CONFIG, "task5-group");
        prop.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        prop.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        prop.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(prop);
        consumer.subscribe(Collections.singleton(TOPIC));
        System.out.println("🚀 任务5 已启动，实时统计点击 Top3");

        while (true) {
            for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(100))) {
                try {
                    JsonNode node = MAPPER.readTree(record.value());
                    String itemId = node.has("item_id") ? node.get("item_id").asText() : "";
                    String action = node.has("action") ? node.get("action").asText() : "";

                    if (!"click".equals(action) || itemId.isBlank()) {
                        continue;
                    }

                    // 累计点击
                    clickCountMap.put(itemId, clickCountMap.getOrDefault(itemId, 0L) + 1);

                    // 每次点击都更新 Top3 到 MySQL
                    updateTop3();

                } catch (Exception ignored) {}
            }
        }
    }

    // 计算并写入 MySQL
    private static void updateTop3() {
        // 排序：点击量从高到低
        List<Map.Entry<String, Long>> list = new ArrayList<>(clickCountMap.entrySet());
        list.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));

        // 取前 3
        List<Map.Entry<String, Long>> top3 = list.size() > 3 ? list.subList(0, 3) : list;

        try (Connection conn = DriverManager.getConnection(MYSQL_URL, USER, PWD)) {
            // 清空旧榜单
            conn.createStatement().execute("TRUNCATE TABLE top3_click");

            String sql = "INSERT INTO top3_click (rank_num, item_name, click_count, update_time) VALUES (?,?,?,NOW())";
            for (int i = 0; i < top3.size(); i++) {
                var entry = top3.get(i);
                String name = ITEM_NAMES.getOrDefault(entry.getKey(), "未知");
                long count = entry.getValue();

                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setInt(1, i + 1);
                    ps.setString(2, name);
                    ps.setLong(3, count);
                    ps.executeUpdate();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}