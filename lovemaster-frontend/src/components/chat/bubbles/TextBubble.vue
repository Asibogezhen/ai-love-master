<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import type { ChatMessage } from '@/types/message'
import { marked } from 'marked'
import { exportPdf } from '@/api/chat'
import { useChatStore } from '@/stores/chatStore'

const props = defineProps<{ message: ChatMessage }>()
const chatStore = useChatStore()

const exporting = ref(false)
const contextMenu = ref<{ x: number; y: number } | null>(null)

marked.setOptions({ breaks: true, gfm: true })

// 只有内容包含结构化标题时才显示导出按钮
const showExportBtn = computed(() => {
  if (props.message.role !== 'assistant') return false
  const c = props.message.content
  return /^#{1,3}\s/m.test(c) || /^\*\*.+\*\*$/m.test(c) || /^【.+】/m.test(c)
})

// 只有发送中的用户消息才允许撤回
const canRecall = computed(() =>
  props.message.role === 'user' && props.message.status === 'sending'
)

function renderMarkdown(text: string): string {
  let html = marked.parse(text, { async: false }) as string
  html = html.replace(/<a /g, '<a target="_blank" rel="noopener" ')
  return html
}

async function handleExportPdf(content: string) {
  if (exporting.value) return
  exporting.value = true
  try {
    const title = '恋爱大师·' + new Date().toLocaleDateString('zh-CN')
    await exportPdf(title, content)
  } catch (e) {
    console.error('PDF export failed', e)
    alert('导出PDF失败，请重试')
  } finally {
    exporting.value = false
  }
}

function onContextMenu(e: MouseEvent) {
  if (!canRecall.value) return
  e.preventDefault()
  contextMenu.value = { x: e.clientX, y: e.clientY }
}

function closeMenu() {
  contextMenu.value = null
}

function doRecall() {
  closeMenu()
  chatStore.recallLastMessage()
}

onMounted(() => document.addEventListener('click', closeMenu))
onUnmounted(() => document.removeEventListener('click', closeMenu))
</script>

<template>
  <div :class="['flex', message.role === 'user' ? 'justify-end' : 'justify-start']">
    <div class="max-w-[85%]" @contextmenu="onContextMenu">
      <div :class="[
        'rounded-2xl px-4 py-3 text-sm leading-relaxed overflow-hidden group relative',
        message.role === 'user'
          ? 'bg-brand-500 text-white rounded-br-md'
          : 'bg-white border border-warm-200 shadow-sm rounded-bl-md'
      ]">
        <template v-if="message.role === 'user'">
          <img v-if="message.imageUrl" :src="message.imageUrl" alt="上传的聊天记录" class="max-w-full max-h-64 rounded-lg mb-2 object-cover" />
          <span class="whitespace-pre-wrap">{{ message.content }}</span>
        </template>
        <div v-else class="markdown-body text-warm-800 bubble-content" v-html="renderMarkdown(message.content)"></div>
        <!-- PDF导出按钮（仅结构化内容显示，hover可见，位于消息下方） -->
        <button
          v-if="showExportBtn"
          @click="handleExportPdf(message.content)"
          :disabled="exporting"
          class="absolute bottom-2 right-2 opacity-0 group-hover:opacity-100 transition-opacity
                 flex items-center gap-1 px-2 py-1 text-[10px] rounded-md
                 bg-white/90 hover:bg-brand-50 text-warm-400 hover:text-brand-600
                 border border-warm-200 hover:border-brand-200 shadow-sm"
          title="导出为PDF"
        >
          <span v-if="exporting" class="w-2.5 h-2.5 border-2 border-brand-400 border-t-transparent rounded-full animate-spin"></span>
          <span v-else>📄 PDF</span>
        </button>
      </div>
      <!-- 底部：模型标签 -->
      <div v-if="message.role === 'assistant'" class="flex items-center gap-2 mt-0.5 px-1">
        <span v-if="message.provider" :class="[
          'text-[10px] px-1.5 py-0.5 rounded-full',
          message.provider === 'ollama'
            ? 'bg-amber-50 text-amber-600'
            : 'bg-sky-50 text-sky-600'
        ]">{{ message.provider === 'ollama' ? '🏠 本地 Ollama' : '☁️ 云端 AI' }}</span>
      </div>
    </div>
    <!-- 右键撤回菜单 -->
    <Teleport to="body">
      <div
        v-if="contextMenu"
        :style="{ position: 'fixed', left: contextMenu.x + 'px', top: contextMenu.y + 'px', zIndex: 9999 }"
        class="bg-white rounded-lg shadow-lg border border-warm-200 py-1 min-w-[120px]"
        @click.stop
      >
        <button
          @click="doRecall"
          class="w-full text-left px-3 py-2 text-sm text-red-500 hover:bg-red-50 flex items-center gap-2 transition-colors"
        >↩ 撤回消息</button>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.bubble-content :deep(img) {
  max-width: 100%;
  height: auto;
  border-radius: 0.5rem;
  margin: 0.5rem 0;
  cursor: pointer;
}
.bubble-content :deep(a) {
  color: #6366f1;
  text-decoration: underline;
}
.bubble-content :deep(a:hover) {
  color: #4f46e5;
}
.bubble-content :deep(pre) {
  overflow-x: auto;
  max-width: 100%;
}
</style>
