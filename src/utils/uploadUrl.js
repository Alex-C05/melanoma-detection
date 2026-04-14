/**
 * 规范上传图片在浏览器中的地址（开发环境走 Vite /uploads 代理，生产可与站同源）。
 * 兼容历史错误数据：曾把 Windows 绝对路径整段写入库，或拼成 /uploads/D:/... 等无效 URL。
 */
export function resolveUploadUrl(url) {
  if (url == null || url === '') return ''
  const s = String(url).trim()
  if (/^https?:\/\//i.test(s)) return s
  const norm = s.replace(/\\/g, '/')
  if (/^\/uploads\/[^/]+\.(jpe?g|png|gif|webp)$/i.test(norm)) return norm
  const parts = norm.split('/').filter(Boolean)
  for (let i = parts.length - 1; i >= 0; i--) {
    const p = parts[i]
    if (/\.(jpe?g|png|gif|webp)$/i.test(p) && !/^[a-zA-Z]:$/.test(p)) {
      return '/uploads/' + p
    }
  }
  const last = parts[parts.length - 1] || ''
  if (last) return '/uploads/' + last
  return norm.startsWith('/') ? norm : '/' + norm
}
