<script setup lang="ts">
import { useChatStore } from '@/stores/chatStore'

defineProps<{ open: boolean }>()
const emit = defineEmits<{
  toggle: []
  startAssessment: []
}>()

const chatStore = useChatStore()

function formatTime(ts: number): string {
  const d = new Date(ts)
  const now = new Date()
  const diff = now.getTime() - d.getTime()
  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return Math.floor(diff / 60000) + '分钟前'
  if (diff < 86400000) return Math.floor(diff / 3600000) + '小时前'
  if (diff < 604800000) return Math.floor(diff / 86400000) + '天前'
  return d.toLocaleDateString('zh-CN')
}
</script>

<template>
  <aside :class="[
    'flex flex-col bg-warm-800 text-warm-200 transition-all duration-300 overflow-hidden',
    open ? 'w-60' : 'w-0 md:w-14'
  ]">
    <!-- Header -->
    <div class="p-4 flex items-center justify-between shrink-0">
      <span v-show="open" class="font-semibold text-white text-lg">💝 恋爱大师</span>
      <button @click="emit('toggle')" class="text-warm-400 hover:text-white transition-colors p-1" title="收起侧边栏">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
      </button>
    </div>

    <!-- New Chat Button -->
    <div class="px-3 pb-3">
      <button @click="chatStore.newSession()"
        class="w-full flex items-center gap-2 px-3 py-2 text-sm text-white bg-brand-500 hover:bg-brand-600 rounded-lg transition-colors">
        <span class="text-lg leading-none">+</span><span v-show="open">新对话</span>
      </button>
    </div>

    <!-- Session List -->
    <div class="flex-1 overflow-y-auto px-3" v-show="open">
      <div v-if="chatStore.sessions.length === 0" class="text-xs text-warm-500 text-center py-6">
        暂无历史对话
      </div>
      <div v-for="s in chatStore.sessions" :key="s.id" class="mb-1">
        <div
          @click="chatStore.switchSession(s.id)"
          :class="[
            'group flex items-start gap-2 px-3 py-2.5 rounded-lg cursor-pointer transition-colors',
            chatStore.currentSessionId === s.id
              ? 'bg-warm-700 text-white'
              : 'text-warm-300 hover:bg-warm-700/60 hover:text-warm-100'
          ]"
        >
          <span class="shrink-0 mt-0.5 text-xs">{{ chatStore.currentSessionId === s.id ? '💬' : '📝' }}</span>
          <div class="flex-1 min-w-0">
            <div class="text-sm truncate">{{ s.title }}</div>
            <div class="flex items-center gap-1.5 mt-0.5">
              <span class="text-[10px] text-warm-500">{{ formatTime(s.updatedAt) }}</span>
              <span class="text-[10px] text-warm-600">{{ s.messageCount }}条</span>
            </div>
          </div>
          <button
            @click.stop="chatStore.deleteSession(s.id)"
            class="opacity-0 group-hover:opacity-100 text-warm-500 hover:text-red-400 transition-all shrink-0 p-0.5"
            title="删除对话"
          >
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 01-2 2H7a2 2 0 01-2-2V6m3 0V4a2 2 0 012-2h4a2 2 0 012 2v2"/></svg>
          </button>
        </div>
      </div>
    </div>

    <!-- Bottom Actions -->
    <div class="px-3 pb-4 shrink-0" v-show="open">
      <button @click="emit('startAssessment')"
        class="w-full flex items-center gap-2 px-3 py-2 text-sm text-warm-300 hover:text-white hover:bg-warm-700 rounded-lg transition-colors">
        📝 恋爱测评
      </button>
      <button @click="chatStore.clearSession()" :disabled="!chatStore.currentSessionId"
        class="w-full flex items-center gap-2 px-3 py-2 text-sm text-warm-300 hover:text-white hover:bg-warm-700 rounded-lg transition-colors disabled:opacity-40 disabled:cursor-not-allowed">
        🗑️ 清除当前对话
      </button>
    </div>

    <!-- MCP Status (bottom) -->
    <div class="px-3 pb-4 shrink-0" v-show="open">
      <div class="flex items-center gap-1.5 px-3 py-1 text-xs text-green-400">
        <span class="w-1.5 h-1.5 bg-green-400 rounded-full"></span> MCP 在线
      </div>
    </div>
  </aside>
</template>
