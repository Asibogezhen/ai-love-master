package com.lovemaster.tools;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class WebScrapingTools {

    private static final Logger log = LoggerFactory.getLogger(WebScrapingTools.class);

    @Tool(description = "抓取指定网页的正文文字内容。用于获取搜索结果中某篇文章的详细内容")
    public String fetchContent(@ToolParam(description = "网页URL") String url) {
        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .timeout(10000)
                    .get();
            // 移除 script/style 等干扰标签
            doc.select("script, style, nav, header, footer, .sidebar, .ad").remove();
            String text = doc.body().text();
            if (text.length() > 3000) {
                text = text.substring(0, 3000) + "...（内容已截断）";
            }
            return text.isBlank() ? "未能提取到网页正文" : text;
        } catch (Exception e) {
            log.error("网页抓取失败: {}", url, e);
            return "网页抓取失败: " + e.getMessage();
        }
    }
}
