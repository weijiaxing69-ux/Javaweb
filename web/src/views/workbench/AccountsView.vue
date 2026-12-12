<script setup>
import { computed, onMounted, ref } from 'vue'
import { authState } from '../../state/auth.js'
import { isAdmin, hasRole, ROLE_LABELS } from '../../config/navigation.js'
import { getAdminUsers, updateUserStatus } from '../../api/identity/auth.js'
import { fieldwork, write } from '../../api/fieldwork/index.js'

const user = computed(() => authState.user)
const adminMode = computed(() => isAdmin(user.value))
const canManageOrganization = computed(() => hasRole(user.value, 'ORG_MANAGER'))

const rows = ref([])
const loading = ref(true)
const error = ref('')
const notice = ref('')
const savingId = ref(null)

function roleText(roles = []) {
  return roles.map(role => ROLE_LABELS[role] ?? role).join('、') || '注册用户'
}

function statusText(status) {
  return status === 'ACTIVE' ? '正常' : status === 'DISABLED' ? '已禁用' : status
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    if (adminMode.value) {
      rows.value = (await getAdminUsers()) ?? []
    } else if (canManageOrganization.value) {
      const page = await fieldwork('/members?pageSize=100')
      rows.value = (page.items ?? []).map(row => ({
        id: row.id,
        username: row.userId,
        displayName: row.displayName || `账号 ${row.userId}`,
        status: row.status,
        duty: row.duty,
        roleCodes: row.duty === 'MANAGER' ? ['ORG_MANAGER'] : ['FIELD_WORKER']
      }))
    }
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}

async function toggleStatus(row) {
  if (!adminMode.value || savingId.value) return
  const next = row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  if (!confirm(`确认将账号「${row.username}」${next === 'ACTIVE' ? '恢复' : '禁用'}？`)) return
  savingId.value = row.id
  error.value = ''
  notice.value = ''
  try {
    await updateUserStatus(row.id, next)
    row.status = next
    notice.value = `已${next === 'ACTIVE' ? '恢复' : '禁用'}账号 ${row.username}`
  } catch (exception) {
    error.value = exception.message
  } finally {
    savingId.value = null
  }
}

onMounted(load)
</script>

<template>
  <div class="wb-page">
    <header class="wb-page-head">
      <div>
        <p class="eyebrow">ACCOUNTS</p>
        <h1>账号与单位</h1>
        <p class="wb-page-desc">
          {{ adminMode ? '系统管理员可查询账号、调整启用状态；角色授权在账号详情中维护。' : '单位管理者只能维护本单位成员，跨单位账号不可见。' }}
        </p>
      </div>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="notice" class="success" role="status">{{ notice }}</p>
    <p v-if="loading" class="wb-loading">正在读取账号…</p>

    <section v-else class="panel">
      <table class="wb-table">
        <thead>
          <tr>
            <th>账号</th><th>姓名</th><th>角色</th><th>状态</th>
            <th v-if="adminMode">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in rows" :key="row.id">
            <td class="mono">{{ row.username }}</td>
            <td>{{ row.displayName }}</td>
            <td>{{ roleText(row.roleCodes) }}</td>
            <td><span class="tag" :class="{ 'tag-off': row.status !== 'ACTIVE' }">{{ statusText(row.status) }}</span></td>
            <td v-if="adminMode">
              <button
                type="button"
                class="link-btn"
                :class="{ danger: row.status === 'ACTIVE' }"
                :disabled="savingId === row.id"
                @click="toggleStatus(row)"
              >{{ row.status === 'ACTIVE' ? '禁用' : '恢复' }}</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="5" class="panel-empty">暂无账号数据</td></tr>
        </tbody>
      </table>
    </section>
  </div>
</template>
