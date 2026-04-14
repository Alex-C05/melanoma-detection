<template>
  <div class="view">
    <header class="head">
      <h2>问题上报</h2>
      <p class="muted">描述您遇到的问题，并可上传相关截图辅助说明。</p>
    </header>

    <section class="card pad">
      <h3>提交上报</h3>
      <div class="field">
        <label class="label">问题描述</label>
        <textarea v-model="form.content" class="textarea" placeholder="请描述您遇到的问题…" />
      </div>

      <!-- 图片上传 -->
      <div class="field">
        <label class="label">截图上传（选填，支持 JPG/PNG/WebP）</label>
        <div class="upload-row">
          <label class="upload-btn" :class="{ hasfile: preview }">
            <input type="file" accept="image/*" class="hidden" @change="onFile" />
            <img v-if="preview" :src="preview" class="thumb-preview" alt="预览" />
            <span v-else class="upload-hint">点击选择图片</span>
          </label>
          <button v-if="preview" type="button" class="btn btn-ghost btn-sm" @click="clearImg">移除</button>
        </div>
      </div>

      <button type="button" class="btn btn-primary"
        :disabled="submitting || !form.content.trim() || uploading"
        @click="submit">
        {{ uploading ? '上传中…' : (submitting ? '提交中…' : '提交') }}
      </button>
      <p v-if="msg" class="err">{{ msg }}</p>
    </section>

    <section class="card pad">
      <h3>我的上报</h3>
      <div v-if="loading" class="muted">加载中…</div>
      <ul v-else class="feed-list">
        <li v-for="f in list" :key="f.id" class="feed-item">
          <div class="feed-top">
            <span class="tag" :class="f.status === 1 ? 'done' : 'pending'">
              {{ f.status === 1 ? '已回复' : '待处理' }}
            </span>
            <time class="muted small">{{ formatTime(f.createTime) }}</time>
          </div>
          <p class="content">{{ f.content }}</p>
          <img v-if="f.imageUrl" :src="resolveUploadUrl(f.imageUrl)" class="feed-img" alt="附件截图" @error="(e) => e.target.style.display='none'" />
          <p v-if="f.reply" class="reply"><strong>回复：</strong>{{ f.reply }}</p>
        </li>
      </ul>
      <p v-if="!loading && !list.length" class="muted">暂无记录</p>
    </section>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import * as api from '@/api/patient'
import { resolveUploadUrl } from '@/utils/uploadUrl'

const form = reactive({ content: '', imageUrl: '' })
const submitting = ref(false)
const uploading = ref(false)
const msg = ref('')
const list = ref([])
const loading = ref(true)
const preview = ref('')
const imgFile = ref(null)

function onFile(e) {
  const f = e.target.files?.[0]
  if (!f) return
  clearImg()
  imgFile.value = f
  preview.value = URL.createObjectURL(f)
}

function clearImg() {
  imgFile.value = null
  if (preview.value) URL.revokeObjectURL(preview.value)
  preview.value = ''
  form.imageUrl = ''
}

async function submit() {
  msg.value = ''
  if (!form.content.trim()) return

  // 先上传图片（如有）
  if (imgFile.value) {
    uploading.value = true
    try {
      const res = await api.uploadImage(imgFile.value)
      form.imageUrl = res || ''
    } catch {
      msg.value = '图片上传失败，请重试'
      uploading.value = false
      return
    }
    uploading.value = false
  }

  submitting.value = true
  try {
    await api.feedbackSubmit({
      content: form.content.trim(),
      imageUrl: form.imageUrl || undefined,
    })
    form.content = ''
    clearImg()
    await loadList()
  } catch (e) {
    msg.value = e.message
  } finally {
    submitting.value = false
  }
}

async function loadList() {
  loading.value = true
  try {
    const page = await api.feedbackList(1, 30)
    list.value = page.records || []
  } finally {
    loading.value = false
  }
}

function formatTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

onMounted(loadList)
</script>

<style scoped>
.view {
  max-width: 720px;
}
.head {
  margin-bottom: 1.25rem;
}
.pad {
  padding: 1.5rem;
  margin-bottom: 1rem;
}
.pad h3 {
  margin-bottom: 1rem;
}
.field {
  margin-bottom: 1.1rem;
}
.label {
  display: block;
  margin-bottom: 0.4rem;
  font-size: 0.88rem;
  font-weight: 500;
}
.upload-row {
  display: flex;
  align-items: center;
  gap: 0.75rem;
}
.upload-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 80px;
  min-height: 80px;
  border: 2px dashed var(--border);
  border-radius: var(--radius);
  cursor: pointer;
  overflow: hidden;
  transition: border-color 0.15s, background 0.15s;
  background: #fafcfb;
}
.upload-btn:hover, .upload-btn.hasfile {
  border-color: var(--primary);
  background: var(--primary-soft);
}
.hidden {
  display: none;
}
.upload-hint {
  font-size: 0.8rem;
  color: var(--text-muted);
  padding: 0.5rem;
  text-align: center;
}
.thumb-preview {
  width: 80px;
  height: 80px;
  object-fit: cover;
  display: block;
}
.btn-sm {
  padding: 0.3rem 0.55rem;
  font-size: 0.8rem;
}
.feed-list {
  list-style: none;
  margin: 0;
  padding: 0;
}
.feed-item {
  padding: 1rem 0;
  border-bottom: 1px solid var(--border);
}
.feed-item:last-child {
  border-bottom: none;
}
.feed-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.5rem;
}
.tag {
  display: inline-block;
  padding: 0.15rem 0.45rem;
  border-radius: 4px;
  font-size: 0.75rem;
  font-weight: 500;
}
.tag.done { background: #e8f5e9; color: #2e7d32; }
.tag.pending { background: #fff3e0; color: #e65100; }
.content {
  margin: 0 0 0.5rem;
  line-height: 1.55;
}
.feed-img {
  width: 100%;
  max-height: 200px;
  object-fit: contain;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  display: block;
  margin-bottom: 0.5rem;
}
.reply {
  margin: 0.75rem 0 0;
  padding: 0.65rem 0.75rem;
  background: var(--primary-soft);
  border-radius: var(--radius-sm);
  font-size: 0.9rem;
}
.err {
  color: var(--danger);
  font-size: 0.85rem;
  margin-top: 0.5rem;
}
</style>