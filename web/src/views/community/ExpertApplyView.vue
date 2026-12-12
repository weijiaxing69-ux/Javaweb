<script setup>
import BackLink from '../../components/common/BackLink.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { applyExpert, listApplications } from '../../api/community'

const DIRECTION_OPTIONS = ['植物分类与鉴定', '动物分类与鉴定', '鸟类识别', '生态与保护生物学', '影像与声学识别']

const form = reactive({ direction: '', biography: '', fileIdsText: '' })
const mine = ref([])
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const notice = ref('')

const hasActive = computed(() => mine.value.some(item => ['PENDING', 'APPROVED'].includes(item.status)))
const latest = computed(() => mine.value[0] ?? null)

const STATUS = {
  PENDING: { label: '待审核', tone: 'wait' },
  APPROVED: { label: '已通过', tone: 'ok' },
  RETURNED: { label: '已退回', tone: 'warn' },
  REJECTED: { label: '未通过', tone: 'bad' }
}

function fileIds() {
  return form.fileIdsText.split(',').map(s => s.trim()).filter(Boolean).map(Number).filter(n => n > 0)
}

async function load() {
  loading.value = true
  try {
    const page = await listApplications({ pageSize: 20 })
    mine.value = page.items ?? []
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

async function submit() {
  error.value = ''
  notice.value = ''
  if (!form.direction.trim()) { error.value = '请填写申请的专业方向'; return }
  if (form.biography.trim().length < 10) { error.value = '个人简介至少填写 10 个字，说明专业背景'; return }
  saving.value = true
  try {
    await applyExpert({
      direction: form.direction.trim(),
      biography: form.biography.trim(),
      fileIds: fileIds()
    })
    notice.value = '申请已提交，管理员审核后会在站内通知你'
    form.direction = ''
    form.biography = ''
    form.fileIdsText = ''
    await load()
  } catch (exception) {
    error.value = exception.message
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-narrow">
    <BackLink to="/community" label="返回社区" />
    <header class="page-head">
      <p class="eyebrow">EXPERT APPLICATION</p>
      <h1>申请成为专家</h1>
      <p class="page-desc">注册用户可提交专业方向与证明材料，经系统管理员审核后获得专家角色，进入专家工作台。</p>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>

    <section v-if="!loading && latest" class="panel">
      <header class="panel-head"><h2>我的申请进度</h2><span>最近一次</span></header>
      <dl class="profile-facts">
        <div><dt>申请编号</dt><dd>#{{ latest.applicationNo ?? latest.id }}</dd></div>
        <div><dt>专业方向</dt><dd>{{ latest.direction }}</dd></div>
        <div>
          <dt>状态</dt>
          <dd>
            <span class="tag" :class="{ 'tag-off': STATUS[latest.status]?.tone === 'bad' }">
              {{ STATUS[latest.status]?.label ?? latest.status }}
            </span>
          </dd>
        </div>
        <div v-if="latest.reviewNote"><dt>审核意见</dt><dd>{{ latest.reviewNote }}</dd></div>
        <div><dt>提交时间</dt><dd>{{ latest.createdAt?.slice(0, 16).replace('T', ' ') }}</dd></div>
      </dl>
    </section>

    <section v-if="mine.length" class="panel">
      <header class="panel-head"><h2>历史申请</h2><span>{{ mine.length }} 条</span></header>
      <table class="wb-table">
        <thead><tr><th>编号</th><th>方向</th><th>状态</th><th>提交时间</th></tr></thead>
        <tbody>
          <tr v-for="row in mine" :key="row.id">
            <td class="mono">#{{ row.applicationNo ?? row.id }}</td>
            <td>{{ row.direction }}</td>
            <td><span class="tag">{{ STATUS[row.status]?.label ?? row.status }}</span></td>
            <td class="muted">{{ row.createdAt?.slice(0, 16).replace('T', ' ') ?? '—' }}</td>
          </tr>
        </tbody>
      </table>
    </section>

    <form class="form-card" @submit.prevent="submit">
      <h2>{{ hasActive ? '已有待审核或已通过的申请' : '提交新的专家申请' }}</h2>
      <p v-if="hasActive" class="form-hint">同一账号同时只能有一条待审核申请，已通过后无需重复提交。</p>
      <label>
        <span>专业方向</span>
        <input v-model="form.direction" list="direction-options" maxlength="120" placeholder="如：植物分类与鉴定" :disabled="hasActive" />
        <datalist id="direction-options">
          <option v-for="option in DIRECTION_OPTIONS" :key="option" :value="option" />
        </datalist>
      </label>
      <label>
        <span>个人简介（不少于 10 字）</span>
        <textarea v-model="form.biography" rows="5" maxlength="1000" placeholder="介绍专业背景、研究经历或相关成果" :disabled="hasActive" />
      </label>
      <label>
        <span>证明材料文件编号（可选，多个用逗号分隔）</span>
        <input v-model="form.fileIdsText" placeholder="如：101,102" :disabled="hasActive" />
      </label>
      <button type="submit" :disabled="saving || hasActive">{{ saving ? '提交中…' : '提交申请' }}</button>
    </form>
  </div>
</template>
