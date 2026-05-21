package com.itheima.flinkpro.demo;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

@SpringBootApplication(scanBasePackages = "com.itheima.flinkpro.demo")
public class WeatherTestBackendApplication {
    public static void main(String[] args) {
        new SpringApplicationBuilder(WeatherTestBackendApplication.class)
                .properties(
                        "server.port=" + WeatherTestConfig.BACKEND_PORT,
                        "weather.demo.enabled=true",
                        "spring.application.name=weather-test-demo-backend")
                .run(args);
    }
}
