<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import type { AssessmentQuestion, AssessmentDimension } from '@/types/assessment'
import { getQuestions, saveAssessment } from '@/api/assessment'

const emit = defineEmits<{ close: [] }>()

const dimensions = ref<AssessmentDimension[]>([])
const questions = ref<AssessmentQuestion[]>([])
const currentIdx = ref(0)
const answers = ref<Record<string, number>>({})
const submitted = ref(false)
const report = ref<any>(null)
const loading = ref(false)
const introDone = ref(false)

const dimNames = computed(() => dimensions.value.map(d => d.name))

onMounted(async () => {
  const data = await getQuestions()
  dimensions.value = data.dimensions || []
  // 展平为题目列表
  const flat: AssessmentQuestion[] = []
  for (const dim of dimensions.value) {
    for (const q of dim.questions) {
      flat.push(q)
    }
  }
  questions.value = flat
})

function selectOption(score: number) {
  const q = questions.value[currentIdx.value]
  if (!q) return
  answers.value[q.id] = score
  if (currentIdx.value < questions.value.length - 1) {
    setTimeout(() => currentIdx.value++, 200)
  }
}

function prev() { if (currentIdx.value > 0) currentIdx.value-- }
function next() { if (currentIdx.value < questions.value.length - 1) currentIdx.value++ }

async function submit() {
  loading.value = true
  try {
    report.value = await saveAssessment({ ...answers.value })
    submitted.value = true
  } finally { loading.value = false }
}

const progress = computed(() =>
  questions.value.length ? ((currentIdx.value + 1) / questions.value.length * 100) : 0
)
const dimIdx = computed(() => {
  // 找到当前题目属于哪个维度
  let count = 0
  for (let i = 0; i < dimensions.value.length; i++) {
    count += dimensions.value[i].questions.length
    if (currentIdx.value < count) return i
  }
  return 0
})
const currentQ = computed(() => questions.value[currentIdx.value])
</script>

<template>
  <div class="fixed inset-0 z-50 bg-white flex flex-col">
    <div class="flex items-center justify-between px-4 py-3 border-b border-warm-200">
      <button @click="emit('close')" class="text-warm-500 hover:text-warm-700 text-sm">← 返回</button>
      <span class="font-semibold text-warm-800">恋爱关系测评</span>
      <span class="text-sm text-warm-400" v-if="!submitted">{{ currentIdx + 1 }}/{{ questions.length }}</span>
      <span v-else></span>
    </div>

    <div class="h-1 bg-warm-100" v-if="!submitted && introDone">
      <div class="h-full bg-brand-500 transition-all duration-300" :style="{ width: progress + '%' }"></div>
    </div>

    <!-- Intro -->
    <div v-if="!introDone && !submitted" class="flex-1 overflow-y-auto p-6">
      <h3 class="text-lg font-semibold text-warm-800 mb-3">欢迎参加恋爱关系测评</h3>
      <p class="text-sm text-warm-600 mb-4">{{ dimensions.length }} 个维度 × {{ dimensions[0]?.questions.length || 4 }} 道题目 = {{ questions.length }} 题，约需 5-10 分钟</p>
      <div class="grid grid-cols-2 gap-3 mb-6">
        <div v-for="(d, i) in dimensions" :key="d.name" class="p-3 rounded-lg bg-warm-50 border border-warm-200">
          <div class="text-xs text-brand-500 font-medium">{{ i + 1 }}</div>
          <div class="text-sm font-medium text-warm-700">{{ d.name }}</div>
        </div>
      </div>
      <button @click="introDone = true"
        class="w-full py-3 rounded-xl bg-brand-500 text-white font-medium hover:bg-brand-600 transition-colors">
        开始测评
      </button>
    </div>

    <!-- Questions -->
    <div v-else-if="!submitted" class="flex-1 overflow-y-auto p-6">
      <div class="text-xs text-brand-500 font-medium mb-1">维度: {{ dimNames[dimIdx] || '' }}</div>
      <p class="text-base font-medium text-warm-800 mb-6">{{ currentQ?.text }}</p>
      <div class="space-y-3">
        <button
          v-for="opt in (currentQ?.options || [])" :key="opt.score"
          @click="selectOption(opt.score)"
          :class="[
            'w-full text-left p-4 rounded-xl border transition-all text-sm',
            answers[currentQ?.id] === opt.score
              ? 'border-brand-400 bg-brand-50 text-brand-700'
              : 'border-warm-200 hover:border-warm-300 text-warm-700'
          ]"
        >{{ opt.label }}</button>
      </div>
      <div class="flex justify-between mt-6">
        <button @click="prev" :disabled="currentIdx === 0"
          class="px-4 py-2 text-sm rounded-lg border border-warm-200 disabled:opacity-30">← 上一题</button>
        <button v-if="currentIdx >= questions.length - 1" @click="submit" :disabled="loading"
          class="px-6 py-2 text-sm rounded-lg bg-brand-500 text-white disabled:opacity-50">
          {{ loading ? '提交中...' : '提交测评' }}
        </button>
        <button v-else @click="next"
          class="px-4 py-2 text-sm rounded-lg border border-warm-200">下一题 →</button>
      </div>
    </div>

    <!-- Result -->
    <div v-else class="flex-1 overflow-y-auto p-6">
      <div class="text-center mb-6">
        <div class="text-5xl font-bold text-brand-500">{{ report?.totalScore }}</div>
        <div class="text-sm text-warm-500">综合评分（满分 {{ (dimensions.length * (dimensions[0]?.questions.length || 4) * 5) }}）</div>
        <span class="inline-block mt-2 px-3 py-1 text-xs rounded-full bg-brand-100 text-brand-700">
          {{ report?.relationshipStage }}
        </span>
      </div>
      <div class="space-y-2 mb-4">
        <div v-for="(score, dim) in (report?.dimensionScores || {})" :key="dim" class="flex items-center gap-2 text-sm">
          <span class="w-20 text-right text-warm-500 shrink-0">{{ dim }}</span>
          <div class="flex-1 h-2 bg-warm-100 rounded-full overflow-hidden">
            <div class="h-full bg-brand-500 rounded-full transition-all duration-500" :style="{ width: Math.min(score / 20 * 100, 100) + '%' }"></div>
          </div>
          <span class="w-8 text-warm-600 text-right">{{ score }}</span>
        </div>
      </div>
      <div class="text-sm text-warm-700 mb-4 markdown-body" v-html="report?.analysis"></div>
      <div v-if="report?.books?.length" class="mb-3">
        <div class="text-xs font-medium text-warm-500 mb-1">📚 推荐书单</div>
        <div class="flex flex-wrap gap-1.5">
          <span v-for="b in report.books" :key="b" class="px-2 py-0.5 text-xs bg-purple-50 text-purple-700 rounded-full">{{ b }}</span>
        </div>
      </div>
      <div class="flex gap-3 mt-6">
        <button @click="submitted = false; currentIdx = 0; answers = {}; report = null; introDone = false"
          class="flex-1 py-2.5 text-sm rounded-xl border border-warm-200 text-warm-600">重新测评</button>
        <button @click="emit('close')"
          class="flex-1 py-2.5 text-sm rounded-xl bg-brand-500 text-white font-medium">完成</button>
      </div>
    </div>
  </div>
</template>
