package com.lovemaster.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(LoveMasterProperties.class)
public class ToolConfiguration {
    // Spring AI 自动发现 @Component + @Tool 注解的工具 Bean
    // API Key 统一由 LoveMasterProperties 管理，各工具通过构造函数注入
    // 天气: lovemaster.hefeng.api-key
    // 搜索: lovemaster.tavily.api-key
}
