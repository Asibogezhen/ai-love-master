package com.lovemaster.advisor;

import com.lovemaster.dto.ReActTrace;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.MessageType;

public class ReActAdvisor implements CallAdvisor {

    private static final Logger log = LoggerFactory.getLogger(ReActAdvisor.class);

    private final ReActTrace trace = new ReActTrace();
    private boolean firstCall = true;

    public ReActTrace getTrace() { return trace; }

    @Override
    public String getName() { return "react"; }

    @Override
    public int getOrder() { return 0; }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        if (firstCall) {
            var instructions = request.prompt().getInstructions();
            if (!instructions.isEmpty()) {
                trace.setUserQuestion(instructions.getLast().getText());
            }
            firstCall = false;
        } else {
            // Subsequent call: extract tool results from TOOL messages in the prompt
            for (var msg : request.prompt().getInstructions()) {
                if (msg.getMessageType() == MessageType.TOOL) {
                    trace.addObservation(msg.getText());
                }
            }
        }

        long start = System.currentTimeMillis();
        ChatClientResponse response = chain.nextCall(request);
        long elapsed = System.currentTimeMillis() - start;

        // Extract tool calls (actions) or final answer from model response
        var results = response.chatResponse().getResults();
        for (var gen : results) {
            var toolCalls = gen.getOutput().getToolCalls();
            if (toolCalls != null && !toolCalls.isEmpty()) {
                for (var tc : toolCalls) {
                    log.info("[ReAct]  调用: {} | args={}", tc.name(), tc.arguments());
                    trace.addAction(tc.name(), tc.arguments());
                }
            }
        }

        String text = response.chatResponse().getResult().getOutput().getText();
        if (text != null && !text.isEmpty()) {
            log.info("[ReAct]  回答: {}ms | {}",
                    elapsed, text.length() > 100 ? text.substring(0, 100) + "..." : text);
            trace.setFinalAnswer(text);
        }

        return response;
    }
}
