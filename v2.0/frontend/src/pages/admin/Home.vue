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

    <section v-if="termNoData" class="card border-amber-200 bg-amber-50/60 p-3">
      <div class="flex items-center justify-between gap-3 flex-wrap">
        <p class="text-xs text-amber-800">该学期暂无教学班/选课数据；课程、学生、教师为全校口径。</p>
        <button class="text-xs text-amber-800 underline" @click="backToCurrent">回到当前学期</button>
      </div>
    </section>

    <section class="grid grid-cols-1 xl:grid-cols-2 gap-4">
      <div class="card p-5">
        <div class="flex items-center justify-between gap-3 flex-wrap">
          <div>
            <h2 class="text-sm font-semibold text-[#17324b]">全校风险概览</h2>
            <p class="text-[11px] text-slate-400 mt-1">按选课记录统计；风险率 = 红+橙+黄 ÷ 总选课</p>
          </div>
          <button class="text-xs text-[#0f9d8a] hover:underline" @click="$router.push('/admin/stats')">统计看板 →</button>
        </div>
        <div v-if="statsLoading" class="text-xs text-slate-400 mt-4">加载中…</div>
        <div v-else-if="statsError" class="text-xs text-red-500 mt-4">{{ statsError }}</div>
        <template v-else-if="riskReady">
          <div class="grid grid-cols-4 gap-2 mt-4">
            <div v-for="l in riskLevels" :key="l.key">
              <p class="text-[10px] text-slate-400">{{ l.label }}</p>
              <p class="text-[24px] leading-none font-semibold mt-1" :class="l.color">{{ l.value }}</p>
            </div>
          </div>
          <div class="mt-4 h-2 rounded-full overflow-hidden flex bg-slate-100">
            <span v-for="l in riskLevels" :key="l.key" :class="l.bar" :style="{ width: l.pct + '%' }"></span>
          </div>
          <p class="text-[11px] text-slate-400 mt-2">风险率 {{ riskRatioText }}% · 共 {{ riskTotal }} 条选课记录</p>
        </template>
        <div v-else class="text-sm text-slate-400 mt-4">该学期暂无风险数据</div>
      </div>

      <div class="card p-5">
        <div class="flex items-center justify-between gap-3 flex-wrap">
          <div>
            <h2 class="text-sm font-semibold text-[#17324b]">重点风险课程 Top5</h2>
            <p class="text-[11px] text-slate-400 mt-1">按红 + 橙人数排序</p>
          </div>
          <button class="text-xs text-[#0f9d8a] hover:underline" @click="$router.push('/admin/stats')">统计看板 →</button>
        </div>
        <div v-if="statsLoading" class="text-xs text-slate-400 mt-4">加载中…</div>
        <div v-else-if="courseTop.length" class="mt-4 space-y-3">
          <div v-for="(c, i) in courseTop" :key="c.name">
            <div class="flex items-center justify-between gap-3 text-xs">
              <span class="text-slate-700 truncate">{{ i + 1 }}. {{ c.name }}</span>
              <span class="text-slate-400 shrink-0">红+橙 {{ c.riskCount }} 人</span>
            </div>
            <div class="h-1.5 bg-slate-100 rounded mt-1 overflow-hidden">
              <div class="h-full rounded bg-[#0f9d8a]" :style="{ width: c.pct + '%' }"></div>
            </div>
          </div>
        </div>
        <div v-else class="text-sm text-slate-400 mt-4">该学期暂无课程风险数据</div>
      </div>
    </section>

    <section class="card p-5">
      <div class="flex items-center justify-between gap-3 flex-wrap">
        <div>
          <h2 class="text-sm font-semibold text-[#17324b]">近 7 天预警趋势</h2>
          <p class="text-[11px] text-slate-400 mt-1">演示数据快照最后 7 天；新增 / 关闭预警{{ trendRange ? ' · ' + trendRange : '' }}</p>
        </div>
        <span class="text-[11px] text-slate-400">{{ alertTrendEnd ? '截至 ' + alertTrendEnd : '' }}</span>
      </div>
      <div v-if="!alertTrend.length" class="text-sm text-slate-400 mt-4">该学期暂无预警数据</div>
      <div v-else class="mt-4">
        <div class="flex items-end gap-3 h-28">
          <div v-for="p in alertTrend" :key="p.date" class="flex-1 h-full flex items-end justify-center gap-1">
            <div class="w-2.5 rounded-t bg-red-400" :style="{ height: barPct(p.newCount) }" :title="'新增 ' + (p.newCount || 0)"></div>
            <div class="w-2.5 rounded-t bg-emerald-400" :style="{ height: barPct(p.closedCount) }" :title="'关闭 ' + (p.closedCount || 0)"></div>
          </div>
        </div>
        <div class="flex gap-3 mt-1">
          <div v-for="p in alertTrend" :key="p.date" class="flex-1 text-center text-[10px] text-slate-400">{{ p.date.slice(5) }}</div>
        </div>
        <div class="flex items-center gap-4 mt-2 text-[11px] text-slate-400">
          <span><span class="inline-block w-2 h-2 rounded bg-red-400 mr-1"></span>新增预警</span>
          <span><span class="inline-block w-2 h-2 rounded bg-emerald-400 mr-1"></span>关闭预警</span>
          <span class="ml-auto">峰值 {{ alertPeak }} 条</span>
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

    <InterventionMetricsCard role="admin" compact :term-id="termId" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { adminPortalApi } from '../../api/adminPortal'
