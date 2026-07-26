package com.lovemaster.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "lovemaster")
public record LoveMasterProperties(
        String defaultProvider,
        ModelNames models,
        Tavily tavily,
        Hefeng hefeng
) {
    public record ModelNames(String chat, String vision, String local) {}
    public record Tavily(String apiKey) {}
    public record Hefeng(String apiKey) {}
}
