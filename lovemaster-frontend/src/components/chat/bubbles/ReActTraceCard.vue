<script setup lang="ts">
import { ref } from 'vue'
import type { ChatMessage } from '@/types/message'

defineProps<{ message: ChatMessage }>()

const expanded = ref(false)
</script>

<template>
  <div class="flex justify-start">
    <div class="max-w-[90%] rounded-xl border border-purple-200 bg-purple-50/50 overflow-hidden">
      <button
        @click="expanded = !expanded"
        class="w-full flex items-center justify-between px-4 py-3 text-sm font-medium text-purple-700 hover:bg-purple-100/50 transition-colors"
      >
        <span class="flex items-center gap-2">🧠 Agent 推理过程</span>
        <span class="text-xs text-purple-400">{{ expanded ? '收起 ▲' : '展开 ▼' }}</span>
      </button>
      <div v-show="expanded" class="px-4 pb-3">
        <div class="markdown-body text-sm text-warm-700 prose-sm" v-html="message.content
          .replace(/##\s*🧠?\s*ReAct\s*推理过程\s*/g, '')
          .replace(/---/g, '')
        "></div>
      </div>
      <div class="px-4 pb-3 text-sm text-warm-800" v-if="!expanded">
        {{ message.content.split('** 最终回答:**').pop()?.trim().slice(0, 150) || '(展开查看推理过程)' }}...
      </div>
    </div>
  </div>
</template>
