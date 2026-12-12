<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { setCurrentUser, clearCurrentUser } from '../../state/auth.js'
import {
  getCurrentUser,
  changeMyPassword,
  getAdminUsers,
  getMyExpertApplication,
  getMyExpertProfile,
  getPendingExpertApplications,
  login,
  logout,
  register,
  reviewExpertApplication,
  submitExpertApplication,
  updateMyProfile,
  updateUserStatus,
  grantUserRole,
  revokeUserRole
} from '../../api/identity/auth.js'

const router = useRouter()

// 登录表单数据
const username = ref('')
const password = ref('')
const displayName = ref('')
const email = ref('')
const profileDisplayName = ref('')
const profileEmail = ref('')
const oldPassword = ref('')
const newPassword = ref('')
const isRegisterMode = ref(false)

// 当前登录用户和专家申请状态
const currentUser = ref(null)
const application = ref(null)
const expertProfile = ref(null)
const direction = ref('')
const biography = ref('')
const pendingApplications = ref([])
const reviewNotes = ref({})
const adminUsers = ref([])
const roleInputs = ref({})

// 页面状态
const errorMessage = ref('')
const successMessage = ref('')
const loading = ref(false)

// 判断当前用户是否已经拥有专家角色
const isExpert = computed(() =>
  currentUser.value?.roleCodes?.includes('EXPERT') ?? false
)

// 管理审核区只对管理员角色显示；服务端仍会再次检查权限。
const isAdministrator = computed(() => {
  const roles = currentUser.value?.roleCodes ?? []
  return roles.includes('SYSTEM_ADMIN') || roles.includes('SUPER_ADMIN')
})

// 判断是否允许再次提交申请
const canApply = computed(() => {
  const status = application.value?.status
  return !status || status === 'RETURNED' || status === 'REJECTED'
})

function clearMessages() {
  errorMessage.value = ''
  successMessage.value = ''
}

// 读取当前用户、角色和最新申请状态。
async function loadCurrentUser() {
  clearMessages()

  try {
    currentUser.value = await getCurrentUser()
    setCurrentUser(currentUser.value)
    profileDisplayName.value = currentUser.value.displayName || ''
    profileEmail.value = currentUser.value.email || ''
    application.value = await getMyExpertApplication()
    // 只有已经拥有 EXPERT 角色的用户才查询正式专家资料。
    expertProfile.value = isExpert.value
      ? await getMyExpertProfile()
      : null
    if (isAdministrator.value) {
      pendingApplications.value = await getPendingExpertApplications()
      adminUsers.value = await getAdminUsers()
    } else {
      pendingApplications.value = []
      adminUsers.value = []
    }
  } catch (error) {
    currentUser.value = null
    application.value = null
    expertProfile.value = null
    pendingApplications.value = []
    adminUsers.value = []
    errorMessage.value = error.message
    if (error.status === 401) {
      clearCurrentUser()
      await router.replace('/login')
    }
  }
}

