<script setup lang="ts">
import type { ChatMessage } from '@/types/message'

defineProps<{ message: ChatMessage }>()

function scoreColor(s: number): string {
  if (s >= 80) return 'text-green-500'
  if (s >= 60) return 'text-amber-500'
  return 'text-red-500'
}
</script>

<template>
  <div class="flex justify-start">
    <div class="max-w-[85%] rounded-xl border border-warm-200 bg-white shadow-sm overflow-hidden">
      <div class="px-4 py-3 bg-gradient-to-r from-brand-50 to-purple-50 border-b border-warm-100">
        <div class="flex items-center gap-3">
          <span class="text-2xl">📊</span>
          <div>
            <div class="text-sm font-semibold text-warm-800">恋爱关系分析报告</div>
            <div class="text-xs text-warm-500">AI 综合分析</div>
          </div>
        </div>
      </div>
      <div class="px-4 py-3 space-y-3">
        <div class="flex items-center gap-4">
          <div :class="['text-3xl font-bold', scoreColor(message.report?.score || 0)]">
            {{ message.report?.score || '--' }}
          </div>
          <div>
            <div class="text-xs text-warm-400">综合评分 /100</div>
            <span class="inline-block mt-0.5 px-2 py-0.5 text-xs rounded-full bg-brand-100 text-brand-700">
              {{ message.report?.relationshipStage || '--' }}
            </span>
          </div>
        </div>
        <div v-if="message.report?.emotionalState" class="text-sm text-warm-600">{{ message.report.emotionalState }}</div>
        <div v-if="message.report?.strengths?.length" class="text-xs text-warm-600">
          💚 优势: {{ message.report.strengths.slice(0, 2).join('；') }}
        </div>
        <div v-if="message.report?.suggestions?.length" class="text-xs text-warm-600">
          💡 建议: {{ message.report.suggestions.slice(0, 2).join('；') }}
        </div>
        <div v-if="message.report?.summary" class="text-xs text-warm-500 italic">"{{ message.report.summary }}"</div>
      </div>
    </div>
  </div>
</template>
