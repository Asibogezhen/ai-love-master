<script setup lang="ts">
import { ref } from 'vue'
import { useChatStore } from './stores/chatStore'
import AppSidebar from './components/layout/AppSidebar.vue'
import AssessmentModal from './components/chat/AssessmentModal.vue'

const chatStore = useChatStore()
const sidebarOpen = ref(true)
const showAssessment = ref(false)
</script>

<template>
  <div class="flex h-screen overflow-hidden">
    <AppSidebar
      :open="sidebarOpen"
      @toggle="sidebarOpen = !sidebarOpen"
      @start-assessment="showAssessment = true"
    />
    <main class="flex-1 flex flex-col min-w-0">
      <router-view @start-assessment="showAssessment = true" />
    </main>
    <Teleport to="body">
      <AssessmentModal v-if="showAssessment" @close="showAssessment = false" />
    </Teleport>
  </div>
</template>
