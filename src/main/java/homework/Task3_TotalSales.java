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
import java.util.Properties;

public class Task3_TotalSales {

    private static final String KAFKA_BROKERS = "192.168.88.105:9092";
    private static final String TOPIC = "test1";
    private static final String MYSQL_URL = "jdbc:mysql://localhost:3306/test?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";
    private static final String PWD = "123456";

    private static double totalAmount = 0.0; // 累计销售额
    private static final ObjectMapper mapper = new ObjectMapper();

    public static void main(String[] args) {
        initTable(); // 自动建表
        startConsumer(); // 启动消费
    }

    // 建表：存储最新累计总额
    private static void initTable() {
        try (Connection conn = DriverManager.getConnection("jdbc:mysql://localhost:3306/", USER, PWD);
             Statement stmt = conn.createStatement()) {

            stmt.execute("CREATE DATABASE IF NOT EXISTS test");
            stmt.execute("USE test");
            stmt.execute("CREATE TABLE IF NOT EXISTS total_sales (" +
                    "id INT PRIMARY KEY DEFAULT 1," +
                    "total_amount DECIMAL(12,2) NOT NULL," +
                    "update_time DATETIME NOT NULL)");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 消费Kafka + 实时累计 + 写入MySQL
    private static void startConsumer() {
        Properties prop = new Properties();
        prop.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA_BROKERS);
        prop.put(ConsumerConfig.GROUP_ID_CONFIG, "task3");
        prop.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        prop.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        prop.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(prop);
        consumer.subscribe(Collections.singleton(TOPIC));

        System.out.println("✅ 任务3 启动成功 → 实时累计销售额");

        while (true) {
            for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(100))) {
                try {
                    JsonNode node = mapper.readTree(r.value());
                    String action = get(node, "action");
                    double amount = node.has("amount") ? node.get("amount").asDouble() : 0;

                    // 只统计购买
                    if ("purchase".equals(action) && amount > 0) {
                        totalAmount += amount;
                        updateMySQL(); // 立刻更新
                        System.out.println("💰 累计销售额已更新：" + totalAmount);
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    // 覆盖更新MySQL（永远只有一条最新数据）
    private static void updateMySQL() {
        try (Connection conn = DriverManager.getConnection(MYSQL_URL, USER, PWD)) {
            String sql = "REPLACE INTO total_sales (id, total_amount, update_time) VALUES (1, ?, NOW())";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setDouble(1, totalAmount);
            ps.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static String get(JsonNode n, String f) {
        return n.has(f) && !n.get(f).isNull() ? n.get(f).asText() : "";
    }
}