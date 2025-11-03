package com.example.errorevent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class ErrorEventServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ErrorEventServiceApplication.class, args);
    }
}

