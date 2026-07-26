export interface ChatMessage {
  id: string
  role: 'user' | 'assistant' | 'system'
  type: 'text' | 'tool-call' | 'react-trace' | 'report-card' | 'dating-plan' | 'image' | 'system'
  content: string
  timestamp: number
  status?: 'sending' | 'sent' | 'error'
  provider?: 'dashscope' | 'ollama'
  imageUrl?: string
  // 工具调用相关
  tools?: ToolInvocation[]
  // ReAct 相关
  reactSteps?: ReActStep[]
  reactFinalAnswer?: string
  // 报告相关
  report?: LoveReport
}

export interface ToolInvocation {
  toolName: string
  toolLabel: string
  icon: string
  args: string
  status: 'running' | 'done' | 'error'
  result?: string
}

export interface ReActStep {
  stepNumber: number
  toolName: string
  toolArgs: string
  result: string
}

export interface LoveReport {
  emotionalState: string
  relationshipStage: string
  strengths: string[]
  risks: string[]
  suggestions: string[]
  score: number
  summary: string
}
