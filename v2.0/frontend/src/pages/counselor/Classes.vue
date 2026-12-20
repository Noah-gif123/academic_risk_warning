<template>
  <div class="space-y-4">
    <header class="flex items-start justify-between gap-4 flex-wrap">
      <div>
        <div class="flex items-center gap-3 flex-wrap"><h1>班级管理</h1><span class="tag bg-white text-slate-500 border border-[#e6edf5]">名下行政班</span></div>
        <p class="text-xs text-slate-500 mt-2">按行政班查看风险结构、学生名单与班级学情报告。</p>
      </div>
      <p v-if="message" class="text-sm" :class="ok ? 'text-emerald-600' : 'text-red-600'">{{ message }}</p>
    </header>

    <section class="grid grid-cols-2 lg:grid-cols-4 gap-3">
      <div class="card p-4 relative overflow-hidden"><span class="absolute left-0 top-0 bottom-0 w-1 bg-[#20b7a4]"></span><p class="text-[11px] text-slate-400">行政班</p><p class="text-[28px] leading-none font-semibold text-[#17324b] mt-3">{{ classes.length }}</p><p class="text-[11px] text-slate-400 mt-2">本人负责</p></div>
      <div class="card p-4 relative overflow-hidden"><span class="absolute left-0 top-0 bottom-0 w-1 bg-[#7aa7c7]"></span><p class="text-[11px] text-slate-400">学生</p><p class="text-[28px] leading-none font-semibold text-[#17324b] mt-3">{{ classStats.students }}</p><p class="text-[11px] text-slate-400 mt-2">全部行政班</p></div>
      <div class="card p-4 relative overflow-hidden"><span class="absolute left-0 top-0 bottom-0 w-1 bg-red-300"></span><p class="text-[11px] text-slate-400">挂科学生</p><p class="text-[28px] leading-none font-semibold text-red-600 mt-3">{{ classStats.fail }}</p><p class="text-[11px] text-slate-400 mt-2">需重点关注</p></div>
      <div class="card p-4 relative overflow-hidden"><span class="absolute left-0 top-0 bottom-0 w-1 bg-amber-300"></span><p class="text-[11px] text-slate-400">重点班级</p><p class="text-[28px] leading-none font-semibold text-amber-600 mt-3">{{ classStats.focus }}</p><p class="text-[11px] text-slate-400 mt-2">建议班会 / 重点</p></div>
    </section>

    <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
      <div v-for="c in classes" :key="c.adminClassId" class="card p-4 space-y-2 cursor-pointer"
           :class="adminClassId === c.adminClassId ? 'ring-2 ring-[#9fe3d8] bg-[#fbfefd]' : ''"
           @click="pick(c.adminClassId)">
        <div class="flex items-center justify-between">
          <h2 class="font-medium text-slate-800">{{ classLabel(c) }}</h2>
          <span class="tag" :class="alertClass(c.classAlertLevel)">
            {{ c.classAlertLevel === 'NONE' ? '正常' : (c.classAlertLevel === 'SUGGEST' ? '建议班会' : '重点班级') }}
          </span>
        </div>
        <p class="text-xs text-slate-500">{{ c.majorName }} ｜ {{ c.gradeYear }} 级 ｜ {{ c.studentCount }} 人</p>
        <p class="text-xs text-slate-400">
          已出分 {{ c.scoredCount }} ｜ 挂科 {{ c.failCount }} 人 ｜ 挂科率 {{ c.failRate == null ? '—' : c.failRate + '%' }}
          ｜ 硬门槛 {{ c.hardFailCount }}
        </p>
        <p class="text-xs" :class="c.classAlertLevel === 'NONE' ? 'text-slate-400' : 'text-amber-600'">{{ c.classAlertText }}</p>
      </div>
    </div>

    <div class="card p-4" v-if="studentTotal || onlyRisky">
      <div class="flex items-center justify-between mb-3">
        <h2 class="font-medium text-slate-700">
          学生名单（{{ studentTotal }}）
          <span class="text-xs text-slate-400 font-normal">当前班：{{ currentClassName || '全部班级' }}</span>
        </h2>
        <div class="flex items-center gap-3">
          <label class="flex items-center gap-1 text-sm text-slate-600">
            <input type="checkbox" v-model="onlyRisky" @change="onRiskyChange" /> 只看有风险的
          </label>
          <!-- 不设 disabled：未选班时点一下给出明确提示，避免"点了没反应" -->
          <button class="btn-ghost text-sm" @click="openReport">班级报告</button>
        </div>
      </div>
      <div class="overflow-x-auto border border-[#e6edf5] rounded-xl">
      <table class="w-full text-sm">
        <thead class="text-slate-500 border-b border-slate-200">
          <tr>
            <th class="text-left py-2">学号</th><th class="text-left py-2">姓名</th>
            <th class="text-right py-2">风险课程</th><th class="text-right py-2">挂科</th>
            <th class="text-right py-2">缺课</th><th class="text-right py-2">平均总评</th>
            <th class="text-left py-2">最近处理</th><th class="text-right py-2">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="s in shownStudents" :key="s.studentId" class="border-b border-slate-100">
            <td class="py-2 text-slate-500">{{ s.studentNo }}</td>
            <td class="py-2">{{ s.studentName }}</td>
            <td class="py-2 text-right" :class="s.riskCourseCount > 0 ? 'text-amber-600' : ''">{{ s.riskCourseCount }}</td>
            <td class="py-2 text-right" :class="s.failCourseCount > 0 ? 'text-red-600' : ''">{{ s.failCourseCount }}</td>
            <td class="py-2 text-right">{{ s.absentTotal }}</td>
            <td class="py-2 text-right">{{ s.avgTotalScore ?? '—' }}</td>
            <td class="py-2 text-xs text-slate-500">{{ s.latestInterventionText || '—' }}</td>
            <td class="py-2 text-right whitespace-nowrap">
              <button class="text-brand-600 hover:underline" @click="previewStudent(s)">预览</button>
              <button class="text-brand-600 hover:underline ml-2" @click="downloadStudent(s)">下载</button>
              <button class="text-slate-500 hover:underline ml-2" @click="processStudent(s)">处理</button>
            </td>
          </tr>
          <tr v-if="!shownStudents.length"><td colspan="8" class="py-6 text-center text-slate-400">没有学生</td></tr>
        </tbody>
      </table>
      </div>
      <div class="flex items-center justify-between mt-3 text-xs text-slate-500">
        <span>共 {{ studentTotal }} 条，第 {{ studentPage }} / {{ studentPages }} 页</span>
        <div class="flex gap-2">
          <button class="btn-ghost text-xs" :disabled="studentPage <= 1" @click="gotoStudent(studentPage - 1)">上一页</button>
          <button class="btn-ghost text-xs" :disabled="studentPage >= studentPages" @click="gotoStudent(studentPage + 1)">下一页</button>
        </div>
      </div>
    </div>

    <GroupReportModal
      :open="reportOpen"
      scope="ADMIN_CLASS"
      :target-id="adminClassId"
      :title="reportTitle"
      @open-student="openStudentFromReport"
      @close="reportOpen = false" />

    <CounselorStudentReportModal :open="studentReportOpen" :student="studentReportDetail"
                                :print-on-open="studentReportPrint"
                                @close="studentReportOpen = false; studentReportPrint = false" />
    <CounselorInterventionModal :open="interventionOpen" :student="interventionStudent"
                               @close="interventionOpen = false" @saved="load" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { counselorApi } from '../../api/counselor'
