package com.lovemaster.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Vue Router history模式：非API路径回退到 index.html
        registry.addViewController("/").setViewName("forward:/index.html");
        registry.addViewController("/chat").setViewName("forward:/index.html");
        registry.addViewController("/reports").setViewName("forward:/index.html");
        registry.addViewController("/reports/**").setViewName("forward:/index.html");
        registry.setOrder(0);
    }
}
