package com.lovemaster.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class KnowledgeInitRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeInitRunner.class);

    private final VectorStore vectorStore;

    public KnowledgeInitRunner(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Resource[] resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath:knowledge/*.md");

        if (resources.length == 0) {
            log.warn("未找到知识库文件 (classpath:knowledge/*.md)，跳过 RAG 初始化");
            return;
        }

        TokenTextSplitter splitter = TokenTextSplitter.builder()
                .withChunkSize(500)
                .withMinChunkSizeChars(50)
                .withKeepSeparator(false)
                .build();

        List<Document> allDocs = new ArrayList<>();
        for (Resource resource : resources) {
            String filename = resource.getFilename();
            String content = resource.getContentAsString(StandardCharsets.UTF_8);
            if (content.isBlank()) continue;

            List<Document> chunks = splitter.apply(List.of(new Document(content, Map.of("source", filename))));
            allDocs.addAll(chunks);
            log.info("已切分 [{}]: {} 个片段", filename, chunks.size());
        }

        int batchSize = 5;
        for (int i = 0; i < allDocs.size(); i += batchSize) {
            int end = Math.min(i + batchSize, allDocs.size());
            List<Document> batch = allDocs.subList(i, end);
            vectorStore.add(batch);
            log.info("已入库批次 {}/{} ({} 个片段)", (i / batchSize) + 1,
                    (allDocs.size() + batchSize - 1) / batchSize, batch.size());
        }
        log.info("RAG 知识库初始化完成，共入库 {} 个知识片段", allDocs.size());
    }
}
