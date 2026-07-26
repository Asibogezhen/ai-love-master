<script setup lang="ts">
import { ref } from 'vue'
import type { ChatMessage } from '@/types/message'
import TextBubble from './bubbles/TextBubble.vue'
import ReActTraceCard from './bubbles/ReActTraceCard.vue'
import ToolCallCard from './bubbles/ToolCallCard.vue'
import ReportCard from './bubbles/ReportCard.vue'
import DatingPlanCard from './bubbles/DatingPlanCard.vue'
import SystemNotice from './bubbles/SystemNotice.vue'

defineProps<{ messages: ChatMessage[] }>()

const containerRef = ref<HTMLElement | null>(null)

function scrollToBottom() {
  let el = containerRef.value?.parentElement ?? null
  while (el) {
    const s = getComputedStyle(el)
    if (s.overflowY === 'auto' || s.overflowY === 'scroll' || s.overflowY === 'overlay') {
      el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' })
      return
    }
    el = el.parentElement
  }
}

defineExpose({ scrollToBottom })
</script>

<template>
  <div ref="containerRef" class="space-y-4 py-2">
    <template v-for="msg in messages" :key="msg.id">
      <SystemNotice v-if="msg.type === 'system'" :message="msg" />
      <ReActTraceCard v-else-if="msg.type === 'react-trace'" :message="msg" />
      <ReportCard v-else-if="msg.type === 'report-card'" :message="msg" />
      <DatingPlanCard v-else-if="msg.type === 'dating-plan'" :message="msg" />
      <ToolCallCard v-else-if="msg.type === 'tool-call'" :message="msg" />
      <TextBubble v-else :message="msg" />
    </template>
  </div>
</template>