import { adminApi } from '../../api/admin'
import { statsApi } from '../../api/stats'
import InterventionMetricsCard from '../../components/InterventionMetricsCard.vue'

const terms = ref([])
const termId = ref('')
const d = ref({})
const message = ref('')
const ok = ref(true)
const risk = ref({})
const courses = ref([])
const statsLoading = ref(false)
const statsError = ref('')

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

const hasTermData = computed(() => ((d.value.offeringCount || 0) > 0) || ((d.value.teachingClassCount || 0) > 0))
const termNoData = computed(() => !!termId.value && !hasTermData.value)

const stats = computed(() => [
  { label: '课程', value: d.value.courseCount ?? 0, hint: '课程库' },
  { label: '教学班', value: (termId.value && !hasTermData.value) ? '—' : (d.value.teachingClassCount ?? 0), hint: termId.value ? '选中学习期' : '本学期' },
  { label: '在册学生', value: d.value.studentCount ?? 0, hint: '全部在读' },
  { label: '任课教师', value: d.value.teacherCount ?? 0, hint: '在任教师' }
])

const alertTrend = computed(() => d.value.alertTrend || [])
const alertTrendEnd = computed(() => d.value.alertTrendEnd || '')
const alertPeak = computed(() => Math.max(0, ...alertTrend.value.flatMap((p) => [p.newCount || 0, p.closedCount || 0])))
const alertScale = computed(() => Math.max(1, alertPeak.value))
const trendRange = computed(() => {
  if (!alertTrend.value.length) return ''
  return alertTrend.value[0].date.slice(5) + ' ~ ' + alertTrend.value[alertTrend.value.length - 1].date.slice(5)
})
const barPct = (v) => {
  const n = Number(v || 0)
  if (n <= 0) return '0%'
  return Math.max(2, n / alertScale.value * 100) + '%'
}

const riskTotal = computed(() => Number(risk.value.total || 0))
const riskReady = computed(() => riskTotal.value > 0)
const riskLevels = computed(() => {
  const total = riskTotal.value
  return [
    { key: 'red', label: '红色', value: risk.value.red ?? 0, color: 'text-red-600', bar: 'bg-red-400' },
    { key: 'orange', label: '橙色', value: risk.value.orange ?? 0, color: 'text-orange-600', bar: 'bg-orange-400' },
    { key: 'yellow', label: '黄色', value: risk.value.yellow ?? 0, color: 'text-amber-600', bar: 'bg-amber-400' },
    { key: 'green', label: '绿色', value: risk.value.green ?? 0, color: 'text-emerald-600', bar: 'bg-emerald-400' }
  ].map((x) => ({ ...x, pct: total > 0 ? x.value / total * 100 : 0 }))
})
const riskRatioText = computed(() => {
  if (risk.value.riskRatio != null) return Number(risk.value.riskRatio).toFixed(1)
  if (!riskTotal.value) return '0.0'
  const risky = (risk.value.red || 0) + (risk.value.orange || 0) + (risk.value.yellow || 0)
  return (risky / riskTotal.value * 100).toFixed(1)
})
const courseTop = computed(() => {
  const max = Math.max(1, ...courses.value.map((c) => (c.red || 0) + (c.orange || 0)))
  return courses.value
    .map((c) => ({ name: c.name, riskCount: (c.red || 0) + (c.orange || 0) }))
    .filter((c) => c.riskCount > 0)
    .sort((a, b) => b.riskCount - a.riskCount)
    .slice(0, 5)
    .map((c) => ({ ...c, pct: c.riskCount / max * 100 }))
})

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
function backToCurrent() {
  termId.value = ''
  load()
}
async function load() {
  statsLoading.value = true
  statsError.value = ''
  try { d.value = await adminPortalApi.dashboard(termId.value || undefined) }
  catch (e) { toast(e.message, false) }
  try {
    const t = termId.value || undefined
    const [ov, dist] = await Promise.all([
      statsApi.overview({ termId: t, period: 'term' }),
      statsApi.distribution({ termId: t, period: 'term' })
    ])
    risk.value = ov.current || {}
    courses.value = dist.current?.byCourse || []
  } catch (e) {
    statsError.value = e?.message || '统计加载失败'
    risk.value = {}
    courses.value = []
  } finally {
    statsLoading.value = false
  }
}
onMounted(async () => {
  try {
    terms.value = await adminApi.listTerms()
    await load()
  } catch (e) { toast(e.message, false) }
})
</script>
