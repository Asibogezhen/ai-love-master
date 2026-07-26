package com.lovemaster.tools;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
public class RouteMapTools {

    private static final Logger log = LoggerFactory.getLogger(RouteMapTools.class);
    private static final Path IMAGE_DIR = Path.of("./lovemaster-data/images");

    private static final int WIDTH = 540;
    private static final Color BG_COLOR = new Color(255, 252, 248);
    private static final Color CARD_BG = new Color(255, 255, 255);
    private static final Color BRAND_COLOR = new Color(245, 100, 112);
    private static final Color BRAND_LIGHT = new Color(255, 235, 235);
    private static final Color TEXT_DARK = new Color(60, 50, 50);
    private static final Color TEXT_MUTED = new Color(140, 120, 120);
    private static final Color ARROW_COLOR = new Color(220, 180, 180);
    private static final Color[] DOT_COLORS = {
        new Color(245, 100, 112),
        new Color(255, 160, 80),
        new Color(100, 180, 220)
    };

    public RouteMapTools() {
        try { Files.createDirectories(IMAGE_DIR); } catch (Exception e) {
            log.error("无法创建图片目录", e);
        }
    }

    @Tool(description = "生成约会路线图。输入3个地点（名称+到达时间+交通方式），生成可视化的三步路线示意图。用于在约会方案中展示「先去哪→再去哪→最后去哪」的完整流程")
    public String generateRouteMap(
            @ToolParam(description = "路线标题，如「💝 浪漫约会路线」「周末甜蜜之旅」") String title,
            @ToolParam(description = "JSON数组，3个停靠点，每个包含 name(地点名)、time(到达时间如14:00)、transport(交通方式如步行/打车/地铁)、duration(停留时长，可选)。示例：[{\"name\":\"星巴克咖啡\",\"time\":\"14:00\",\"transport\":\"步行\",\"duration\":\"约1小时\"},{\"name\":\"米其林餐厅\",\"time\":\"15:30\",\"transport\":\"打车15分钟\",\"duration\":\"约2小时\"},{\"name\":\"IMAX电影院\",\"time\":\"18:00\",\"transport\":\"步行10分钟\",\"duration\":\"约2.5小时\"}]") String stopsJson) {
        try {
            JSONArray stops = JSONUtil.parseArray(stopsJson);
            if (stops == null || stops.size() < 2) {
                return "错误：路线至少需要2个地点（推荐3个），请提供包含 name/time/transport 的JSON数组";
            }
            int n = Math.min(stops.size(), 5);

            // 计算画布高度
            int cardH = 72;
            int gapH = 48;
            int topPad = 70;
            int bottomPad = 30;
            int height = topPad + n * cardH + (n - 1) * gapH + bottomPad;

            BufferedImage img = new BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);

            // 背景
            g.setColor(BG_COLOR);
            g.fillRect(0, 0, WIDTH, height);

            // 标题
            g.setFont(new Font("Microsoft YaHei", Font.BOLD, 22));
            g.setColor(TEXT_DARK);
            drawCenteredString(g, title, WIDTH / 2, 36);

            // 副标题
            g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 11));
            g.setColor(TEXT_MUTED);
            drawCenteredString(g, "约会路线图 · 共" + n + "站", WIDTH / 2, 54);

            int centerX = WIDTH / 2;
            int lineX = 96;  // 时间线 X 坐标

            for (int i = 0; i < n; i++) {
                JSONObject stop = stops.getJSONObject(i);
                String name = stop.getStr("name", "地点" + (i + 1));
                String time = stop.getStr("time", "");
                String transport = stop.getStr("transport", "");
                String duration = stop.getStr("duration", "");

                int y = topPad + i * (cardH + gapH);
                Color dotColor = DOT_COLORS[Math.min(i, DOT_COLORS.length - 1)];

                // 连接线（向下）
                if (i < n - 1) {
                    g.setColor(ARROW_COLOR);
                    g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int lineTop = y + cardH;
                    int lineBottom = y + cardH + gapH - 4;
                    g.drawLine(lineX, lineTop, lineX, lineBottom);
                    // 箭头
                    int[] xPoints = {lineX - 5, lineX + 5, lineX};
                    int[] yPoints = {lineBottom - 6, lineBottom - 6, lineBottom};
                    g.fillPolygon(xPoints, yPoints, 3);
                }

                // 圆点节点
                g.setColor(dotColor);
                Ellipse2D dot = new Ellipse2D.Float(lineX - 12, y + cardH / 2 - 12, 24, 24);
                g.fill(dot);
                g.setColor(Color.WHITE);
                g.setFont(new Font("Microsoft YaHei", Font.BOLD, 13));
                String num = String.valueOf(i + 1);
                FontMetrics fm = g.getFontMetrics();
                g.drawString(num, lineX - fm.stringWidth(num) / 2, y + cardH / 2 + 5);

                // 卡片背景
                int cardX = lineX + 24;
                int cardW = WIDTH - cardX - 28;
                RoundRectangle2D card = new RoundRectangle2D.Float(cardX, y, cardW, cardH, 12, 12);
                g.setColor(CARD_BG);
                g.fill(card);
                g.setColor(new Color(230, 220, 215));
                g.setStroke(new BasicStroke(1f));
                g.draw(card);

                // 地点名
                g.setColor(TEXT_DARK);
                g.setFont(new Font("Microsoft YaHei", Font.BOLD, 15));
                g.drawString(name, cardX + 14, y + 22);

                // 时间和交通方式标签
                int labelY = y + 42;
                int labelX = cardX + 14;

                if (!time.isEmpty()) {
                    g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
                    g.setColor(BRAND_COLOR);
                    g.drawString(time, labelX, labelY);
                    labelX += g.getFontMetrics().stringWidth(time) + 14;
                }

                if (!duration.isEmpty()) {
                    g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
                    g.setColor(TEXT_MUTED);
                    g.drawString(duration, labelX, labelY);
                    labelX += g.getFontMetrics().stringWidth(duration) + 14;
                }

                if (!transport.isEmpty()) {
                    g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
                    g.setColor(new Color(80, 150, 120));
                    String tLabel = i < n - 1 ? ">> " + transport : transport;
                    g.drawString(tLabel, labelX, labelY);
                }
            }

            g.dispose();

            String filename = "route-" + UUID.randomUUID().toString().substring(0, 8) + ".png";
            Path file = IMAGE_DIR.resolve(filename);
            ImageIO.write(img, "png", file.toFile());

            log.info("路线图已生成: {} ({}x{})", filename, WIDTH, height);
            return "路线图已生成！\n\n![约会路线图](/api/images/" + filename + ")\n\n"
                    + "图片尺寸: " + WIDTH + "x" + height + "，共" + n + "个停靠点";
        } catch (Exception e) {
            log.error("路线图生成失败", e);
            return "路线图生成失败: " + e.getMessage();
        }
    }

    private void drawCenteredString(Graphics2D g, String text, int cx, int y) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, y);
    }
}
