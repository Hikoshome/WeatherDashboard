package com.itheima.flinkpro;

import com.alibaba.fastjson.JSON;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

/**
 * 向 student-topic 发送 JSON 格式学生信息，间隔 2 秒
 * 学号：23001050302，姓名：关宇飞，时间：当前秒级时间
 */
public class StudentProducer {
    // 固定配置
    private static final String KAFKA_SERVER = "192.168.88.105:9092";
    private static final String TOPIC_NAME = "student-topic";
    private static final String STUDENT_ID = "23001050302";
    private static final String STUDENT_NAME = "关宇飞";
    // 时间格式化（显示到秒）
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        // 1. 配置 Kafka 生产者参数
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA_SERVER);
        // 序列化配置（JSON 以字符串形式发送）
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        // 消息确认机制（确保消息发送成功）
        props.put(ProducerConfig.ACKS_CONFIG, "1");

        // 2. 创建生产者
        try (Producer<String, String> producer = new KafkaProducer<>(props)) {
            System.out.println("StudentProducer 启动，开始向 student-topic 发送消息...");
            // 3. 循环发送消息（间隔 2 秒）
            while (true) {
                // 构建学生信息 JSON 数据
                Map<String, String> studentMap = new HashMap<>();
                studentMap.put("id", STUDENT_ID);
                studentMap.put("name", STUDENT_NAME);
                // 获取当前时间（格式：yyyy-MM-dd HH:mm:ss）
                String currentTime = LocalDateTime.now().format(TIME_FORMATTER);
                studentMap.put("time", currentTime);

                // 转换为 JSON 字符串
                String jsonMessage = JSON.toJSONString(studentMap);

                // 发送消息到 Kafka
                ProducerRecord<String, String> record = new ProducerRecord<>(TOPIC_NAME, jsonMessage);
                producer.send(record, (metadata, exception) -> {
                    if (exception == null) {
                        // 发送成功回调
                        System.out.printf("发送成功 | 时间：%s | 消息：%s%n", currentTime, jsonMessage);
                    } else {
                        // 发送失败回调
                        System.err.println("发送失败：" + exception.getMessage());
                    }
                });

                // 2 秒间隔
                TimeUnit.SECONDS.sleep(2);
            }
        } catch (InterruptedException e) {
            System.err.println("生产者被中断：" + e.getMessage());
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            System.err.println("生产者异常：" + e.getMessage());
        }
    }
}