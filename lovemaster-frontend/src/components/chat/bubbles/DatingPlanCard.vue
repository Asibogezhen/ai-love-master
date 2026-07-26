<script setup lang="ts">
import type { ChatMessage } from '@/types/message'

defineProps<{ message: ChatMessage }>()
</script>

<template>
  <div class="flex justify-start">
    <div class="max-w-[85%] rounded-xl border border-warm-200 bg-white shadow-sm overflow-hidden">
      <div class="px-4 py-3 bg-gradient-to-r from-amber-50 to-rose-50 border-b border-warm-100">
        <div class="flex items-center gap-2">
          <span class="text-xl">💝</span>
          <span class="text-sm font-semibold text-warm-800">约会方案</span>
        </div>
      </div>
      <div class="px-4 py-3">
        <div class="markdown-body text-sm text-warm-700" v-html="message.content"></div>
      </div>
    </div>
  </div>
</template>
