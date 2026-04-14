import axios from 'axios'

/**
 * 开发：默认 baseURL=/api，由 Vite 代理到后端（见 vite.config.js）
 * 生产/直连：构建前设置 VITE_API_BASE，例如 http://your-api.com:9879（无尾斜杠）
 */
const baseURL = import.meta.env.VITE_API_BASE || '/api'

const http = axios.create({
  baseURL,
  timeout: 60000,
})

http.interceptors.request.use((config) => {
  const token = sessionStorage.getItem('token')
  if (token) {
    config.headers.token = token
  }
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && typeof body.code === 'number') {
      if (body.code !== 200) {
        return Promise.reject(new Error(body.message || '请求失败'))
      }
      return body.data
    }
    return body
  },
  (err) => {
    // 401 unauthorized — clear session and redirect to login
    if (err.response?.status === 401) {
      sessionStorage.removeItem('token')
      sessionStorage.removeItem('user')
      window.location.href = '/login'
      return Promise.reject(new Error('登录已过期，请重新登录'))
    }
    const d = err.response?.data
    let msg = err.message || '网络错误'
    if (d && typeof d === 'object' && d.message) msg = d.message
    else if (typeof d === 'string' && d.trim()) msg = d.trim()
    else if (err.code === 'ECONNABORTED') msg = '请求超时，请重试'
    return Promise.reject(new Error(msg))
  }
)

export default http
