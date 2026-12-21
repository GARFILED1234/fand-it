package cn.fandit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class FandItApplication {
    public static void main(String[] args) {
        SpringApplication.run(FandItApplication.class, args);
    }
}
