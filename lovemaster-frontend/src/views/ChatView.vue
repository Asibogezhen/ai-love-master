<script setup lang="ts">
import { ref, nextTick, onMounted, watch } from 'vue'
import { useChatStore } from '@/stores/chatStore'
import ChatHeader from '@/components/chat/ChatHeader.vue'
import MessageList from '@/components/chat/MessageList.vue'
import ChatInput from '@/components/chat/ChatInput.vue'
import QuickActions from '@/components/chat/QuickActions.vue'
import WelcomeBanner from '@/components/chat/WelcomeBanner.vue'
import DateCalculatorModal from '@/components/chat/DateCalculatorModal.vue'

const emit = defineEmits<{ startAssessment: [] }>()
const chatStore = useChatStore()
const messageListRef = ref<InstanceType<typeof MessageList> | null>(null)
const showDateCalc = ref(false)

onMounted(() => {
  if (chatStore.messages.length > 0) {
    nextTick(() => scrollToBottom())
  }
})

watch(() => chatStore.currentSessionId, () => {
  nextTick(() => scrollToBottom())
})

function scrollToBottom() {
  messageListRef.value?.scrollToBottom()
  // 补偿异步图片加载导致的布局变化
  setTimeout(() => messageListRef.value?.scrollToBottom(), 250)
}

async function handleSend(message: string, image?: File) {
  await chatStore.send(message, image)
  await nextTick()
  scrollToBottom()
}

function handleTriggerAction(actionType: string) {
  switch (actionType) {
    case 'datecalc':
      showDateCalc.value = true
      break
    case 'assessment':
      emit('startAssessment')
      break
    default:
      chatStore.triggerAction(actionType)
  }
}

function handleDateConfirm(prompt: string) {
  showDateCalc.value = false
  handleSend(prompt)
}
</script>

<template>
  <div class="flex flex-col h-full">
    <ChatHeader />
    <div class="flex-1 overflow-hidden relative">
      <div class="h-full overflow-y-auto px-4 py-4 md:px-6 lg:px-8" ref="scrollContainer">
        <div class="max-w-3xl mx-auto">
          <WelcomeBanner
            v-if="chatStore.messages.length === 0"
            @trigger-action="handleTriggerAction"
            @start-assessment="$emit('startAssessment')"
          />
          <MessageList ref="messageListRef" :messages="chatStore.messages" />
          <div v-if="chatStore.isStreaming" class="flex items-center gap-2 text-warm-400 py-2">
            <span class="w-2 h-2 bg-brand-400 rounded-full animate-bounce" style="animation-delay:0ms"></span>
            <span class="w-2 h-2 bg-brand-400 rounded-full animate-bounce" style="animation-delay:150ms"></span>
            <span class="w-2 h-2 bg-brand-400 rounded-full animate-bounce" style="animation-delay:300ms"></span>
            <span class="text-sm ml-2">AI 正在思考...</span>
          </div>
        </div>
      </div>
    </div>
    <div class="border-t border-warm-200 bg-white px-4 py-3 md:px-6 lg:px-8">
      <div class="max-w-3xl mx-auto">
        <QuickActions @trigger-action="handleTriggerAction" />
        <ChatInput :loading="chatStore.isStreaming" @send="handleSend" />
      </div>
    </div>
    <Teleport to="body">
      <DateCalculatorModal v-if="showDateCalc" @close="showDateCalc = false" @confirm="handleDateConfirm" />
    </Teleport>
  </div>
</template>
