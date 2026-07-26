<script setup lang="ts">
import { ref } from 'vue'

const emit = defineEmits<{ close: []; confirm: [prompt: string] }>()

const today = new Date().toISOString().split('T')[0]
const startDate = ref('')
const endDate = ref(today)

function handleConfirm() {
  if (!startDate.value) return
  const prompt = `请帮我们计算恋爱天数。开始日期：${startDate.value}，截止日期：${endDate.value}。请计算总共多少天、重要纪念日等。`
  emit('confirm', prompt)
}
</script>

<template>
  <div class="fixed inset-0 z-50 flex items-center justify-center bg-black/40" @click.self="$emit('close')">
    <div class="bg-white rounded-2xl shadow-xl w-full max-w-sm mx-4 p-6">
      <h3 class="text-lg font-semibold text-warm-800 mb-4">📅 计算恋爱天数</h3>

      <label class="block mb-3">
        <span class="text-sm text-warm-600 mb-1 block">开始日期（在一起的那天）</span>
        <input
          v-model="startDate"
          type="date"
          :max="today"
          class="w-full px-3 py-2 border border-warm-200 rounded-lg text-sm focus:outline-none focus:border-brand-400"
        />
      </label>

      <label class="block mb-6">
        <span class="text-sm text-warm-600 mb-1 block">截止日期</span>
        <input
          v-model="endDate"
          type="date"
          :max="today"
          class="w-full px-3 py-2 border border-warm-200 rounded-lg text-sm focus:outline-none focus:border-brand-400"
        />
      </label>

      <div class="flex gap-3 justify-end">
        <button @click="$emit('close')"
          class="px-4 py-2 text-sm text-warm-500 hover:text-warm-700 transition-colors">取消</button>
        <button @click="handleConfirm" :disabled="!startDate"
          class="px-5 py-2 text-sm text-white bg-brand-500 hover:bg-brand-600 rounded-lg transition-colors disabled:opacity-40 disabled:cursor-not-allowed">
          确认计算
        </button>
      </div>
    </div>
  </div>
</template>
