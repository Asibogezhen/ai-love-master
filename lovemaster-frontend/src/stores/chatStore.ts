import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { ChatMessage } from '@/types/message'
import type { Provider } from '@/api/chat'
import { sendMessage as apiSendMessage, analyzeChatRecord, clearSession as apiClearSession } from '@/api/chat'

export interface ChatSession {
  id: string
  title: string
  lastMessage: string
  updatedAt: number
  messageCount: number
}

function genId() { return Date.now().toString(36) + Math.random().toString(36).slice(2, 8) }

function loadSessions(): ChatSession[] {
  try {
    const raw = localStorage.getItem('lovemaster-sessions')
    return raw ? JSON.parse(raw) : []
  } catch { return [] }
}

function persistSessions(sessions: ChatSession[]) {
  try { localStorage.setItem('lovemaster-sessions', JSON.stringify(sessions)) } catch { /* ignore */ }
}

function loadMessages(sessionId: string): ChatMessage[] {
  try {
    const raw = localStorage.getItem('lovemaster-msgs-' + sessionId)
    return raw ? JSON.parse(raw) : []
  } catch { return [] }
}

function persistMessages(sessionId: string, msgs: ChatMessage[]) {
  try {
    const recent = msgs.slice(-200)
    localStorage.setItem('lovemaster-msgs-' + sessionId, JSON.stringify(recent))
  } catch { /* ignore */ }
}