import GroupReportModal from '../../components/GroupReportModal.vue'
import CounselorStudentReportModal from '../../components/CounselorStudentReportModal.vue'
import CounselorInterventionModal from '../../components/CounselorInterventionModal.vue'

const route = useRoute()
const classes = ref([])
const students = ref([])
const studentPage = ref(1)
const studentSize = 20
const studentTotal = ref(0)
const studentPages = ref(1)
const adminClassId = ref(Number(route.query.adminClassId || 0))
const onlyRisky = ref(false)
const studentReportOpen = ref(false)
const studentReportPrint = ref(false)
const studentReportDetail = ref(null)
const interventionOpen = ref(false)
const interventionStudent = ref(null)
const reportOpen = ref(false)
const reportTitle = ref('')

function openReport() {
  if (!adminClassId.value) {
    toast('先在上方选择一个行政班', false)
    return
  }
  const c = classes.value.find((x) => x.adminClassId === adminClassId.value)
  reportTitle.value = c ? `${c.className} · 行政班学情报告` : '行政班学情报告'
  reportOpen.value = true
}

/** 报告里点学生名：关闭班级报告，打开该生的学期汇总报告 */
async function openStudentFromReport(p) {
  if (!p || !p.studentId) return
  reportOpen.value = false
  await previewStudent({ studentId: p.studentId, studentName: p.studentName })
}

