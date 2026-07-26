<script setup lang="ts">
import type { ChatMessage } from '@/types/message'

defineProps<{ message: ChatMessage }>()

const toolIcons: Record<string, string> = {
  searchWeb: '🔍', getWeather: '🌤️', fetchContent: '📄',
  generateDatingPlan: '💝', exportPdf: '📑', daysBetween: '📅'
}
</script>

<template>
  <div class="flex justify-start">
    <div class="max-w-[85%] rounded-xl border border-blue-200 bg-blue-50/50 px-4 py-3">
      <div class="flex items-center gap-2 text-sm font-medium text-blue-700 mb-2">🔧 工具调用</div>
      <div class="space-y-1.5">
        <div v-for="t in (message.tools || [])" :key="t.toolName"
          class="flex items-center gap-2 text-xs">
          <span>{{ toolIcons[t.toolName] || '🔌' }}</span>
          <span class="font-medium text-warm-700">{{ t.toolLabel || t.toolName }}</span>
          <span class="text-warm-400">{{ t.args }}</span>
          <span v-if="t.status === 'done'" class="text-green-500">✓</span>
          <span v-else-if="t.status === 'error'" class="text-red-500">✗</span>
          <span v-else class="text-blue-400 animate-pulse">...</span>
        </div>
      </div>
      <div v-if="!message.tools?.length" class="text-xs text-warm-500">{{ message.content }}</div>
    </div>
  </div>
</template>
