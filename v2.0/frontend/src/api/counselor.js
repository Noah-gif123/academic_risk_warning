import { http } from './http'

/** 导员端：看板 / 名单与单科详情 / 干预记录 / 问卷 / 通知 */
export const counselorApi = {
  profile: () => http.get('/counselor/profile'),
  terms: () => http.get('/counselor/terms'),
  overview: (termId) => http.get('/counselor/overview' + (termId ? `?termId=${termId}` : '')),
  students: (params = {}) => {
    const q = new URLSearchParams()
    if (params.adminClassId) q.set('adminClassId', params.adminClassId)
    if (params.termId) q.set('termId', params.termId)
    const s = q.toString()
    return http.get('/counselor/students' + (s ? '?' + s : ''))
  },
  studentsPage: (params = {}) => {
    const q = new URLSearchParams()
    if (params.adminClassId) q.set('adminClassId', params.adminClassId)
    if (params.termId) q.set('termId', params.termId)
    if (params.onlyRisky) q.set('onlyRisky', 'true')
    q.set('page', params.page || 1)
    q.set('size', params.size || 20)
    return http.get('/counselor/students/page?' + q.toString())
  },
  // termId 可选：不传=当前学期（与学生端「我的课程」同口径）；传 4/5/8 可查历史与合成学期
  studentDetail: (studentId, termId) => http.get(`/counselor/students/${studentId}` + (termId ? `?termId=${termId}` : '')),
  termReportLatest: (studentId) => http.get(`/counselor/reports/students/${studentId}/term-report/latest`),
  termReportGenerate: (studentId) => http.post(`/counselor/reports/students/${studentId}/term-report`, {}),
  termReportHistory: (studentId) => http.get(`/counselor/reports/students/${studentId}/term-report/history`),
  termReportPdf: (studentId) => http.downloadWithPicker(`/counselor/reports/students/${studentId}/term-report/pdf`, `student-term-${studentId}.pdf`),
  addIntervention: (body) => http.post('/counselor/interventions', body),
  refer: (id, note) => http.post(`/counselor/interventions/${id}/refer`, { note }),
  terminate: (id, reason) => http.post(`/counselor/interventions/${id}/terminate`, { reason }),
  interventionRecords: (adminClassId) =>
    http.get('/counselor/intervention-records' + (adminClassId ? `?adminClassId=${adminClassId}` : '')),
  questionnaires: (termId) => http.get('/counselor/questionnaires' + (termId ? `?termId=${termId}` : '')),
  offeringOptions: (termId) => http.get('/counselor/offering-options' + (termId ? `?termId=${termId}` : '')),
  publishQuestionnaire: (body) => http.post('/counselor/questionnaires', body),
  notices: () => http.get('/counselor/notices'),
  markRead: (id) => http.post(`/counselor/notices/${id}/read`)
}
