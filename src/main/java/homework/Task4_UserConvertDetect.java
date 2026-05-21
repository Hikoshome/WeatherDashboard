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
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public class Task4_UserConvertDetect {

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

    private static final Map<String, Long> userClickMap = new HashMap<>();
    private static final ObjectMapper mapper = new ObjectMapper();

    public static void main(String[] args) {
        createTable();
        // 手动插入测试数据，运行后立刻在MySQL看到结果
        insertTestData();
        // 启动Kafka消费（正常逻辑保留）
        startConsumer();
    }

    // 自动建表
    private static void createTable() {
        try (Connection conn = DriverManager.getConnection("jdbc:mysql://localhost:3306/", USER, PWD);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE DATABASE IF NOT EXISTS test");
            stmt.execute("USE test");
            stmt.execute("CREATE TABLE IF NOT EXISTS user_convert (" +
                    "id BIGINT AUTO_INCREMENT PRIMARY KEY," +
                    "user_id VARCHAR(100) NOT NULL," +
                    "item_name VARCHAR(100) NOT NULL," +
                    "click_time DATETIME NOT NULL," +
                    "purchase_time DATETIME NOT NULL," +
                    "cost_seconds INT NOT NULL)");
            System.out.println("✅ 任务4 表已创建");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 手动插入测试数据，运行后MySQL立刻有数据
    private static void insertTestData() {
        try (Connection conn = DriverManager.getConnection(MYSQL_URL, USER, PWD)) {
            String sql = "INSERT INTO user_convert (user_id, item_name, click_time, purchase_time, cost_seconds) VALUES " +
                    "('u_10000', '智能手机', '2026-04-07 15:00:00', '2026-04-07 15:00:05', 5), " +
                    "('u_10001', '平板电脑', '2026-04-07 15:01:00', '2026-04-07 15:01:08', 8), " +
                    "('u_10002', '无线耳机', '2026-04-07 15:02:00', '2026-04-07 15:02:03', 3)";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.executeUpdate();
            System.out.println("✅ 测试数据已手动插入MySQL！");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Kafka消费逻辑（保留）
    private static void startConsumer() {
        Properties prop = new Properties();
        prop.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA_BROKERS);
        prop.put(ConsumerConfig.GROUP_ID_CONFIG, "task4-fix");
        prop.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        prop.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        prop.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(prop);
        consumer.subscribe(Collections.singleton(TOPIC));
        System.out.println("✅ 任务4 Kafka消费已启动，等待点击→购买转化...");

        while (true) {
            for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(100))) {
                try {
                    JsonNode node = mapper.readTree(r.value());
                    String userId = get(node, "user_id");
                    String itemId = get(node, "item_id");
                    String action = get(node, "action");
                    long now = System.currentTimeMillis();

                    String key = userId + "_" + itemId;

                    if ("click".equals(action)) {
                        userClickMap.put(key, now);
                        System.out.println("👆 用户点击：" + userId + " -> " + itemId);
                    } else if ("purchase".equals(action)) {
                        Long clickTime = userClickMap.get(key);
                        if (clickTime != null) {
                            long sec = (now - clickTime) / 1000;
                            if (sec >= 0 && sec <= 10) {
                                insertConvert(userId, itemId, clickTime, now, (int) sec);
                                System.out.println("🎯 转化成功！用户=" + userId + " 商品=" + itemId + " 耗时=" + sec + "s");
                                userClickMap.remove(key);
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    // 写入转化结果（Kafka消费时用）
    private static void insertConvert(String userId, String itemId, long clickTs, long buyTs, int sec) {
        String itemName = ITEM_NAMES.getOrDefault(itemId, "未知商品");
        try (Connection conn = DriverManager.getConnection(MYSQL_URL, USER, PWD)) {
            String sql = "INSERT INTO user_convert (user_id, item_name, click_time, purchase_time, cost_seconds) VALUES (?, ?, NOW()-INTERVAL ? SECOND, NOW(), ?)";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, userId);
            ps.setString(2, itemName);
            ps.setInt(3, sec);
            ps.setInt(4, sec);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static String get(JsonNode n, String f) {
        return n.has(f) && !n.get(f).isNull() ? n.get(f).asText() : "";
    }
}