package com.lovemaster.tools;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.lovemaster.config.LoveMasterProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class SearchTools {

    private static final Logger log = LoggerFactory.getLogger(SearchTools.class);
    private static final String TAVILY_API = "https://api.tavily.com/search";

    private final String apiKey;

    public SearchTools(LoveMasterProperties properties) {
        this.apiKey = properties.tavily() != null ? properties.tavily().apiKey() : "";
    }

    @Tool(description = "搜索互联网，获取最新恋爱心理学知识、情感资讯、约会灵感等。返回搜索结果摘要列表")
    public String searchWeb(@ToolParam(description = "搜索关键词，中文或英文") String query,
                            @ToolParam(description = "返回结果数量，默认5", required = false) Integer count) {
        if (StrUtil.isBlank(apiKey)) {
            return "搜索功能未配置 API Key，请联系管理员设置 TAVILY_API_KEY";
        }
        try {
            int n = count != null ? Math.min(count, 10) : 5;
            JSONObject reqBody = JSONUtil.createObj()
                    .set("api_key", apiKey)
                    .set("query", query)
                    .set("search_depth", "basic")
                    .set("max_results", n);

            HttpResponse resp = HttpRequest.post(TAVILY_API)
                    .header("Content-Type", "application/json")
                    .body(reqBody.toString())
                    .execute();

            JSONObject body = JSONUtil.parseObj(resp.body());
            JSONArray results = body.getJSONArray("results");
            if (results == null || results.isEmpty()) return "未找到相关搜索结果";

            StringBuilder sb = new StringBuilder("搜索结果：\n");
            for (int i = 0; i < results.size(); i++) {
                JSONObject r = results.getJSONObject(i);
                sb.append(i + 1).append(". ").append(r.getStr("title")).append("\n");
                sb.append("   ").append(r.getStr("content")).append("\n");
                sb.append("   ").append(r.getStr("url")).append("\n\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Tavily Search 请求失败", e);
            return "搜索请求失败: " + e.getMessage();
        }
    }
}
