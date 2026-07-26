package com.lovemaster.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

public class LoggerAdvisor implements CallAdvisor {

    private static final Logger log = LoggerFactory.getLogger(LoggerAdvisor.class);

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        var opts = request.prompt().getOptions();
        if (opts instanceof ToolCallingChatOptions toolOpts) {
            var cbs = toolOpts.getToolCallbacks();
            log.info("[AI 工具] toolCallbacks数量={}, toolNames={}",
                    cbs.size(), toolOpts.getToolNames());
            for (var cb : cbs) {
                var def = cb.getToolDefinition();
                log.info("[AI 工具] 已注册: {} - {}", def.name(), def.description());
            }
        } else {
            log.info("[AI 工具] 当前options不是ToolCallingChatOptions，实际类型: {}",
                    opts != null ? opts.getClass().getName() : "null");
        }

        String userMsg = request.prompt().getInstructions().getLast().getText();
        log.info("[AI 请求] {}", userMsg.length() > 200 ? userMsg.substring(0, 200) + "..." : userMsg);
        long start = System.currentTimeMillis();
        ChatClientResponse response = chain.nextCall(request);
        long elapsed = System.currentTimeMillis() - start;

        // 检查是否有工具调用返回
        var generations = response.chatResponse().getResults();
        for (var gen : generations) {
            var toolCalls = gen.getOutput().getToolCalls();
            if (toolCalls != null && !toolCalls.isEmpty()) {
                log.info("[AI 工具调用请求] 模型请求调用 {} 个工具", toolCalls.size());
                for (var tc : toolCalls) {
                    log.info("[AI 工具调用] name={}, id={}, args={}",
                            tc.name(), tc.id(), tc.arguments());
                }
            }
        }

        String reply = response.chatResponse().getResult().getOutput().getText();
        log.info("[AI 响应] {}ms | {}", elapsed,
                reply != null && reply.length() > 200 ? reply.substring(0, 200) + "..." : reply);
        return response;
    }

    @Override
    public String getName() {
        return "logger";
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
