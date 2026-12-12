<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { ref, onMounted } from 'vue'
import { listVerifications, createVerification } from '../../api/community'

const items = ref([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const showCreate = ref(false)
const form = ref({ observationId: '', identifyTaskId: '', conclusion: 'CONFIRMED', opinion: '', concludedSpeciesId: '' })

async function load() {
  loading.value = true
  try {
    const data = await listVerifications({ page: page.value })
    items.value = data.items
    total.value = data.total
  } finally { loading.value = false }
}

async function submit() {
  if (!form.value.observationId && !form.value.identifyTaskId) return alert('请填写观察或识别任务编号（二选一）')
  if (!form.value.opinion.trim()) return alert('请填写判断依据')
  try {
    await createVerification({
      observationId: form.value.observationId || null,
      identifyTaskId: form.value.identifyTaskId || null,
      conclusion: form.value.conclusion,
      opinion: form.value.opinion,
      concludedSpeciesId: form.value.concludedSpeciesId || null
    })
  } catch (e) { return alert(e.message) }
  showCreate.value = false
  form.value = { observationId: '', identifyTaskId: '', conclusion: 'CONFIRMED', opinion: '', concludedSpeciesId: '' }
  load()
}

onMounted(load)
</script>

<template>
  <div class="verifications">
    <BackLink to="/community" label="返回社区" />
    <div class="toolbar">
      <button class="primary" @click="showCreate=true">出具复核结论</button>
    </div>
    <div v-if="loading" class="empty">加载中…</div>
    <div v-else-if="items.length===0" class="empty">暂无复核记录</div>
    <div v-else class="list">
      <div v-for="v in items" :key="v.id" class="card">
        <div class="line">
          <span class="conclusion">{{ v.conclusion }}</span>
          <span>观察 #{{ v.observationId || '—' }} / 识别 #{{ v.identifyTaskId || '—' }}</span>
        </div>
        <div class="opinion">{{ v.opinion }}</div>
      </div>
    </div>

    <div class="pager">
      <span>共 {{ total }} 条</span>
      <button :disabled="page<=1" @click="page--;load()">上一页</button>
      <button :disabled="page*20>=total" @click="page++;load()">下一页</button>
    </div>

    <div v-if="showCreate" class="modal">
      <div class="modal-box">
        <h3>出具专业复核结论</h3>
        <label>观察编号（或识别任务编号，二选一）</label>
        <input v-model="form.observationId" placeholder="observationId" />
        <input v-model="form.identifyTaskId" placeholder="identifyTaskId" />
        <label>结论</label>
        <select v-model="form.conclusion">
          <option value="CONFIRMED">确认</option>
          <option value="NEED_MATERIAL">需补充材料</option>
          <option value="UNCERTAIN">暂不能确定</option>
        </select>
        <label>确定物种编号（可选）</label>
        <input v-model="form.concludedSpeciesId" placeholder="concludedSpeciesId" />
        <label>判断依据与意见</label>
        <textarea v-model="form.opinion" rows="4" placeholder="判断依据"></textarea>
        <div class="actions">
          <button @click="showCreate=false">取消</button>
          <button class="primary" @click="submit">提交</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.verifications { padding: 16px; }
.toolbar { margin-bottom: 12px; }
.list { display: flex; flex-direction: column; gap: 8px; }
.card { border: 1px solid #ddd; border-radius: 6px; padding: 12px; }
.line { display: flex; gap: 12px; align-items: center; margin-bottom: 6px; }
.conclusion { font-weight: 600; color: #2b7a4b; }
.opinion { color: #666; }
button { padding: 6px 12px; cursor: pointer; }
button.primary { background: #2b7a4b; color: #fff; border: none; border-radius: 4px; }
.empty { color: #999; padding: 24px; text-align: center; }
.pager { display: flex; gap: 8px; align-items: center; margin-top: 12px; }
.modal { position: fixed; inset: 0; background: rgba(0,0,0,.4); display: flex; align-items: center; justify-content: center; }
.modal-box { background: #fff; padding: 20px; border-radius: 8px; width: 480px; display: flex; flex-direction: column; gap: 10px; }
.modal-box input, .modal-box select, .modal-box textarea { padding: 8px; }
.actions { display: flex; justify-content: flex-end; gap: 8px; }
</style>
