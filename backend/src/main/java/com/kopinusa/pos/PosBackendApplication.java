package com.kopinusa.pos;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class PosBackendApplication {

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"));
        SpringApplication.run(PosBackendApplication.class, args);
    }

    @PostConstruct
    void initTimezone() {
        // enforce wib timezone across jvm, jpa, and jackson
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"));
    }
}
