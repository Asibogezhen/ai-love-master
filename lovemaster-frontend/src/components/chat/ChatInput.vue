<script setup lang="ts">
import { ref } from 'vue'

defineProps<{ loading: boolean }>()
const emit = defineEmits<{ send: [message: string, image?: File] }>()

const input = ref('')
const selectedImage = ref<File | null>(null)
const imagePreviewUrl = ref<string>('')
const fileInputRef = ref<HTMLInputElement | null>(null)

function triggerFileInput() {
  fileInputRef.value?.click()
}

function handleFileChange(e: Event) {
  const target = e.target as HTMLInputElement
  const file = target.files?.[0]
  if (!file) return
  if (!file.type.startsWith('image/')) {
    alert('请选择图片文件')
    return
  }
  selectedImage.value = file
  imagePreviewUrl.value = URL.createObjectURL(file)
}

function removeImage() {
  selectedImage.value = null
  imagePreviewUrl.value = ''
  if (fileInputRef.value) fileInputRef.value.value = ''
}

function handleSend() {
  const msg = input.value.trim()
  if (!msg && !selectedImage.value) return
  emit('send', msg || '请帮我分析这张聊天记录截图', selectedImage.value || undefined)
  input.value = ''
  removeImage()
}

function onKeydown(e: KeyboardEvent) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleSend()
  }
}
</script>

<template>
  <div class="flex flex-col gap-2">
    <!-- Image Preview -->
    <div v-if="selectedImage" class="flex items-center gap-2 px-2 py-1.5 bg-brand-50 rounded-lg border border-brand-200">
      <img :src="imagePreviewUrl" alt="预览" class="w-12 h-12 object-cover rounded-lg border border-warm-200" />
      <div class="flex-1 min-w-0">
        <p class="text-xs text-warm-700 truncate">{{ selectedImage.name }}</p>
        <p class="text-[10px] text-warm-400">{{ (selectedImage.size / 1024).toFixed(0) }} KB</p>
      </div>
      <button @click="removeImage" class="text-warm-400 hover:text-red-500 transition-colors">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
      </button>
    </div>

    <!-- Input Row -->
    <div class="flex gap-2 items-end">
      <!-- Image upload button -->
      <input
        ref="fileInputRef"
        type="file"
        accept="image/*"
        class="hidden"
        @change="handleFileChange"
      />
      <button
        @click="triggerFileInput"
        :disabled="loading"
        class="shrink-0 w-10 h-10 rounded-xl border border-warm-200 bg-white text-warm-400
               hover:border-brand-300 hover:text-brand-500 disabled:opacity-40 disabled:cursor-not-allowed
               transition-all flex items-center justify-center"
        title="上传聊天记录截图"
      >
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/>
        </svg>
      </button>

      <textarea
        v-model="input"
        @keydown="onKeydown"
        :disabled="loading"
        placeholder="输入你的情感困惑，或上传聊天截图让我帮你分析..."
        rows="1"
        class="flex-1 resize-none rounded-xl border border-warm-200 bg-warm-50 px-4 py-3 text-sm
               placeholder:text-warm-400 focus:border-brand-300 focus:ring-2 focus:ring-brand-100
               focus:outline-none disabled:opacity-50 transition-colors"
      ></textarea>

      <button
        @click="handleSend"
        :disabled="loading || (!input.trim() && !selectedImage)"
        class="shrink-0 w-10 h-10 rounded-xl bg-brand-500 text-white font-medium
               hover:bg-brand-600 active:scale-95 disabled:opacity-40 disabled:cursor-not-allowed
               transition-all flex items-center justify-center"
      >
        <svg v-if="!loading" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/></svg>
        <span v-else class="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin"></span>
      </button>
    </div>
  </div>
</template>
