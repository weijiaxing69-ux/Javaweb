<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { authState, setCurrentUser } from '../../state/auth.js'
import { updateMyProfile, changeMyPassword } from '../../api/identity/auth.js'
import { displayRole } from '../../config/navigation.js'

const route = useRoute()
const router = useRouter()

const user = computed(() => authState.user)
const tab = ref(route.query.tab === 'password' ? 'password' : 'profile')

const profileForm = reactive({
  displayName: user.value?.displayName || '',
  email: user.value?.email || ''
})
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const savingProfile = ref(false)
const savingPassword = ref(false)
const profileMessage = ref('')
const passwordMessage = ref('')
const profileError = ref('')
const passwordError = ref('')

function switchTab(next) {
  tab.value = next
  router.replace({ path: '/profile', query: next === 'password' ? { tab: 'password' } : {} })
}

async function saveProfile() {
  profileError.value = ''
  profileMessage.value = ''
  savingProfile.value = true
  try {
    const updated = await updateMyProfile(profileForm.displayName.trim(), profileForm.email.trim() || null)
    // 接口返回最新用户资料时同步全局状态，顶栏姓名立即更新。
    if (updated) setCurrentUser({ ...user.value, ...updated })
    profileMessage.value = '个人资料已保存'
  } catch (exception) {
    profileError.value = exception.message
  } finally {
    savingProfile.value = false
  }
}

async function savePassword() {
  passwordError.value = ''
  passwordMessage.value = ''
  if (passwordForm.newPassword !== passwordForm.confirm) {
    passwordError.value = '两次输入的新密码不一致'
    return
  }
  savingPassword.value = true
  try {
    await changeMyPassword(passwordForm.oldPassword, passwordForm.newPassword)
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirm = ''
    passwordMessage.value = '密码已修改，请使用新密码重新登录'
  } catch (exception) {
    passwordError.value = exception.message
  } finally {
    savingPassword.value = false
  }
}
</script>

<template>
  <div class="page-narrow">
    <header class="page-head">
      <p class="eyebrow">ACCOUNT</p>
      <h1>个人信息</h1>
      <p class="page-desc">维护显示名称与邮箱，或修改登录密码。账号与角色由管理员维护。</p>
    </header>

    <section class="profile-card">
      <span class="profile-avatar">{{ (user?.displayName || user?.username || '用').slice(0, 1) }}</span>
      <div>
        <strong>{{ user?.displayName }}</strong>
        <span class="muted">{{ user?.username }} · {{ displayRole(user) }}</span>
      </div>
    </section>

    <div class="tab-bar" role="tablist">
      <button type="button" role="tab" :aria-selected="tab === 'profile'" :class="{ active: tab === 'profile' }" @click="switchTab('profile')">基本资料</button>
      <button type="button" role="tab" :aria-selected="tab === 'password'" :class="{ active: tab === 'password' }" @click="switchTab('password')">修改密码</button>
    </div>

    <form v-if="tab === 'profile'" class="form-card" @submit.prevent="saveProfile">
      <p v-if="profileError" class="error" role="alert">{{ profileError }}</p>
      <p v-if="profileMessage" class="success" role="status">{{ profileMessage }}</p>
      <label><span>显示名称</span><input v-model="profileForm.displayName" maxlength="60" required /></label>
      <label><span>邮箱</span><input v-model="profileForm.email" type="email" maxlength="120" placeholder="选填" /></label>
      <button type="submit" :disabled="savingProfile">{{ savingProfile ? '保存中…' : '保存资料' }}</button>
    </form>

    <form v-else class="form-card" @submit.prevent="savePassword">
      <p v-if="passwordError" class="error" role="alert">{{ passwordError }}</p>
      <p v-if="passwordMessage" class="success" role="status">{{ passwordMessage }}</p>
      <label><span>原密码</span><input v-model="passwordForm.oldPassword" type="password" autocomplete="current-password" required /></label>
      <label><span>新密码（8 至 64 位）</span><input v-model="passwordForm.newPassword" type="password" minlength="8" maxlength="64" autocomplete="new-password" required /></label>
      <label><span>确认新密码</span><input v-model="passwordForm.confirm" type="password" minlength="8" maxlength="64" autocomplete="new-password" required /></label>
      <button type="submit" :disabled="savingPassword">{{ savingPassword ? '提交中…' : '修改密码' }}</button>
    </form>
  </div>
</template>
