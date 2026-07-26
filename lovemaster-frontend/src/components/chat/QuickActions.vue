<script setup lang="ts">
const actions = [
  { label: '聊聊心事', emoji: '💬', actionType: 'chat' },
  { label: '分析聊天记录', emoji: '📱', actionType: 'analyze' },
  { label: '策划约会', emoji: '💝', actionType: 'dating' },
  { label: '算恋爱天数', emoji: '📅', actionType: 'datecalc' },
]

defineEmits<{ triggerAction: [actionType: string] }>()
</script>

<template>
  <div class="flex gap-2 overflow-x-auto pb-2 scrollbar-hide">
    <button
      v-for="a in actions" :key="a.label"
      @click="$emit('triggerAction', a.actionType)"
      class="shrink-0 px-3 py-1.5 text-xs rounded-full border border-warm-200 bg-white
             text-warm-600 hover:border-brand-300 hover:text-brand-600 hover:bg-brand-50
             transition-all active:scale-95"
    >{{ a.emoji }} {{ a.label }}</button>
  </div>
</template>
