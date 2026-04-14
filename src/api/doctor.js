import http from './http'

export function doctorChatSessions() {
  return http.get('/doctor/chat/sessions')
}

export function doctorChatReply(body) {
  return http.post('/doctor/chat/reply', body)
}

export function doctorChatMessages(sessionId) {
  return http.get(`/doctor/chat/${sessionId}/messages`)
}

export function doctorRecordList(page = 1, pageSize = 10, userId) {
  return http.get('/doctor/record/list', { params: { page, pageSize, userId } })
}

export function doctorAddAdvice(recordId, advice) {
  return http.post(`/doctor/record/${recordId}/advice`, { advice })
}

export function doctorDetectionByUser(userId, page = 1, pageSize = 10) {
  return http.get(`/doctor/record/detection/${userId}`, { params: { page, pageSize } })
}

export function doctorFeedbackPending(page = 1, pageSize = 10) {
  return http.get('/doctor/feedback/list', { params: { page, pageSize } })
}

export function doctorFeedbackAll(page = 1, pageSize = 10) {
  return http.get('/doctor/feedback/all', { params: { page, pageSize } })
}

export function doctorFeedbackReply(id, reply) {
  return http.post(`/doctor/feedback/${id}/reply`, { reply })
}

export function adminUserList(page = 1, pageSize = 10, role) {
  return http.get('/admin/user/list', { params: { page, pageSize, role } })
}

export function adminUserStatus(id, status) {
  return http.put(`/admin/user/${id}/status`, null, { params: { status } })
}

export function adminStatistics() {
  return http.get('/admin/statistics')
}

// ===== 医生端病情趋势分析 =====
export function doctorPatientTrend(userId) {
  return http.get(`/doctor/record/trend/${userId}`)
}

// ===== 模型训练管理 =====
export function getTrainingStatus() {
  return http.get('/training/status')
}

export function getTrainingHistory() {
  return http.get('/training/history')
}

export function triggerTraining(triggerType = 'MANUAL') {
  return http.post('/training/trigger', null, { params: { triggerType } })
}

export function deployModel(jobId) {
  return http.post(`/training/deploy/${jobId}`)
}

export function getTrainingJob(jobId) {
  return http.get(`/training/job/${jobId}`)
}