function openStudentReport(d) {
  studentReportDetail.value = d
  studentReportPrint.value = false
  studentReportOpen.value = true
}

async function previewStudent(s) {
  try {
    openStudentReport(await counselorApi.studentDetail(s.studentId))
  } catch (e) { toast(e.message, false) }
}
async function downloadStudent(s) {
  try {
    studentReportDetail.value = await counselorApi.studentDetail(s.studentId)
    studentReportPrint.value = true
    studentReportOpen.value = true
  } catch (e) { toast(e.message, false) }
}
function processStudent(s) {
  interventionStudent.value = s
  interventionOpen.value = true
}

const message = ref('')
const ok = ref(true)

const shownStudents = computed(() => (onlyRisky.value
  ? students.value.filter((s) => s.riskCourseCount > 0)
  : students.value))
const classStats = computed(() => ({
  students: classes.value.reduce((n, c) => n + Number(c.studentCount || 0), 0),
  fail: classes.value.reduce((n, c) => n + Number(c.failCount || 0), 0),
  focus: classes.value.filter(c => c.classAlertLevel === 'SUGGEST' || c.classAlertLevel === 'FOCUS').length
}))

function toast(msg, isOk = true) {
  message.value = msg
  ok.value = isOk
  setTimeout(() => { if (message.value === msg) message.value = '' }, 3500)
}
function classLabel(c) {
  if (!c) return ''
  return c.gradeYear ? c.className + '（' + c.gradeYear + '级）' : c.className
}
function alertClass(level) {
  return {
    NONE: 'bg-emerald-50 text-emerald-600',
    SUGGEST: 'bg-amber-50 text-amber-600',
    FOCUS: 'bg-red-50 text-red-600'
  }[level]
}

async function loadStudents() {
  const r = await counselorApi.studentsPage({
    adminClassId: adminClassId.value || undefined,
    onlyRisky: onlyRisky.value,
    page: studentPage.value,
    size: studentSize
  })
  students.value = r.items || []
  studentTotal.value = r.total || 0
  studentPages.value = r.pages || 1
  studentPage.value = r.page || 1
}

async function load() {
  const o = await counselorApi.overview()
  classes.value = o.classes || []
  // 默认选中第一个行政班：否则 adminClassId 恒为 0，学生列表是全部班混在一起、
  // 「班级报告」按钮也永远不可用（原实现这里写成了 adminClassId.value = 0，等于没选）
  if (!adminClassId.value && classes.value.length) {
    adminClassId.value = classes.value[0].adminClassId
  }
  await loadStudents()
}

function onRiskyChange() {
  studentPage.value = 1
  loadStudents().catch((e) => toast(e.message, false))
}

function gotoStudent(p) {
  studentPage.value = p
  loadStudents().catch((e) => toast(e.message, false))
}

const currentClassName = computed(() => {
  const c = classes.value.find((x) => x.adminClassId === adminClassId.value)
  return c ? classLabel(c) : ''
})
async function pick(id) {
  adminClassId.value = id
  studentPage.value = 1
  await load()
}

onMounted(async () => {
  try { await load() } catch (e) { toast(e.message, false) }
})
</script>
