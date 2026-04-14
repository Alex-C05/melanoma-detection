import http from './http'

export function analyzeImage(file) {
  const fd = new FormData()
  fd.append('file', file)
  return http.post('/detection/analyze', fd, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

export function detectionHistory(page = 1, pageSize = 10) {
  return http.get('/detection/history', { params: { page, pageSize } })
}

export function detectionDetail(id) {
  return http.get(`/detection/${id}`)
}

export function medicalList(page = 1, pageSize = 10) {
  return http.get('/patient/medical/list', { params: { page, pageSize } })
}

export function chatSend(body) {
  return http.post('/chat/send', body)
}

export function chatSessions() {
  return http.get('/chat/sessions')
}

export function chatMessages(sessionId) {
  return http.get(`/chat/${sessionId}/messages`)
}

export function chatClose(sessionId) {
  return http.post(`/chat/${sessionId}/close`)
}

export function knowledgeList(page = 1, pageSize = 10, keyword) {
  return http.get('/knowledge/list', { params: { page, pageSize, keyword } })
}

export function knowledgeDetail(id) {
  return http.get(`/knowledge/${id}`)
}

// ===== 通用文件上传 ======
export function uploadImage(file) {
  const fd = new FormData()
  fd.append('image', file)
  return http.post('/user/upload-string', fd, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

export function feedbackSubmit(body) {
  return http.post('/feedback/submit', body)
}

export function feedbackList(page = 1, pageSize = 10) {
  return http.get('/feedback/list', { params: { page, pageSize } })
}

// ===== 检测结果反馈（用户对AI结果点赞/点叉） =====
export function submitDetectionFeedback(body) {
  return http.post('/detection-feedback/submit', body)
}

export function getDetectionFeedback(detectionId) {
  return http.get('/detection-feedback/get', { params: { detectionId } })
}

// ===== 病情趋势分析 =====
export function detectionTrend() {
  return http.get('/detection-trend/my')
}
