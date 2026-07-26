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

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Component
public class ImageTools {

    private static final Logger log = LoggerFactory.getLogger(ImageTools.class);
    private static final String TAVILY_API = "https://api.tavily.com/search";
    private static final Path IMAGE_DIR = Path.of("./lovemaster-data/images");

    private final String apiKey;

    public ImageTools(LoveMasterProperties properties) {
        this.apiKey = properties.tavily() != null ? properties.tavily().apiKey() : "";
        try { Files.createDirectories(IMAGE_DIR); } catch (Exception e) {
            log.error("无法创建图片目录", e);
        }
    }

    @Tool(description = "搜索互联网上的图片。根据关键词返回相关图片列表（含描述和URL）。用户想看某类图片或找约会灵感配图时使用")
    public String searchImages(
            @ToolParam(description = "图片搜索关键词，至少3个字符，如「浪漫约会场景」「玫瑰花束」「烛光晚餐布置」") String query,
            @ToolParam(description = "返回图片数量，默认5，最多10", required = false) Integer count) {
        if (StrUtil.isBlank(apiKey)) {
            return "图片搜索功能未配置 API Key";
        }
        if (query == null || query.trim().length() < 2) {
            return "搜索关键词太短（至少2个字符），请使用更具体的搜索词，如「玫瑰花束」「可爱猫咪」「浪漫烛光晚餐」";
        }
        try {
            int n = count != null ? Math.min(count, 10) : 5;
            JSONObject reqBody = JSONUtil.createObj()
                    .set("api_key", apiKey)
                    .set("query", query)
                    .set("search_depth", "basic")
                    .set("max_results", n)
                    .set("include_images", true)
                    .set("include_image_descriptions", true);

            HttpResponse resp = HttpRequest.post(TAVILY_API)
                    .header("Content-Type", "application/json")
                    .body(reqBody.toString())
                    .timeout(30000)
                    .execute();

            if (resp.getStatus() != 200) {
                log.error("Tavily API 返回非200: {} {}", resp.getStatus(), resp.body());
                return "图片搜索失败：API 返回错误 " + resp.getStatus();
            }

            JSONObject body = JSONUtil.parseObj(resp.body());
            JSONArray images = body.getJSONArray("images");
            if (images == null || images.isEmpty()) {
                // 尝试从 results 中提取图片
                JSONArray results = body.getJSONArray("results");
                if (results != null && !results.isEmpty()) {
                    StringBuilder sb = new StringBuilder("「" + query + "」搜索结果（含图片较少，以下为相关网页）：\n");
                    for (int i = 0; i < Math.min(results.size(), n); i++) {
                        JSONObject r = results.getJSONObject(i);
                        sb.append(i + 1).append(". ").append(r.getStr("title")).append("\n");
                        sb.append("   ").append(r.getStr("url")).append("\n");
                    }
                    return sb.toString();
                }
                return "未找到「" + query + "」的相关图片，请尝试更换关键词";
            }

            StringBuilder sb = new StringBuilder("「" + query + "」图片搜索结果（共 " + images.size() + " 张）：\n\n");
            for (int i = 0; i < Math.min(images.size(), n); i++) {
                Object img = images.get(i);
                if (img instanceof JSONObject j) {
                    String desc = j.getStr("description", "");
                    String url = j.getStr("url", "");
                    sb.append(i + 1).append(". ");
                    if (!desc.isBlank()) sb.append(desc).append("\n   ");
                    sb.append(url).append("\n\n");
                } else if (img instanceof String s) {
                    sb.append(i + 1).append(". ").append(s).append("\n\n");
                }
            }
            sb.append("如需下载某张图片，请告诉我序号，我会帮你下载。");
            return sb.toString();
        } catch (Exception e) {
            log.error("图片搜索失败", e);
            return "图片搜索失败: " + e.getMessage();
        }
    }

    @Tool(description = "下载指定URL的图片到本地服务器，返回可访问的图片地址。下载后用户可直接在浏览器打开查看")
    public String downloadImage(
            @ToolParam(description = "图片URL地址（从 searchImages 结果中获取，必须是真实URL）") String imageUrl,
            @ToolParam(description = "保存文件名（不含扩展名），留空自动生成", required = false) String filename) {
        // 校验 URL 合法性，防止 AI 传入占位文本
        if (imageUrl == null || imageUrl.isBlank() || !imageUrl.startsWith("http")) {
            return "错误：请提供有效的图片 URL 地址（以 http/https 开头），不要传入描述性文本";
        }
        try {
            String ext = ".jpg";
            String lower = imageUrl.toLowerCase();
            if (lower.contains(".png")) ext = ".png";
            else if (lower.contains(".gif")) ext = ".gif";
            else if (lower.contains(".webp")) ext = ".webp";
            else if (lower.contains(".svg")) ext = ".svg";

            String name = (filename != null && !filename.isBlank())
                    ? filename.replaceAll("[^a-zA-Z0-9\\u4e00-\\u9fa5_-]", "") + ext
                    : "img-" + UUID.randomUUID().toString().substring(0, 8) + ext;
            Path target = IMAGE_DIR.resolve(name);

            // 使用 Java 原生 URL 下载（SSL 兼容性更好，避免 Hutool 的 Connection reset 问题）
            java.net.URL url = new java.net.URL(imageUrl);
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);

            int status = conn.getResponseCode();
            if (status != 200) {
                conn.disconnect();
                return "图片下载失败：服务器返回 " + status + "（链接可能已失效或需要授权）。请直接使用图片链接查看：![](" + imageUrl + ")";
            }

            byte[] imageBytes = conn.getInputStream().readAllBytes();
            conn.disconnect();

            if (imageBytes.length < 100) {
                return "图片下载失败：返回内容过小（" + imageBytes.length + " 字节），可能不是有效图片。请直接使用图片链接查看：![](" + imageUrl + ")";
            }

            Files.write(target, imageBytes);

            log.info("图片已下载: {} ({} KB)", name, imageBytes.length / 1024);
            return "图片下载成功！\n\n"
                    + "![图片](/api/images/" + name + ")\n\n"
                    + "文件: " + name + " (" + (imageBytes.length / 1024) + " KB)";
        } catch (Exception e) {
            log.error("图片下载失败: {}", imageUrl, e);
            return "图片下载失败: " + e.getMessage() + "。请直接使用图片链接查看：![](" + imageUrl + ")";
        }
    }
}