// 保存当前用户自己的个人资料。
async function handleProfileUpdate() {
  clearMessages()
  loading.value = true

  try {
    currentUser.value = await updateMyProfile(
      profileDisplayName.value.trim(),
      profileEmail.value.trim() || null
    )
    setCurrentUser(currentUser.value)
    successMessage.value = '个人资料已更新'
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 修改密码后后端会销毁 Session，因此清除页面中的登录状态。
async function handlePasswordChange() {
  clearMessages()
  loading.value = true

  try {
    await changeMyPassword(oldPassword.value, newPassword.value)
    clearCurrentUser()
    await router.replace('/login')
    currentUser.value = null
    application.value = null
    expertProfile.value = null
    oldPassword.value = ''
    newPassword.value = ''
    successMessage.value = '密码已修改，请使用新密码重新登录'
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 管理员切换普通账号状态，并刷新账号列表。
async function handleUserStatus(item) {
  clearMessages()
  loading.value = true

  try {
    const nextStatus = item.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
    await updateUserStatus(item.id, nextStatus)
    adminUsers.value = await getAdminUsers()
    successMessage.value = `账号已${nextStatus === 'ACTIVE' ? '启用' : '禁用'}`
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 管理员按输入的角色编码授予用户角色。
async function handleGrantRole(item) {
  clearMessages()
  loading.value = true

  try {
    const roleCode = (roleInputs.value[item.id] || '').trim().toUpperCase()
    await grantUserRole(item.id, roleCode)
    adminUsers.value = await getAdminUsers()
    successMessage.value = `已授予 ${roleCode}`
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 撤销单个用户角色。基本角色和超级管理员角色由后端拒绝修改。
async function handleRevokeRole(item, roleCode) {
  clearMessages()
  loading.value = true

  try {
    await revokeUserRole(item.id, roleCode)
    adminUsers.value = await getAdminUsers()
    successMessage.value = `已撤销 ${roleCode}`
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 提交一项审核决定，然后重新加载待审核列表。
async function handleReview(item, decision) {
  clearMessages()
  loading.value = true

  try {
    await reviewExpertApplication(
      item.id,
      decision,
      reviewNotes.value[item.id] || ''
    )
    successMessage.value = '审核已保存'
    pendingApplications.value = await getPendingExpertApplications()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 登录成功后，后端会通过 Servlet HttpSession 保存用户 ID。
async function handleLogin() {
  clearMessages()
  loading.value = true

  try {
    await login(username.value.trim(), password.value)
    await loadCurrentUser()
    successMessage.value = '登录成功'
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 注册成功后不自动授予专家角色，用户需要重新登录。
async function handleRegister() {
  clearMessages()
  loading.value = true

  try {
    await register(
      username.value.trim(),
      password.value,
      displayName.value.trim(),
      email.value.trim()
    )
    successMessage.value = '注册成功，请登录'
    isRegisterMode.value = false
    password.value = ''
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 提交专家认证申请。用户 ID 和申请状态由后端决定。
async function handleApplication() {
  clearMessages()
  loading.value = true

  try {
    application.value = await submitExpertApplication(
      direction.value.trim(),
      biography.value.trim()
    )
    direction.value = ''
    biography.value = ''
    successMessage.value = '申请已提交，当前状态为待审核'
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

// 退出登录并清空页面中的用户数据。
async function handleLogout() {
  clearMessages()

  try {
    await logout()
    clearCurrentUser()
    await router.replace('/login')
    currentUser.value = null
    application.value = null
    expertProfile.value = null
    adminUsers.value = []
    successMessage.value = '已退出登录'
  } catch (error) {
    errorMessage.value = error.message
  }
}

// 页面刷新后尝试用已有 Session 恢复登录状态。
onMounted(loadCurrentUser)
</script>

<template>
  <section class="identity-page">
    <div class="page-heading">
      <p class="eyebrow">IDENTITY</p>
      <h1>身份与权限</h1>
      <p>统一管理登录状态、角色信息和专家认证申请。</p>
    </div>

    <p v-if="errorMessage" class="notice error" role="alert">
      {{ errorMessage }}
    </p>
    <p v-if="successMessage" class="notice success" role="status">
      {{ successMessage }}
    </p>

    <div v-if="!currentUser" class="identity-panel">
      <h2>{{ isRegisterMode ? '注册' : '登录' }}</h2>
      <form
        class="identity-form"
        @submit.prevent="isRegisterMode ? handleRegister() : handleLogin()"
      >
        <label>
          账号
          <input v-model="username" autocomplete="username" required />
        </label>
        <label>
          密码
          <input
            v-model="password"
            type="password"
            autocomplete="current-password"
            required
          />
        </label>
        <label v-if="isRegisterMode">
          显示名称
          <input v-model="displayName" autocomplete="name" maxlength="80" required />
        </label>
        <label v-if="isRegisterMode">
          邮箱
          <input v-model="email" type="email" autocomplete="email" maxlength="254" />
        </label>
        <button type="submit" :disabled="loading">
          {{ loading ? '处理中...' : (isRegisterMode ? '注册' : '登录') }}
        </button>
      </form>
      <button type="button" class="link-button" @click="isRegisterMode = !isRegisterMode">
        {{ isRegisterMode ? '已有账号，返回登录' : '没有账号，去注册' }}
      </button>
    </div>

    <template v-else>
      <div class="identity-panel user-panel">
        <div>
          <p class="eyebrow">CURRENT USER</p>
          <h2>{{ currentUser.displayName || currentUser.username }}</h2>
          <p class="muted">{{ currentUser.username }} · {{ currentUser.email || '未填写邮箱' }}</p>
        </div>
        <button type="button" class="secondary-button" @click="handleLogout">
          退出登录
        </button>
      </div>

      <div class="identity-grid">
        <section class="identity-panel">
          <h2>修改个人资料</h2>
          <form class="identity-form" @submit.prevent="handleProfileUpdate">
            <label>
              显示名称
              <input v-model="profileDisplayName" maxlength="80" required />
            </label>
            <label>
              邮箱
              <input v-model="profileEmail" type="email" maxlength="254" />
            </label>
            <button type="submit" :disabled="loading">
              {{ loading ? '保存中...' : '保存资料' }}
            </button>
          </form>
        </section>

        <section class="identity-panel">
          <h2>修改密码</h2>
          <form class="identity-form" @submit.prevent="handlePasswordChange">
            <label>
              原密码
              <input v-model="oldPassword" type="password" autocomplete="current-password" required />
            </label>
            <label>
              新密码（8至64位）
              <input v-model="newPassword" type="password" minlength="8" maxlength="64" autocomplete="new-password" required />
            </label>
            <button type="submit" :disabled="loading">
              {{ loading ? '提交中...' : '修改密码' }}
            </button>
          </form>
        </section>
      </div>

      <div class="identity-grid">
        <section class="identity-panel">
          <h2>角色</h2>
          <div class="role-list">
            <span v-for="role in currentUser.roleCodes" :key="role" class="role-tag">
              {{ role }}
            </span>
          </div>
          <p v-if="isExpert" class="success-text">当前账号已具备专家角色。</p>
          <p v-else class="muted">当前账号尚未获得专家角色。</p>
        </section>

        <section class="identity-panel">
          <h2>专家认证</h2>
          <template v-if="application">
            <p>专业方向：{{ application.direction }}</p>
            <p>申请状态：<strong>{{ application.status }}</strong></p>
            <p v-if="application.reviewNote" class="muted">
              审核意见：{{ application.reviewNote }}
            </p>
          </template>
          <p v-else class="muted">尚未提交专家认证申请。</p>
        </section>
      </div>

      <section v-if="isExpert && expertProfile" class="identity-panel">
        <h2>我的专家资料</h2>
        <p>专业方向：{{ expertProfile.direction }}</p>
        <p>专家状态：<strong>{{ expertProfile.status }}</strong></p>
        <p>个人简介：{{ expertProfile.biography || '未填写' }}</p>
        <p class="muted">批准时间：{{ expertProfile.approvedAt || '未提供' }}</p>
      </section>

      <section v-if="canApply && !isExpert" class="identity-panel">
        <h2>提交认证申请</h2>
        <form class="identity-form" @submit.prevent="handleApplication">
          <label>
            专业方向
            <input v-model="direction" maxlength="160" required />
          </label>
          <label>
            个人简介
            <textarea v-model="biography" maxlength="2000" rows="5" />
          </label>
          <button type="submit" :disabled="loading">
            {{ loading ? '提交中...' : '提交申请' }}
          </button>
        </form>
      </section>

      <section v-if="isAdministrator" class="identity-panel">
        <h2>账号与角色管理</h2>
        <p class="muted">EXPERT 角色只能通过专家申请审核授予；SUPER_ADMIN 只能通过受控初始化流程建立；SYSTEM_ADMIN 角色仅超级管理员可调整。</p>
        <article v-for="item in adminUsers" :key="item.id" class="application-card">
          <h3>#{{ item.id }} · {{ item.displayName }}（{{ item.username }}）</h3>
          <p>邮箱：{{ item.email || '未填写' }} · 状态：<strong>{{ item.status }}</strong></p>
          <div class="role-list">
            <span v-for="role in item.roleCodes" :key="role" class="role-tag">
              {{ role }}
              <button
                v-if="role !== 'REGISTERED_USER' && role !== 'SUPER_ADMIN'"
                type="button"
                class="inline-button"
                :disabled="loading"
                @click="handleRevokeRole(item, role)"
              >撤销</button>
            </span>
          </div>
          <div class="review-actions">
            <button
              class="secondary-button"
              :disabled="loading"
              @click="handleUserStatus(item)"
            >{{ item.status === 'ACTIVE' ? '禁用账号' : '启用账号' }}</button>
            <input
              v-model="roleInputs[item.id]"
              aria-label="要授予的角色编码"
              placeholder="例如 EXPERT"
              maxlength="32"
            />
            <button :disabled="loading" @click="handleGrantRole(item)">授予角色</button>
          </div>
        </article>
      </section>

      <section v-if="isAdministrator" class="identity-panel">
        <h2>专家认证待审核</h2>
        <p v-if="pendingApplications.length === 0" class="muted">
          当前没有待审核申请。
        </p>
        <article
          v-for="item in pendingApplications"
          :key="item.id"
          class="application-card"
        >
          <h3>申请 #{{ item.id }} · 用户 {{ item.userId }}</h3>
          <p>申请批次：{{ item.applicationNo }}</p>
          <p>专业方向：{{ item.direction }}</p>
          <p>个人简介：{{ item.biography || '未填写' }}</p>
          <label class="review-note">
            审核意见
            <textarea
              v-model="reviewNotes[item.id]"
              maxlength="2000"
              rows="3"
            />
          </label>
          <div class="review-actions">
            <button :disabled="loading" @click="handleReview(item, 'APPROVED')">
              通过
            </button>
            <button class="secondary-button" :disabled="loading" @click="handleReview(item, 'RETURNED')">
              退回修改
            </button>
            <button class="danger-button" :disabled="loading" @click="handleReview(item, 'REJECTED')">
              拒绝
            </button>
          </div>
        </article>
      </section>
    </template>
  </section>
</template>

<style scoped>
:global(:root) {
  --identity-ink: #18392f;
  --identity-muted: #718178;
  --identity-green: #286348;
  --identity-green-dark: #1d5039;
  --identity-line: #dce7df;
  --identity-surface: #ffffff;
}

.identity-page {
  position: relative;
  isolation: isolate;
  width: min(100%, 1080px);
  margin: 0 auto;
  padding: clamp(20px, 4vw, 46px);
  color: var(--identity-ink);
  background:
    radial-gradient(ellipse at 92% 0%, rgba(211, 231, 216, .58), transparent 34%),
    linear-gradient(180deg, #f7faf7 0%, #f3f7f3 100%);
  border: 1px solid #e5ece6;
  border-radius: 24px;
  box-shadow: 0 22px 60px rgba(26, 58, 43, .08);
}

.page-heading {
  position: relative;
  margin: 0 0 26px;
  padding: 4px 0 24px;
  border-bottom: 1px solid rgba(40, 99, 72, .16);
}

.eyebrow {
  margin: 0 0 9px;
  color: #638271;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: .18em;
}

.page-heading h1 {
  margin: 0;
  color: #18392f;
  font-size: clamp(28px, 4vw, 38px);
  font-weight: 750;
  letter-spacing: -.04em;
  line-height: 1.15;
}

.page-heading > p:last-child {
  max-width: 620px;
  margin: 10px 0 0;
  color: #6c7d73;
  font-size: 15px;
  line-height: 1.7;
}

.identity-panel {
  min-width: 0;
  margin-top: 18px;
  padding: clamp(18px, 3vw, 26px);
  background: var(--identity-surface);
  border: 1px solid var(--identity-line);
  border-radius: 18px;
  box-shadow: 0 8px 24px rgba(29, 74, 51, .045);
  transition: border-color .2s ease, box-shadow .2s ease, transform .2s ease;
}

.identity-panel:hover {
  border-color: #c8d9cc;
  box-shadow: 0 12px 30px rgba(29, 74, 51, .075);
}

.identity-panel h2 {
  margin: 0 0 17px;
  color: #214b39;
  font-size: 19px;
  font-weight: 700;
  letter-spacing: -.02em;
}

.identity-panel h3 {
  margin: 0 0 10px;
  color: #274b3a;
  font-size: 16px;
}

.identity-panel p {
  line-height: 1.65;
}

.identity-form {
  display: grid;
  width: min(100%, 560px);
  gap: 16px;
}

.identity-form label,
.review-note {
  display: grid;
  gap: 7px;
  color: #385749;
  font-size: 13px;
  font-weight: 650;
}

.identity-form input,
.identity-form textarea,
.review-note textarea,
.review-actions input {
  width: 100%;
  min-width: 0;
  padding: 11px 13px;
  color: #203d31;
  background: #fbfdfb;
  border: 1px solid #d6e2d9;
  border-radius: 10px;
  outline: none;
  font: inherit;
  font-size: 14px;
  transition: border-color .18s ease, box-shadow .18s ease, background .18s ease;
}

.identity-form input::placeholder,
.identity-form textarea::placeholder,
.review-actions input::placeholder {
  color: #9aa9a0;
}

.identity-form input:focus,
.identity-form textarea:focus,
.review-note textarea:focus,
.review-actions input:focus {
  background: #fff;
  border-color: #6e9b7c;
  box-shadow: 0 0 0 4px rgba(71, 132, 91, .12);
}

.identity-form textarea,
.review-note textarea {
  resize: vertical;
  line-height: 1.55;
}

.identity-page button {
  min-height: 42px;
  padding: 10px 17px;
  color: #fff;
  background: linear-gradient(135deg, #347553, #245d41);
  border: 1px solid transparent;
  border-radius: 10px;
  box-shadow: 0 5px 12px rgba(37, 94, 65, .14);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: transform .16s ease, box-shadow .16s ease, filter .16s ease;
}

.identity-page button:hover:not(:disabled) {
  filter: brightness(1.04);
  box-shadow: 0 8px 17px rgba(37, 94, 65, .2);
  transform: translateY(-1px);
}

.identity-page button:active:not(:disabled) {
  transform: translateY(0);
}

.identity-page button:focus-visible {
  outline: 3px solid rgba(67, 127, 85, .3);
  outline-offset: 3px;
}

.identity-page button:disabled {
  opacity: .58;
  cursor: wait;
}

.identity-page .secondary-button,
.identity-page .link-button {
  color: #2b6245;
  background: #f1f7f2;
  border-color: #cfdfd2;
  box-shadow: none;
}

.identity-page .link-button {
  margin-top: 14px;
  padding-inline: 4px;
  background: transparent;
  border: 0;
  text-decoration: underline;
  text-underline-offset: 3px;
}

.identity-page .danger-button {
  background: linear-gradient(135deg, #b74a42, #963b35);
  box-shadow: 0 5px 12px rgba(150, 59, 53, .13);
}

.identity-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
  align-items: stretch;
}

.user-panel {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  background:
    linear-gradient(115deg, rgba(232, 244, 234, .9), rgba(255, 255, 255, .98) 62%);
}

.user-panel h2 {
  margin-bottom: 5px;
  font-size: 23px;
}

.user-panel .muted {
  margin: 0;
}

.role-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.role-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 10px;
  color: #285d40;
  background: #edf6ef;
  border: 1px solid #d6e9d9;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.identity-page .inline-button {
  min-height: 24px;
  padding: 2px 7px;
  color: #7d4039;
  background: #fff4f2;
  border-color: #f0d8d4;
  box-shadow: none;
  font-size: 11px;
}

.muted {
  color: var(--identity-muted);
}

.success-text {
  color: #26704a;
  font-weight: 650;
}

.application-card {
  margin-top: 16px;
  padding: 17px;
  background: #fbfdfb;
  border: 1px solid #e2ebe4;
  border-radius: 13px;
}

.application-card + .application-card {
  margin-top: 12px;
}

.review-note {
  width: min(100%, 620px);
  margin-top: 14px;
}

.review-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 9px;
  margin-top: 14px;
}

.review-actions input {
  width: min(100%, 220px);
}

.notice {
  margin: 16px 0;
  padding: 13px 16px;
  border: 1px solid transparent;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.5;
}

.notice.error {
  color: #8b332e;
  background: #fff4f2;
  border-color: #f0d4d0;
}

.notice.success {
  color: #286744;
  background: #eff8f0;
  border-color: #d1e8d5;
}

@media (max-width: 720px) {
  .identity-page {
    padding: 20px 15px;
    border-radius: 17px;
  }

  .identity-grid {
    grid-template-columns: 1fr;
    gap: 0;
  }

  .user-panel {
    align-items: flex-start;
    flex-direction: column;
  }

  .review-actions {
    align-items: stretch;
  }

  .review-actions > button {
    flex: 1 1 auto;
  }

  .review-actions input {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .identity-panel,
  .identity-page button,
  .identity-form input,
  .identity-form textarea,
  .review-note textarea,
  .review-actions input {
    transition: none;
  }
}
</style>
