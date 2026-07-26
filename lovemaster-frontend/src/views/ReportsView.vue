<script setup lang="ts">
import { ref, onMounted } from 'vue'
import type { AssessmentReport } from '@/types/assessment'
import { getReportList, deleteReport } from '@/api/assessment'

const reports = ref<AssessmentReport[]>([])
onMounted(async () => { reports.value = await getReportList() })

async function remove(id: string) {
  await deleteReport(id)
  reports.value = reports.value.filter(r => r.id !== id)
}
</script>

<template>
  <div class="h-full overflow-y-auto">
    <div class="max-w-2xl mx-auto p-4 md:p-6">
      <h2 class="text-xl font-bold font-[family-name:var(--font-serif)] text-warm-800 mb-4">📊 测评报告历史</h2>
      <div v-if="reports.length === 0" class="text-center text-warm-400 py-12">
        <div class="text-4xl mb-3">📝</div>
        <p>暂无测评报告，在聊天中做一个测评吧</p>
      </div>
      <div class="space-y-3">
        <div v-for="r in reports" :key="r.id"
          class="bg-white border border-warm-200 rounded-xl p-4 hover:shadow-md transition-shadow">
          <div class="flex items-center justify-between">
            <div class="flex items-center gap-3">
              <span :class="['text-2xl font-bold', r.totalScore >= 80 ? 'text-green-500' : r.totalScore >= 60 ? 'text-amber-500' : 'text-red-500']">{{ r.totalScore }}</span>
              <div>
                <div class="text-sm font-medium text-warm-700">{{ r.relationshipStage }}</div>
                <div class="text-xs text-warm-400">{{ r.createdAt }}</div>
              </div>
            </div>
            <button @click="remove(r.id)" class="text-warm-400 hover:text-red-500 text-sm">删除</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