export const useChatStore = defineStore('chat', () => {
  // Session management
  const sessions = ref<ChatSession[]>(loadSessions())
  const currentSessionId = ref<string>(localStorage.getItem('chat-current-session') || '')

  // Current session messages
  const messages = ref<ChatMessage[]>(
    currentSessionId.value ? loadMessages(currentSessionId.value) : []
  )

  const isStreaming = ref(false)
  const provider = ref<Provider>((localStorage.getItem('chat-provider') as Provider) || 'dashscope')

  // Computed
  const currentSession = computed(() =>
    sessions.value.find(s => s.id === currentSessionId.value)
  )

  function setProvider(p: Provider) {
    provider.value = p
    localStorage.setItem('chat-provider', p)
  }

  function extractSessionId(text: string): string | null {
    const match = text.match(/\[session:(\w+)\]/)
    return match ? match[1] : null
  }

  function parseResponse(text: string): { cleanText: string; type: ChatMessage['type'] } {
    if (text.includes('##  ReAct 推理过程') || text.includes('## ReAct 推理过程')) {
      return { cleanText: text, type: 'react-trace' }
    }
    return { cleanText: text, type: 'text' }
  }

  function ensureSession() {
    if (!currentSessionId.value) {
      currentSessionId.value = genId()
      localStorage.setItem('chat-current-session', currentSessionId.value)
    }
  }

  function updateSessionMeta(content: string) {
    const sid = currentSessionId.value
    if (!sid) return
    const existing = sessions.value.find(s => s.id === sid)
    const title = existing?.title || content.slice(0, 30) + (content.length > 30 ? '...' : '')
    const entry: ChatSession = {
      id: sid,
      title,
      lastMessage: content.slice(0, 50),
      updatedAt: Date.now(),
      messageCount: messages.value.length
    }
    sessions.value = [
      entry,
      ...sessions.value.filter(s => s.id !== sid)
    ]
    persistSessions(sessions.value)
  }

  // AbortController 用于消息撤回
  let abortController: AbortController | null = null

  /** 撤回最后一条用户消息，取消正在进行的API请求 */
  function recallLastMessage() {
    if (!isStreaming.value) return
    // 取消 API 请求
    if (abortController) {
      abortController.abort()
      abortController = null
    }
    // 找到并移除最后一条用户消息（不包括系统错误消息）
    const lastUserIdx = findLastUserMsgIndex()
    if (lastUserIdx >= 0) {
      messages.value.splice(lastUserIdx, 1)
      persistMessages(currentSessionId.value, messages.value)
      updateSessionMeta(messages.value.length > 0
        ? messages.value[messages.value.length - 1].content.slice(0, 50)
        : '')
    }
    isStreaming.value = false
  }

  // 各快捷操作对应的隐藏指令（不显示在聊天中，AI 据此主动发起对话）
  const ACTION_INSTRUCTIONS: Record<string, string> = {
    chat: '用户点击了「聊聊心事」功能。请**主动发起对话**，用温暖、共情的语气邀请用户分享最近的感情状态或心事。不要说"用户"二字，直接像知心朋友一样自然开场。例如："嗨～最近怎么样？工作上、感情上有什么想聊聊的吗？我在这儿呢。"',
    dating: '用户点击了「策划约会」功能。请**主动发起对话**，告诉用户你可以帮他策划一个专属浪漫约会，然后依次询问：在哪个城市约会、喜欢什么风格（文艺/美食/户外等）、预算大概多少。每次只问一个问题，引导用户逐步回答。',
    analyze: '用户点击了「分析聊天记录」功能。请**主动发起对话**，告诉用户可以上传聊天记录截图（微信、QQ等），你会仔细分析双方的聊天内容、沟通模式、关系状态，并给出具体的改善建议和话术示范。邀请用户上传截图。',
  }

  /** 快捷操作触发：发送隐藏指令给 AI，AI 主动发起对话（用户消息不出现在聊天中） */
  async function triggerAction(actionType: string) {
    const instruction = ACTION_INSTRUCTIONS[actionType]
    if (!instruction) return
    ensureSession()
    const sendSessionId = currentSessionId.value

    isStreaming.value = true
    abortController = new AbortController()
    const signal = abortController.signal

    try {
      const raw = await apiSendMessage(provider.value, instruction, sendSessionId, signal)

      const sid = extractSessionId(raw)
      const effectiveSessionId = sid || sendSessionId

      if (sid && sendSessionId !== sid) {
        const existing = sessions.value.find(s => s.id === sendSessionId)
        if (existing) {
          existing.id = sid
          persistSessions(sessions.value)
        }
        if (currentSessionId.value === sendSessionId) {
          currentSessionId.value = sid
          localStorage.setItem('chat-current-session', sid)
        }
      }

      const providerMatch = raw.match(/\[provider:(\w+)\]/)
      const msgProvider = providerMatch ? (providerMatch[1] as 'dashscope' | 'ollama') : undefined

      const cleanText = raw.replace(/\[session:\w+\]\s*/, '').replace(/\[provider:\w+\]\s*/, '')
      const { type } = parseResponse(cleanText)

      const aiMsg: ChatMessage = {
        id: genId(), role: 'assistant', type,
        content: cleanText, timestamp: Date.now(), provider: msgProvider
      }

      if (currentSessionId.value !== sendSessionId) {
        const targetMsgs = loadMessages(effectiveSessionId)
        targetMsgs.push(aiMsg)
        persistMessages(effectiveSessionId, targetMsgs)
        updateSessionMetaFor(cleanText.slice(0, 50), effectiveSessionId)
      } else {
        messages.value.push(aiMsg)
        persistMessages(effectiveSessionId, messages.value)
        updateSessionMeta(cleanText.slice(0, 50))
      }
    } catch (e: any) {
      if (e?.name === 'CanceledError' || e?.code === 'ERR_CANCELED') return
      const errMsg: ChatMessage = {
        id: genId(), role: 'system', type: 'system',
        content: '错误: ' + (e?.response?.data?.message || e.message || '请求失败'),
        timestamp: Date.now()
      }
      messages.value.push(errMsg)
    } finally {
      isStreaming.value = false
      abortController = null
    }
  }

  function findLastUserMsgIndex(): number {
    for (let i = messages.value.length - 1; i >= 0; i--) {
      if (messages.value[i].role === 'user') return i
    }
    return -1
  }

  async function send(message: string, image?: File) {
    if (!message.trim() && !image) return
    ensureSession()

    // 捕获发送时的会话 ID，防止异步期间用户切换会话导致回复串位
    const sendSessionId = currentSessionId.value

    const imageUrl = image ? URL.createObjectURL(image) : undefined
    const userMsgId = genId()
    const userMsg: ChatMessage = {
      id: userMsgId, role: 'user', type: image ? 'image' : 'text',
      content: message, timestamp: Date.now(), status: 'sending', imageUrl
    }
    messages.value.push(userMsg)
    updateSessionMeta(message)

    // 创建新的 AbortController
    abortController = new AbortController()
    const signal = abortController.signal

    isStreaming.value = true
    try {
      let raw: string
      if (image) {
        raw = await analyzeChatRecord(message || '请帮我分析这张聊天记录截图', image, signal)
      } else {
        raw = await apiSendMessage(provider.value, message, sendSessionId, signal)
      }

      // 标记用户消息为已发送
      const sentUserMsg = messages.value.find(m => m.id === userMsgId)
      if (sentUserMsg) sentUserMsg.status = 'sent'

      const sid = extractSessionId(raw)
      const effectiveSessionId = sid || sendSessionId

      if (sid && sendSessionId !== sid) {
        const existing = sessions.value.find(s => s.id === sendSessionId)
        if (existing) {
          existing.id = sid
          persistSessions(sessions.value)
        }
        if (currentSessionId.value === sendSessionId) {
          currentSessionId.value = sid
          localStorage.setItem('chat-current-session', sid)
        }
      }

      const providerMatch = raw.match(/\[provider:(\w+)\]/)
      const msgProvider = providerMatch ? (providerMatch[1] as 'dashscope' | 'ollama') : undefined

      const cleanText = raw.replace(/\[session:\w+\]\s*/, '').replace(/\[provider:\w+\]\s*/, '')
      const { type } = parseResponse(cleanText)

      const aiMsg: ChatMessage = {
        id: genId(), role: 'assistant', type,
        content: cleanText, timestamp: Date.now(), provider: msgProvider
      }

      if (currentSessionId.value !== sendSessionId) {
        const targetMsgs = loadMessages(effectiveSessionId)
        targetMsgs.push(aiMsg)
        persistMessages(effectiveSessionId, targetMsgs)
        updateSessionMetaFor(cleanText.slice(0, 50), effectiveSessionId)
      } else {
        messages.value.push(aiMsg)
        persistMessages(effectiveSessionId, messages.value)
        updateSessionMeta(cleanText.slice(0, 50))
      }
    } catch (e: any) {
      // 用户主动撤回不显示错误
      if (e?.name === 'CanceledError' || e?.code === 'ERR_CANCELED') {
        return
      }
      const errMsg: ChatMessage = {
        id: genId(), role: 'system', type: 'system',
        content: '错误: ' + (e?.response?.data?.message || e.message || '请求失败'),
        timestamp: Date.now()
      }
      if (currentSessionId.value !== sendSessionId) {
        const targetMsgs = loadMessages(sendSessionId)
        targetMsgs.push(errMsg)
        persistMessages(sendSessionId, targetMsgs)
      } else {
        messages.value.push(errMsg)
        persistMessages(sendSessionId, messages.value)
      }
    } finally {
      isStreaming.value = false
      abortController = null
    }
  }

  function updateSessionMetaFor(content: string, sessionId: string) {
    const existing = sessions.value.find(s => s.id === sessionId)
    const title = existing?.title || content.slice(0, 30) + (content.length > 30 ? '...' : '')
    const msgs = loadMessages(sessionId)
    const entry: ChatSession = {
      id: sessionId,
      title,
      lastMessage: content.slice(0, 50),
      updatedAt: Date.now(),
      messageCount: msgs.length
    }
    sessions.value = [
      entry,
      ...sessions.value.filter(s => s.id !== sessionId)
    ]
    persistSessions(sessions.value)
  }

  async function clearSession() {
    if (currentSessionId.value) {
      try { await apiClearSession(currentSessionId.value) } catch { /* ignore */ }
      localStorage.removeItem('lovemaster-msgs-' + currentSessionId.value)
      sessions.value = sessions.value.filter(s => s.id !== currentSessionId.value)
      persistSessions(sessions.value)
    }
    currentSessionId.value = ''
    messages.value = []
    localStorage.removeItem('chat-current-session')
  }

  function newSession() {
    // Save current session messages before switching
    if (currentSessionId.value && messages.value.length > 0) {
      persistMessages(currentSessionId.value, messages.value)
    }
    currentSessionId.value = ''
    messages.value = []
    localStorage.removeItem('chat-current-session')
  }

  function switchSession(sessionId: string) {
    if (sessionId === currentSessionId.value) return
    // Save current session
    if (currentSessionId.value && messages.value.length > 0) {
      persistMessages(currentSessionId.value, messages.value)
    }
    // Load target session
    currentSessionId.value = sessionId
    messages.value = loadMessages(sessionId)
    localStorage.setItem('chat-current-session', sessionId)
  }

  function deleteSession(sessionId: string) {
    localStorage.removeItem('lovemaster-msgs-' + sessionId)
    sessions.value = sessions.value.filter(s => s.id !== sessionId)
    persistSessions(sessions.value)
    if (currentSessionId.value === sessionId) {
      currentSessionId.value = ''
      messages.value = []
      localStorage.removeItem('chat-current-session')
    }
  }

  return {
    sessions, currentSessionId, messages, isStreaming, provider, currentSession,
    setProvider, send, triggerAction, recallLastMessage, clearSession, newSession, switchSession, deleteSession
  }
})
