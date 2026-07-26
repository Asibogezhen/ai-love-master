<script setup lang="ts">
defineEmits<{ triggerAction: [actionType: string]; startAssessment: [] }>()

const cards = [
  { emoji: '💬', title: '聊聊心事', desc: '说说你的情感困惑', actionType: 'chat' },
  { emoji: '📝', title: '恋爱测评', desc: '24题了解你的关系状态', actionType: 'assessment' },
  { emoji: '💝', title: '约会策划', desc: '生成专属约会方案', actionType: 'dating' },
  { emoji: '🖼️', title: '截图分析', desc: '上传聊天记录截图', actionType: 'analyze' },
]
</script>

<template>
  <div class="text-center py-8">
    <div class="text-5xl mb-3">💝</div>
    <h2 class="text-xl font-bold font-[family-name:var(--font-serif)] text-warm-800 mb-1">你好！我是你的恋爱顾问</h2>
    <p class="text-warm-500 text-sm mb-6">有什么情感问题想和我聊聊？</p>
    <div class="grid grid-cols-2 sm:grid-cols-2 gap-3 max-w-sm mx-auto">
      <button
        v-for="c in cards" :key="c.title"
        @click="c.actionType === 'assessment' ? $emit('startAssessment') : $emit('triggerAction', c.actionType!)"
        class="flex flex-col items-center gap-1.5 p-4 rounded-xl border border-warm-200 bg-white
               hover:border-brand-200 hover:shadow-md hover:bg-brand-50/50 transition-all group"
      >
        <span class="text-2xl group-hover:scale-110 transition-transform">{{ c.emoji }}</span>
        <span class="text-sm font-medium text-warm-700">{{ c.title }}</span>
        <span class="text-xs text-warm-400">{{ c.desc }}</span>
      </button>
    </div>
  </div>
</template>
