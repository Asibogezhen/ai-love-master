<script setup lang="ts">
import type { ChatMessage } from '@/types/message'
defineProps<{ message: ChatMessage }>()
</script>

<template>
  <div class="flex justify-center py-1">
    <span class="text-xs text-warm-400 bg-warm-100 px-3 py-1 rounded-full">{{ message.content }}</span>
  </div>
</template>
