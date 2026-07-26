package com.lovemaster.dto;

import java.util.ArrayList;
import java.util.List;

public class ReActTrace {

    private String userQuestion;
    private final List<Step> steps = new ArrayList<>();
    private String finalAnswer;

    public String getUserQuestion() { return userQuestion; }
    public void setUserQuestion(String userQuestion) { this.userQuestion = userQuestion; }

    public List<Step> getSteps() { return steps; }
    public void addAction(String toolName, String toolArgs) {
        steps.add(new Step("action", toolName, toolArgs, null));
    }
    public void addObservation(String result) {
        if (!steps.isEmpty()) {
            steps.get(steps.size() - 1).setResult(result);
        }
    }

    public String getFinalAnswer() { return finalAnswer; }
    public void setFinalAnswer(String finalAnswer) { this.finalAnswer = finalAnswer; }

    public boolean hasToolCalls() {
        return steps.stream().anyMatch(s -> "action".equals(s.type));
    }

    public String toDisplayText() {
        StringBuilder sb = new StringBuilder();
        sb.append("##  ReAct 推理过程\n\n");
        sb.append("**用户提问:** ").append(userQuestion).append("\n\n");

        int stepNum = 1;
        for (Step step : steps) {
            if ("action".equals(step.type)) {
                sb.append("**步骤 ").append(stepNum).append(" -  调用工具:**\n");
                sb.append("- 工具: `").append(step.toolName).append("`\n");
                sb.append("- 参数: `").append(step.toolArgs).append("`\n");
                if (step.result != null) {
                    sb.append("\n**步骤 ").append(stepNum).append(" -  工具返回:**\n");
                    String result = step.result.length() > 500
                            ? step.result.substring(0, 500) + "..." : step.result;
                    sb.append(result).append("\n");
                }
                sb.append("\n");
                stepNum++;
            }
        }

        if (finalAnswer != null) {
            sb.append("---\n\n");
            sb.append("** 最终回答:**\n\n");
            sb.append(finalAnswer);
        }

        return sb.toString();
    }

    public static class Step {
        private final String type;     // "action"
        private final String toolName;
        private final String toolArgs;
        private String result;

        Step(String type, String toolName, String toolArgs, String result) {
            this.type = type;
            this.toolName = toolName;
            this.toolArgs = toolArgs;
            this.result = result;
        }

        public String getType() { return type; }
        public String getToolName() { return toolName; }
        public String getToolArgs() { return toolArgs; }
        public String getResult() { return result; }
        public void setResult(String result) { this.result = result; }
    }
}
