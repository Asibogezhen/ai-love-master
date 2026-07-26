package com.lovemaster.controller;

import com.lovemaster.tools.PdfExportTools;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@Tag(name = "文件服务", description = "图片和 PDF 下载")
@RestController
@RequestMapping("/api")
public class FileController {

    private static final Path IMAGE_DIR = Path.of("./lovemaster-data/images");
    private static final Path EXPORT_DIR = Path.of("./lovemaster-data/exports");

    private final PdfExportTools pdfExportTools;

    public FileController(PdfExportTools pdfExportTools) {
        this.pdfExportTools = pdfExportTools;
    }

    @Operation(summary = "下载图片")
    @GetMapping("/images/{name}")
    public ResponseEntity<Resource> getImage(@PathVariable String name) {
        Path file = IMAGE_DIR.resolve(name).normalize();
        if (!file.startsWith(IMAGE_DIR) || !Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new FileSystemResource(file);
        String contentType = "image/jpeg";
        if (name.endsWith(".png")) contentType = "image/png";
        else if (name.endsWith(".gif")) contentType = "image/gif";
        else if (name.endsWith(".webp")) contentType = "image/webp";

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + name + "\"")
                .body(resource);
    }

    @Operation(summary = "下载 PDF")
    @GetMapping("/pdf/{name}")
    public ResponseEntity<Resource> getPdf(@PathVariable String name) {
        Path file = EXPORT_DIR.resolve(name).normalize();
        if (!file.startsWith(EXPORT_DIR) || !Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .body(resource);
    }

    @Operation(summary = "按需导出PDF（浏览器弹下载对话框，用户自选保存路径）")
    @PostMapping("/pdf/export")
    public ResponseEntity<Resource> exportPdf(@RequestBody Map<String, String> body) {
        String title = body.getOrDefault("title", "恋爱大师报告");
        String content = body.getOrDefault("content", "");
        if (content.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        try {
            byte[] pdfBytes = pdfExportTools.generatePdfBytes(title, content);
            ByteArrayResource resource = new ByteArrayResource(pdfBytes);
            String filename = "lovemaster-" + System.currentTimeMillis() + ".pdf";
            String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8)
                    .replace("+", "%20");
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + filename + "\"; filename*=UTF-8''" + encoded)
                    .contentLength(pdfBytes.length)
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
