<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import type { AssessmentReport } from '@/types/assessment'
import { getReport } from '@/api/assessment'

const route = useRoute()
const report = ref<AssessmentReport | null>(null)

onMounted(async () => {
  report.value = await getReport(route.params.id as string)
})
</script>

<template>
  <div class="h-full overflow-y-auto">
    <div class="max-w-2xl mx-auto p-4 md:p-6">
      <router-link to="/reports" class="text-sm text-warm-500 hover:text-warm-700 mb-4 inline-block">← 返回列表</router-link>
      <div v-if="report" class="bg-white border border-warm-200 rounded-xl p-6">
        <div class="text-center mb-6">
          <div class="text-5xl font-bold text-brand-500">{{ report.totalScore }}</div>
          <div class="text-sm text-warm-500">综合评分</div>
          <span class="inline-block mt-2 px-3 py-1 text-xs rounded-full bg-brand-100 text-brand-700">{{ report.relationshipStage }}</span>
        </div>
        <div class="space-y-2 mb-4">
          <div v-for="(score, dim) in report.dimensionScores" :key="dim" class="flex items-center gap-2 text-sm">
            <span class="w-20 text-right text-warm-500">{{ dim }}</span>
            <div class="flex-1 h-2 bg-warm-100 rounded-full"><div class="h-full bg-brand-500 rounded-full" :style="{ width: (score / 5 * 100) + '%' }"></div></div>
            <span class="w-8 text-warm-600">{{ score }}</span>
          </div>
        </div>
        <div class="text-sm text-warm-700 markdown-body" v-html="report.analysis"></div>
      </div>
    </div>
  </div>
</template>
