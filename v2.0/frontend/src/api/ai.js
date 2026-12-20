import { http, getToken } from './http'

/** 教师/辅导员查看学生课程报告（独立 ai_report 快照） */
export const staffReportApi = {
  list: (studentId) => http.get(`/reports/student/${studentId}`),
  detail: (studentId, reportId) => http.get(`/reports/student/${studentId}/${reportId}`),
  generate: (studentId, teachingClassId) =>
    http.post(`/reports/student/${studentId}/generate?teachingClassId=${teachingClassId}`, {}),
  pdf: (studentId, reportId) =>
    http.downloadWithPicker(`/reports/student/${studentId}/${reportId}/pdf`, `report-${reportId}.pdf`)
}

/**
 * 学生端 · 学习评价报告（AI）
 *
 * 数字全部由后端规则计算，模型只负责写"人话"；模型不可用时后端自动退回模板，
 * 所以这里的 source 字段只用来展示"AI 生成 / 规则生成"的标签，不影响可用性。
 */
export const reportApi = {
  list: () => http.get('/student/reports'),
  detail: (id) => http.get(`/student/reports/${id}`),
  generate: (body) => http.post('/student/reports/generate', body || {}),
  pdf: (id) => http.downloadWithPicker(`/student/reports/${id}/pdf`, `report-${id}.pdf`),
  feedback: (id, useful, reason) =>
    http.post(`/student/reports/${id}/feedback`, { useful, reason: reason || '' })
}

/** AI 通道体检（部署后用 curl http://localhost:8080/api/ai/health 也可以） */
export const aiApi = {
  health: () => http.get('/ai/health'),
  latestRun: (scene) => http.get('/ai/runs/latest?scene=' + encodeURIComponent(scene || ''))
}

/**
 * 群体报告（M8）：教学班（教师端）、行政班（辅导员端）、课程（教师端，全部教学班）
 * scope: 'CLASS' | 'ADMIN_CLASS' | 'OFFERING'
 */
const groupPath = (scope, id) => {
  if (scope === 'ADMIN_CLASS') return `/counselor/reports/admin-class/${id}`
  if (scope === 'OFFERING') return `/teacher/reports/offering/${id}`
  return `/teacher/reports/class/${id}`
}

export const groupReportApi = {
  latest: (scope, id) => http.get(`${groupPath(scope, id)}/latest`),
  generate: (scope, id) => http.post(groupPath(scope, id), {}),
  history: (scope, id, limit = 10) => http.get(`${groupPath(scope, id)}/history?limit=${limit}`),
  pdf: (scope, id) => http.downloadWithPicker(`${groupPath(scope, id)}/pdf`, `report-${scope}-${id}.pdf`)
}
/**
 * 预警解释卡（M9）
 * role: 'teacher' | 'student'
 */
const explainPath = (alertId, role) =>
  `${role === 'student' ? '/student' : '/teacher'}/alerts/${alertId}/explain`

export const alertExplainApi = {
  latest: (alertId, role = 'teacher') => http.get(explainPath(alertId, role)),
  generate: (alertId, role = 'teacher') => http.post(explainPath(alertId, role), {})
}
/** 干预闭环度量（M10）：role = 'admin' | 'counselor' */
export const interventionMetricsApi = {
  get: (role = 'admin', termId) =>
    http.get(`/${role === 'counselor' ? 'counselor' : 'admin'}/metrics/intervention` + (termId ? `?termId=${termId}` : ''))
}
/** 课程答疑（RAG，M11）：只能由学生端调用，回答带引用、无依据拒答 */
export const qaApi = {
  ask: (body) => http.post('/student/ai/qa', body || {}),
  stats: () => http.get('/student/ai/qa/stats'),
  stream: async (body, onEvent) => {
    const res = await fetch('/api/student/ai/qa/stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(getToken() ? { Authorization: 'Bearer ' + getToken() } : {})
      },
      body: JSON.stringify(body || {})
    })
    if (!res.ok || !res.body) throw new Error('流式回答失败')
    const reader = res.body.getReader()
    const decoder = new TextDecoder()
    let buf = ''
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      buf += decoder.decode(value, { stream: true })
      let idx
      while ((idx = buf.indexOf('\n\n')) >= 0) {
        const block = buf.slice(0, idx)
        buf = buf.slice(idx + 2)
        let name = 'message'
        let data = ''
        for (const line of block.split('\n')) {
          if (line.startsWith('event:')) name = line.slice(6).trim()
          else if (line.startsWith('data:')) data += line.slice(5).trim()
        }
        onEvent(name, data)
      }
    }
  },
  feedback: (runId, useful, reason) =>
    http.post('/student/ai/qa/feedback', { runId, useful, reason: reason || '' })
}

/**
 * AI 出题（M14）：按所选资料出题 → 五道闸门 → 审题草稿 → 采纳入卷
 * 成题责任链不变：草稿由模型出、由教师改，题目进试卷依旧走试卷保存接口。
 */
export const aiQuestionApi = {
  sources: (teachingClassId) => http.get(`/teacher/ai/questions/sources?teachingClassId=${teachingClassId}`),
  generate: (body) => http.post('/teacher/ai/questions/generate', body || {}),
  drafts: (teachingClassId, status) =>
    http.get(`/teacher/ai/questions/drafts?teachingClassId=${teachingClassId}` + (status ? `&status=${status}` : '')),
  updateDraft: (id, body) => http.post(`/teacher/ai/questions/drafts/${id}`, body || {}),
  reject: (id) => http.post(`/teacher/ai/questions/drafts/${id}/reject`, {}),
  adopt: (draftIds) => http.post('/teacher/ai/questions/adopt', { draftIds })
}

/**
 * AI 批改辅助（M15）：给填空/简答出建议分 + 评语。
 * 注意 apply 只留痕（记录教师最终用了多少分），真正写分仍走 paperApi.grade。
 */
export const gradingAssistApi = {
  suggest: (submissionId) => http.post(`/teacher/ai/grading/submissions/${submissionId}/suggest`, {}),
  list: (submissionId) => http.get(`/teacher/ai/grading/submissions/${submissionId}/suggestions`),
  apply: (id, body) => http.post(`/teacher/ai/grading/suggestions/${id}/apply`, body || {})
}


/** RAG 检索评测：管理员一键跑全文/向量/混合三组 */
export const ragEvalApi = {
  compare: (k = 4) => http.get(`/admin/ai/rag-eval/compare?k=${k}`),
  run: (mode = 'HYBRID', k = 4) => http.post(`/admin/ai/rag-eval?mode=${mode}&k=${k}`, {})
}


/** 服务端课程答疑会话 */
export const qaSessionApi = {
  list: (courseId) => http.get(`/student/ai/sessions?courseId=${courseId}`),
  create: (body) => http.post('/student/ai/sessions', body || {}),
  messages: (id) => http.get(`/student/ai/sessions/${id}/messages`),
  remove: (id) => http.delete(`/student/ai/sessions/${id}`)
}



