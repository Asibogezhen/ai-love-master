package com.lovemaster.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.lovemaster.dto.AssessmentReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@Service
public class AssessmentStore {

    private static final Logger log = LoggerFactory.getLogger(AssessmentStore.class);
    private static final Path DIR = Path.of("./lovemaster-data/assessments");
    private final ObjectMapper mapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    public AssessmentStore() {
        try {
            Files.createDirectories(DIR);
        } catch (IOException e) {
            log.error("无法创建评估报告目录: {}", DIR, e);
        }
    }

    public void save(AssessmentReport report) {
        try {
            mapper.writeValue(DIR.resolve(report.id() + ".json").toFile(), report);
        } catch (IOException e) {
            throw new RuntimeException("保存报告失败", e);
        }
    }

    public AssessmentReport load(String id) {
        try {
            return mapper.readValue(DIR.resolve(id + ".json").toFile(), AssessmentReport.class);
        } catch (IOException e) {
            throw new RuntimeException("报告不存在: " + id);
        }
    }

    public List<AssessmentReport> list() {
        File[] files = DIR.toFile().listFiles((d, name) -> name.endsWith(".json"));
        if (files == null) return List.of();
        return Arrays.stream(files)
                .sorted(Comparator.comparingLong(File::lastModified).reversed())
                .map(f -> {
                    try {
                        return mapper.readValue(f, AssessmentReport.class);
                    } catch (IOException e) {
                        return null;
                    }
                })
                .filter(r -> r != null)
                .toList();
    }

    public boolean delete(String id) {
        try {
            return Files.deleteIfExists(DIR.resolve(id + ".json"));
        } catch (IOException e) {
            return false;
        }
    }
}
