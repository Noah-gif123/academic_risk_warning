<template>
  <div class="space-y-5">
    <header class="flex items-end justify-between gap-4 flex-wrap">
      <div>
        <h1>教务工作台</h1>
        <p class="text-xs text-slate-500 mt-1">{{ d.currentTermName || '当前学期' }}</p>
      </div>
      <label class="text-sm">学期
        <select v-model="termId" class="input mt-1 w-56" @change="load">
          <option :value="''">当前学期</option>
          <option v-for="t in terms" :key="t.id" :value="t.id">{{ t.termName }}</option>
        </select>
      </label>
    </header>

    <p v-if="message" class="text-sm" :class="ok ? 'text-emerald-600' : 'text-red-600'">{{ message }}</p>

    <section class="card p-5">
      <div class="grid grid-cols-2 md:grid-cols-4 gap-x-6 gap-y-4">
        <div v-for="s in stats" :key="s.label">
          <p class="text-[11px] text-slate-400">{{ s.label }}</p>
          <p class="text-[28px] leading-none font-semibold text-[#17324b] mt-2">{{ s.value }}</p>
          <p class="text-[11px] text-slate-400 mt-2">{{ s.hint }}</p>
        </div>
      </div>
    </section>

    <section v-if="pendingCount" class="card border-amber-200 bg-amber-50/60 p-4">
      <div class="flex items-center justify-between gap-3 flex-wrap">
        <div>
          <p class="text-sm font-medium text-amber-800">待办 {{ pendingCount }} 项</p>
          <p class="text-xs text-amber-700 mt-1">{{ pendingText }}</p>
        </div>
        <button class="btn-ghost text-xs" @click="$router.push(pendingPath)">去处理 →</button>
      </div>
    </section>

    <section class="card p-5">
      <div>
        <h2 class="text-sm font-semibold text-[#17324b]">常用工作</h2>
        <p class="text-[11px] text-slate-400 mt-1">保留最常用的四个入口；其余功能从顶部导航进入。</p>
      </div>
      <div class="grid grid-cols-2 md:grid-cols-4 gap-3 mt-4">
        <button v-for="e in entries" :key="e.path"
                class="text-left rounded-xl border border-[#e6edf5] bg-[#fbfdff] p-3 hover:border-[#9fe3d8] hover:bg-[#f5fcf9]"
                @click="$router.push(e.path)">
          <p class="text-sm font-medium text-slate-700">{{ e.label }}</p>
          <p class="text-[11px] text-slate-400 mt-1">{{ e.desc }}</p>
          <span class="inline-block text-[11px] text-[#0f9d8a] mt-2">进入 →</span>
        </button>
      </div>
      <div class="flex flex-wrap gap-x-4 gap-y-2 mt-4 pt-4 border-t border-slate-100 text-xs">
        <button v-for="m in more" :key="m.path" class="text-slate-500 hover:text-[#0f9d8a]"
                @click="$router.push(m.path)">{{ m.label }}</button>
      </div>
    </section>

    <InterventionMetricsCard role="admin" compact />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { adminPortalApi } from '../../api/adminPortal'
import { adminApi } from '../../api/admin'
import InterventionMetricsCard from '../../components/InterventionMetricsCard.vue'

const terms = ref([])
const termId = ref('')
const d = ref({})
const message = ref('')
const ok = ref(true)

const entries = [
  { label: '基础数据', desc: '学期 / 课程 / 师生', path: '/admin/base' },
  { label: '排课与教学班', desc: '开课与教学班', path: '/admin/offerings' },
  { label: '成绩构成', desc: '模板与审批', path: '/admin/schemes' },
  { label: '规则配置', desc: '判定口径版本', path: '/admin/rules' }
]

const more = [
  { label: '考勤归档', path: '/admin/attendance' },
  { label: '覆盖率督办', path: '/admin/coverage' },
  { label: '流程与问卷', path: '/admin/workflow' },
  { label: '审计日志', path: '/admin/audit' },
  { label: 'RAG 评测', path: '/admin/rag-eval' },
  { label: '运行轨迹', path: '/admin/trace' }
]

const stats = computed(() => [
  { label: '课程', value: d.value.courseCount ?? 0, hint: '课程库' },
  { label: '教学班', value: d.value.teachingClassCount ?? 0, hint: '本学期' },
  { label: '在册学生', value: d.value.studentCount ?? 0, hint: '全部在读' },
  { label: '任课教师', value: d.value.teacherCount ?? 0, hint: '在任教师' }
])

const pendingItems = computed(() => {
  const v = d.value
  return [
    { n: v.archivePending || 0, label: '待审归档', path: '/admin/attendance' },
    { n: v.lowCoverageCount || 0, label: '低覆盖教学班', path: '/admin/coverage' },
    { n: v.joinNoticeCount || 0, label: '入课知会', path: '/admin/workflow' },
    { n: v.importBatchCount || 0, label: '导入批次', path: '/admin/workflow' }
  ].filter((x) => x.n > 0)
})
const pendingCount = computed(() => pendingItems.value.reduce((sum, x) => sum + x.n, 0))
const pendingText = computed(() => pendingItems.value.map((x) => `${x.label} ${x.n}`).join(' · '))
const pendingPath = computed(() => pendingItems.value[0]?.path || '/admin/workflow')

function toast(msg, isOk = true) {
  message.value = msg
  ok.value = isOk
  setTimeout(() => { if (message.value === msg) message.value = '' }, 3500)
}
async function load() {
  try { d.value = await adminPortalApi.dashboard(termId.value || undefined) }
  catch (e) { toast(e.message, false) }
}
onMounted(async () => {
  try {
    terms.value = await adminApi.listTerms()
    await load()
  } catch (e) { toast(e.message, false) }
})
</script>
