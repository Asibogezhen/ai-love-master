<script setup lang="ts">
import { useChatStore } from '@/stores/chatStore'
import type { Provider } from '@/api/chat'

const chatStore = useChatStore()
const providers: { key: Provider; label: string; emoji: string; desc: string }[] = [
  { key: 'ollama', label: '本地模型', emoji: '🏠', desc: 'Ollama 本地运行，隐私安全' },
  { key: 'dashscope', label: '云端 AI', emoji: '☁️', desc: '百炼 API，能力更强' },
]
</script>

<template>
  <div class="flex items-center justify-between px-4 py-2.5 border-b border-warm-200 bg-white/80 backdrop-blur-sm">
    <div class="flex items-center gap-3">
      <span class="text-lg">💝</span>
      <span class="font-semibold text-warm-800">AI 恋爱大师</span>
    </div>
    <div class="flex items-center gap-2">
      <span class="text-xs text-warm-400 hidden sm:inline">自动融合知识库 + 工具</span>
      <div class="flex bg-warm-100 rounded-lg p-0.5">
        <button
          v-for="p in providers" :key="p.key"
          @click="chatStore.setProvider(p.key)"
          :class="[
            'px-3 py-1.5 text-xs rounded-md transition-all flex items-center gap-1',
            chatStore.provider === p.key
              ? 'bg-white text-brand-600 shadow-sm font-medium'
              : 'text-warm-500 hover:text-warm-700'
          ]"
          :title="p.desc"
        ><span>{{ p.emoji }}</span>{{ p.label }}</button>
      </div>
    </div>
  </div>
</template>
