<template>
  <div class="view">
    <header class="head">
      <h2>问题反馈处理</h2>
      <p class="muted">收集并处理患者上报的问题及建议。</p>
    </header>

    <section class="card pad">
      <div v-if="loading" class="muted">加载中…</div>
      <p v-else-if="loadErr" class="err">{{ loadErr }}</p>
      <div v-else class="table-wrap">
        <table class="simple">
          <thead>
            <tr>
              <th>ID</th>
              <th>用户</th>
              <th>内容</th>
              <th>截图</th>
              <th>状态</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="f in list" :key="f.id">
              <td>{{ f.id }}</td>
              <td>{{ f.userId }}</td>
              <td class="clip">{{ f.content }}</td>
              <td>
                <button v-if="f.imageUrl" type="button" class="btn btn-ghost btn-sm" @click="viewImg(f)">查看</button>
                <span v-else class="muted">—</span>
              </td>
              <td>
                <span class="tag" :class="f.status === 1 ? 'done' : 'pending'">
                  {{ f.status === 1 ? '已回复' : '待处理' }}
                </span>
              </td>
              <td>
                <button
                  v-if="f.status === 0"
                  type="button"
                  class="btn btn-primary btn-sm"
                  @click="openReply(f)"
                >
                  回复
                </button>
                <span v-else class="muted small">—</span>
              </td>
            </tr>
          </tbody>
        </table>
        <p v-if="!list.length" class="muted empty">暂无反馈记录</p>
      </div>
    </section>

    <!-- 回复弹窗 -->
    <div v-if="modal" class="overlay" @click.self="modal = null">
      <div class="modal card">
        <h3>回复反馈 #{{ modal.id }}</h3>
        <div class="original">
          <p class="muted small original-content">{{ modal.content }}</p>
          <img v-if="modal.imageUrl" :src="resolveUploadUrl(modal.imageUrl)" class="original-img" alt="用户截图" @error="(e) => e.target.style.display='none'" />
        </div>
        <textarea v-model="replyText" class="textarea" rows="4" placeholder="输入回复内容…" />
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" @click="modal = null">取消</button>
          <button type="button" class="btn btn-primary" :disabled="!replyText.trim()" @click="doReply">
            提交回复
          </button>
        </div>
        <p v-if="err" class="err">{{ err }}</p>
      </div>
    </div>

    <!-- 图片查看弹窗 -->
    <div v-if="imgModal" class="overlay" @click.self="imgModal = null">
      <div class="modal card img-modal">
        <button type="button" class="close-btn" @click="imgModal = null">×</button>
        <h3>用户截图 - 反馈 #{{ imgModal.id }}</h3>
        <img :src="resolveUploadUrl(imgModal.imageUrl)" class="full-img" alt="用户截图" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import * as api from '@/api/doctor'
import { resolveUploadUrl } from '@/utils/uploadUrl'

const list = ref([])
const loading = ref(true)
const loadErr = ref('')
const modal = ref(null)
const imgModal = ref(null)
const replyText = ref('')
const err = ref('')

async function load() {
  loading.value = true
  loadErr.value = ''
  try {
    const page = await api.doctorFeedbackAll(1, 50)
    list.value = page.records || []
  } catch (e) {
    loadErr.value = e.message || '加载失败'
    list.value = []
  } finally {
    loading.value = false
  }
}

function viewImg(f) {
  imgModal.value = f
}

function openReply(f) {
  modal.value = f
  replyText.value = ''
  err.value = ''
}

async function doReply() {
  if (!modal.value || !replyText.value.trim()) return
  err.value = ''
  try {
    await api.doctorFeedbackReply(modal.value.id, replyText.value.trim())
    modal.value = null
    await load()
  } catch (e) {
    err.value = e.message
  }
}

onMounted(load)
</script>

<style scoped>
.view {
  max-width: 1060px;
}
.head {
  margin-bottom: 1.25rem;
}
.pad {
  padding: 1.5rem;
}
.clip {
  max-width: 240px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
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
.btn-sm {
  padding: 0.35rem 0.65rem;
  font-size: 0.82rem;
}
.empty {
  text-align: center;
  padding: 1.5rem;
}
.overlay {
  position: fixed;
  inset: 0;
  background: rgba(22, 56, 52, 0.35);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1rem;
  z-index: 50;
}
.modal {
  width: 100%;
  max-width: 480px;
  padding: 1.5rem;
}
.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  margin-top: 1rem;
}
.original {
  background: var(--primary-soft);
  border-radius: var(--radius-sm);
  padding: 0.75rem;
  margin-bottom: 0.75rem;
}
.original-content {
  margin: 0 0 0.5rem;
}
.original-img {
  width: 100%;
  max-height: 180px;
  object-fit: contain;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  display: block;
}
.img-modal { max-width: 640px; }
.full-img {
  width: 100%;
  max-height: 70vh;
  object-fit: contain;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  display: block;
  margin-top: 0.75rem;
}
.close-btn {
  position: absolute;
  top: 0.75rem;
  right: 0.75rem;
  background: none;
  border: none;
  font-size: 1.5rem;
  cursor: pointer;
  color: var(--text-muted);
  line-height: 1;
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
}
.close-btn:hover {
  background: var(--primary-soft);
  color: var(--primary);
}
.err {
  color: var(--danger);
  font-size: 0.85rem;
  margin-top: 0.5rem;
}
</style>