package com.lovemaster;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan("com.lovemaster.config")
public class LoveMasterApplication {
    public static void main(String[] args) {
        SpringApplication.run(LoveMasterApplication.class, args);
    }
}
