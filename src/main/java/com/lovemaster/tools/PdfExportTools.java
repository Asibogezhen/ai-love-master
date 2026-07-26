package com.lovemaster.tools;

import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class PdfExportTools {

    private static final Logger log = LoggerFactory.getLogger(PdfExportTools.class);
    private static final Path EXPORT_DIR = Path.of("./lovemaster-data/exports");

    // 系统字体候选列表（优先独立TTF，再TTC合集）
    private static final String[] SYSTEM_FONTS = {
        "C:/Windows/Fonts/simhei.ttf",
        "C:/Windows/Fonts/STSONG.TTF",
        "C:/Windows/Fonts/STKAITI.TTF",
        "C:/Windows/Fonts/msyh.ttf",
        "C:/Windows/Fonts/simsun.ttc,0",
        "C:/Windows/Fonts/msyh.ttc,0",
        "/System/Library/Fonts/PingFang.ttc,0",
        "/System/Library/Fonts/STHeiti Light.ttc,0",
        "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc,0",
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc,0",
        "/usr/share/fonts/truetype/noto/NotoSansSC-Regular.otf",
    };

    public PdfExportTools() {
        try {
            Files.createDirectories(EXPORT_DIR);
        } catch (Exception e) {
            log.error("无法创建导出目录", e);
        }
    }

    private BaseFont loadChineseFont() {
        for (String path : SYSTEM_FONTS) {
            try {
                // 如果是 TTC 合集，需要指定子字体索引
                if (path.contains(".ttc,")) {
                    String[] parts = path.split(",", 2);
                    return BaseFont.createFont(parts[0] + "," + parts[1], BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                }
                return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            } catch (Exception e) {
                log.debug("尝试字体 {} 失败: {}", path, e.getMessage());
            }
        }
        // 尝试 STSong-Light（Windows内置，旧iText默认支持）
        try {
            return BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.EMBEDDED);
        } catch (Exception e) {
            log.debug("STSong-Light 不可用");
        }
        return null;
    }

    // 匹配 markdown 图片 ![alt](url) — 简化版，更容错
    private static final Pattern IMAGE_MD = Pattern.compile("!\\[[^\\]]*\\]\\(([^)]+)\\)");
    // 匹配 HTML <img src="..."> 标签
    private static final Pattern IMAGE_HTML = Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"'][^>]*>", Pattern.CASE_INSENSITIVE);
    // 匹配独立成行的图片 URL（http/https 或本地路径，含常见图片扩展名，或 URL 中含 image/photo 关键词）
    private static final Pattern IMAGE_URL_LINE = Pattern.compile("^(https?://\\S+(\\.(jpg|jpeg|png|gif|webp|svg|bmp))?(\\?\\S*)?$|^/api/images/\\S+$)", Pattern.CASE_INSENSITIVE);
    private static final Path IMAGE_DIR = Path.of("./lovemaster-data/images");

    private static boolean isImageContentType(String contentType) {
        if (contentType == null) return false;
        return contentType.startsWith("image/");
    }

    /** 生成 PDF 字节数组，支持嵌入图片（本地/远程） */
    public byte[] generatePdfBytes(String title, String content) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, baos);
        document.open();

        BaseFont bf = loadChineseFont();
        if (bf == null) {
            document.close();
            throw new RuntimeException("当前系统没有可用的中文字体，无法渲染中文内容");
        }

        Font titleFont = new Font(bf, 18, Font.BOLD);
        Font bodyFont = new Font(bf, 12, Font.NORMAL);
        Font metaFont = new Font(bf, 10, Font.ITALIC);
        Font placeholderFont = new Font(bf, 10, Font.ITALIC);

        document.add(new Paragraph(title, titleFont));
        document.add(new Paragraph("导出时间：" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")), metaFont));
        document.add(new Paragraph(" ", bodyFont));

        float maxWidth = document.getPageSize().getWidth() - document.leftMargin() - document.rightMargin();

        for (String line : content.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                document.add(new Paragraph(" ", bodyFont));
                continue;
            }

            // 1. markdown 图片 ![alt](url)
            Matcher mdImg = IMAGE_MD.matcher(trimmed);
            if (mdImg.find()) {
                log.info("PDF: 匹配到markdown图片 — {}", trimmed.substring(0, Math.min(60, trimmed.length())));
                int lastEnd = 0;
                do {
                    if (mdImg.start() > lastEnd) {
                        String before = trimmed.substring(lastEnd, mdImg.start()).trim();
                        if (!before.isEmpty()) document.add(new Paragraph(before, bodyFont));
                    }
                    embedImage(document, mdImg.group(1), maxWidth, placeholderFont);
                    lastEnd = mdImg.end();
                } while (mdImg.find());
                if (lastEnd < trimmed.length()) {
                    String after = trimmed.substring(lastEnd).trim();
                    if (!after.isEmpty()) document.add(new Paragraph(after, bodyFont));
                }
                continue;
            }

            // 2. HTML <img src="..."> 标签
            Matcher htmlImg = IMAGE_HTML.matcher(trimmed);
            if (htmlImg.find()) {
                log.info("PDF: 匹配到HTML图片 — {}", trimmed.substring(0, Math.min(60, trimmed.length())));
                int lastEnd = 0;
                do {
                    if (htmlImg.start() > lastEnd) {
                        String before = trimmed.substring(lastEnd, htmlImg.start()).trim();
                        if (!before.isEmpty()) document.add(new Paragraph(before, bodyFont));
                    }
                    embedImage(document, htmlImg.group(1), maxWidth, placeholderFont);
                    lastEnd = htmlImg.end();
                } while (htmlImg.find());
                if (lastEnd < trimmed.length()) {
                    String after = trimmed.substring(lastEnd).trim();
                    if (!after.isEmpty()) document.add(new Paragraph(after, bodyFont));
                }
                continue;
            }

            // 3. 独立成行的图片 URL
            if (IMAGE_URL_LINE.matcher(trimmed).matches()) {
                log.info("PDF: 匹配到独立图片URL — {}", trimmed);
                tryEmbedAsImage(document, trimmed, maxWidth, placeholderFont, bodyFont);
                continue;
            }

            // 4. 普通文本行
            document.add(new Paragraph(trimmed, bodyFont));
        }

        document.close();
        return baos.toByteArray();
    }

    /** 获取图片字节：本地文件直接读，远程 URL 校验 Content-Type 后下载 */
    private byte[] fetchImageBytes(String imageUrl) throws Exception {
        if (imageUrl.startsWith("/api/images/")) {
            String filename = imageUrl.substring("/api/images/".length());
            if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
                throw new IllegalArgumentException("非法文件名: " + filename);
            }
            Path imagePath = IMAGE_DIR.resolve(filename);
            if (!Files.exists(imagePath)) {
                throw new IllegalArgumentException("本地图片不存在: " + filename);
            }
            return Files.readAllBytes(imagePath);
        }

        if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) {
            HttpURLConnection conn = (HttpURLConnection) new URL(imageUrl).openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            int status = conn.getResponseCode();
            if (status != 200) {
                conn.disconnect();
                throw new IllegalArgumentException("HTTP " + status);
            }
            // 检查 Content-Type，拒绝非图片资源
            String contentType = conn.getContentType();
            if (contentType != null && !isImageContentType(contentType)) {
                conn.disconnect();
                throw new IllegalArgumentException("非图片资源: " + contentType);
            }
            byte[] data = conn.getInputStream().readAllBytes();
            conn.disconnect();
            if (data.length < 100) {
                throw new IllegalArgumentException("内容过小(" + data.length + "字节)");
            }
            return data;
        }

        throw new IllegalArgumentException("不支持的链接格式");
    }

    /** 尝试将独立 URL 行作为图片嵌入；失败则退化为普通文本链接 */
    private void tryEmbedAsImage(Document document, String url, float maxWidth, Font placeholderFont, Font bodyFont) {
        try {
            byte[] imageBytes = fetchImageBytes(url);
            Image img = Image.getInstance(imageBytes);
            if (img.getWidth() > maxWidth) {
                float ratio = maxWidth / img.getWidth();
                img.scaleAbsolute(maxWidth, img.getHeight() * ratio);
            }
            document.add(img);
            document.add(new Paragraph(" ", new Font(placeholderFont.getBaseFont(), 6)));
        } catch (Exception e) {
            log.debug("URL未识别为图片，作为文本展示: {} — {}", url, e.getMessage());
            try {
                document.add(new Paragraph(url, bodyFont));
            } catch (DocumentException ignored) {}
        }
    }

    private void embedImage(Document document, String imageUrl, float maxWidth, Font placeholderFont) {
        try {
            byte[] imageBytes = fetchImageBytes(imageUrl);
            Image img = Image.getInstance(imageBytes);
            if (img.getWidth() > maxWidth) {
                float ratio = maxWidth / img.getWidth();
                img.scaleAbsolute(maxWidth, img.getHeight() * ratio);
            }
            document.add(img);
            document.add(new Paragraph(" ", new Font(placeholderFont.getBaseFont(), 6)));
        } catch (Exception e) {
            log.debug("PDF嵌入图片失败: {} — {}", imageUrl, e.getMessage());
            try {
                document.add(new Paragraph("[图片加载失败: " + e.getMessage() + "]", placeholderFont));
            } catch (DocumentException ignored) {}
        }
    }

    @Tool(description = "将恋爱分析报告或约会方案等内容导出为PDF文件。返回可直接下载的链接")
    public String exportPdf(
            @ToolParam(description = "PDF标题") String title,
            @ToolParam(description = "要导出的文本内容") String content) {
        try {
            byte[] pdfBytes = generatePdfBytes(title, content);
            String filename = "report-" + System.currentTimeMillis() + ".pdf";
            Path file = EXPORT_DIR.resolve(filename);
            Files.write(file, pdfBytes);

            log.info("PDF 导出成功: {} ({} KB)", filename, Files.size(file) / 1024);
            return "PDF 已成功导出！\n[点击下载 PDF](/api/pdf/" + filename + ")";
        } catch (Exception e) {
            log.error("PDF 导出失败", e);
            return "PDF 导出失败: " + e.getMessage();
        }
    }

    public String listExports() {
        File[] files = EXPORT_DIR.toFile().listFiles((d, n) -> n.endsWith(".pdf"));
        if (files == null || files.length == 0) return "暂无导出文件";
        StringBuilder sb = new StringBuilder("已导出的 PDF 文件：\n");
        for (File f : files) {
            sb.append("  [").append(f.getName()).append("](/api/pdf/").append(f.getName())
                    .append(") (").append(f.length() / 1024).append(" KB)\n");
        }
        return sb.toString();
    }
}
