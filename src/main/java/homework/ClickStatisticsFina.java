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

public class ClickStatisticsFina {

    // Kafka
    private static final String BROKERS = "192.168.88.105:9092";
    private static final String TOPIC = "test1";

    // 商品白名单
    private static final Set<String> VALID_ITEMS = new HashSet<>(Arrays.asList(
            "i_1","i_2","i_3","i_4","i_5","i_6","i_7"
    ));

    // 中文名称
    private static final Map<String,String> NAMES = new HashMap<>();
    static {
        NAMES.put("i_1","智能手机");
        NAMES.put("i_2","平板电脑");
        NAMES.put("i_3","笔记本电脑");
        NAMES.put("i_4","智能手表");
        NAMES.put("i_5","无线耳机");
        NAMES.put("i_6","充电宝");
        NAMES.put("i_7","蓝牙音箱");
    }

    // MySQL
    private static final String MYSQL = "jdbc:mysql://localhost:3306/test?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";
    private static final String PWD = "123456";

    // 20秒统计
    private static final Map<String, Integer> counter = new HashMap<>();
    private static long lastFlush = System.currentTimeMillis();

    public static void main(String[] args) {
        // 自动建库建表
        initDB();

        // Kafka 消费者
        Properties prop = new Properties();
        prop.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, BROKERS);
        prop.put(ConsumerConfig.GROUP_ID_CONFIG, "g1");
        prop.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        prop.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        prop.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(prop);
        consumer.subscribe(Collections.singleton(TOPIC));
        ObjectMapper mapper = new ObjectMapper();

        System.out.println("✅ 启动成功，每20秒自动统计写入 MySQL");

        while (true) {
            for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(100))) {
                try {
                    JsonNode node = mapper.readTree(r.value());
                    String uid = get(node, "user_id");
                    String iid = get(node, "item_id");
                    String act = get(node, "action");
                    double amt = node.has("amount") ? node.get("amount").asDouble() : -1;

                    // 清洗
                    if (uid.isBlank() || !VALID_ITEMS.contains(iid) || !"click".equals(act) || amt < 0) {
                        continue;
                    }

                    // 计数
                    counter.put(iid, counter.getOrDefault(iid, 0) + 1);

                    // 每20秒输出 + 写入MySQL
                    if (System.currentTimeMillis() - lastFlush > 20000) {
                        flushToMySQL();
                        lastFlush = System.currentTimeMillis();
                    }

                } catch (Exception ignored) {}
            }
        }
    }

    // 自动建库建表
    private static void initDB() {
        try (Connection conn = DriverManager.getConnection("jdbc:mysql://localhost:3306/?useSSL=false&serverTimezone=UTC", USER, PWD);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE DATABASE IF NOT EXISTS test");
            stmt.execute("USE test");
            stmt.execute("CREATE TABLE IF NOT EXISTS item_click_stat (" +
                    "id BIGINT AUTO_INCREMENT PRIMARY KEY," +
                    "item_id VARCHAR(50), item_name VARCHAR(100), click_count BIGINT, create_time DATETIME)");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 写入 MySQL
    private static void flushToMySQL() {
        try (Connection conn = DriverManager.getConnection(MYSQL, USER, PWD)) {
            for (String iid : counter.keySet()) {
                int count = counter.get(iid);
                String name = NAMES.getOrDefault(iid, "未知");

                String sql = "INSERT INTO item_click_stat(item_id,item_name,click_count,create_time) VALUES (?,?,?,NOW())";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, iid);
                    ps.setString(2, name);
                    ps.setInt(3, count);
                    ps.executeUpdate();
                }

                System.out.println("📊 统计：" + iid + " " + name + " → " + count + " 次 ✅ 已写入MySQL");
            }
            counter.clear();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static String get(JsonNode n, String f) {
        return n.has(f) && !n.get(f).isNull() ? n.get(f).asText() : "";
    }
}