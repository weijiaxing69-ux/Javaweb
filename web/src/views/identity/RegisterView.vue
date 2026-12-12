<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { register } from '../../api/identity/auth.js'

const router = useRouter()
const username = ref('')
const password = ref('')
const displayName = ref('')
const email = ref('')
const errorMessage = ref('')
const success = ref(false)
const loading = ref(false)

async function handleRegister() {
  errorMessage.value = ''
  loading.value = true

  try {
    await register(
      username.value.trim(),
      password.value,
      displayName.value.trim(),
      email.value.trim() || null
    )
    success.value = true
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function goToLogin() {
  router.replace('/login')
}
</script>

<template>
  <main class="register-page">
    <section class="register-card" aria-labelledby="register-title">
      <div class="register-mark" aria-hidden="true">森</div>
      <p class="eyebrow">SENZHI · CREATE ACCOUNT</p>

      <template v-if="!success">
        <h1 id="register-title">创建账号</h1>
        <p class="register-intro">注册后将获得普通用户身份，专家权限需另行申请并审核。</p>

        <p v-if="errorMessage" class="register-error" role="alert">
          {{ errorMessage }}
        </p>

        <form class="register-form" @submit.prevent="handleRegister">
          <label>
            <span>账号</span>
            <input
              v-model="username"
              name="username"
              autocomplete="username"
              minlength="4"
              maxlength="64"
              pattern="[A-Za-z0-9_]{4,64}"
              placeholder="4至64位字母、数字或下划线"
              required
            />
          </label>
          <label>
            <span>密码</span>
            <input
              v-model="password"
              name="password"
              type="password"
              autocomplete="new-password"
              minlength="8"
              maxlength="64"
              placeholder="8至64位"
              required
            />
          </label>
          <label>
            <span>显示名称</span>
            <input
              v-model="displayName"
              name="displayName"
              autocomplete="name"
              maxlength="80"
              placeholder="请输入显示名称"
              required
            />
          </label>
          <label>
            <span>邮箱 <small>选填</small></span>
            <input
              v-model="email"
              name="email"
              type="email"
              autocomplete="email"
              maxlength="254"
              placeholder="name@example.com"
            />
          </label>
          <button type="submit" :disabled="loading">
            {{ loading ? '正在创建…' : '创建账号' }}
          </button>
        </form>
        <p class="register-footnote">已有账号？<RouterLink to="/login">返回登录</RouterLink></p>
      </template>

      <template v-else>
        <h1 id="register-title">注册成功</h1>
        <p class="register-intro">账号已创建，并已获得普通用户身份。请返回登录继续使用。</p>
        <button class="success-button" type="button" @click="goToLogin">前往登录</button>
      </template>
    </section>
  </main>
</template>

<style scoped>
.register-page {
  display: grid;
  min-height: 100vh;
  place-items: center;
  padding: 24px;
  background:
    radial-gradient(ellipse at 18% 14%, rgba(197, 224, 202, .56), transparent 35%),
    radial-gradient(ellipse at 90% 90%, rgba(221, 234, 219, .74), transparent 34%),
    #f2f7f2;
}

.register-card {
  width: min(100%, 480px);
  padding: clamp(26px, 5vw, 42px);
  color: #18392f;
  background: rgba(255, 255, 255, .95);
  border: 1px solid #dce7df;
  border-radius: 24px;
  box-shadow: 0 24px 70px rgba(26, 58, 43, .13);
}

.register-mark {
  display: grid;
  width: 44px;
  height: 44px;
  margin-bottom: 20px;
  place-items: center;
  color: #fff;
  background: linear-gradient(145deg, #43805a, #24583e);
  border-radius: 14px;
  font-size: 20px;
  font-weight: 800;
}

.eyebrow { margin: 0 0 8px; color: #638271; font-size: 10px; font-weight: 800; letter-spacing: .17em; }
h1 { margin: 0; color: #18392f; font-size: 29px; letter-spacing: -.04em; }
.register-intro { margin: 9px 0 22px; color: #718178; font-size: 13px; line-height: 1.7; }
.register-form { display: grid; gap: 14px; }
.register-form label { display: grid; gap: 7px; color: #385749; font-size: 12px; font-weight: 700; }
.register-form small { color: #8a9990; font-weight: 500; }
.register-form input { width: 100%; min-height: 45px; padding: 10px 12px; color: #203d31; background: #fbfdfb; border: 1px solid #d6e2d9; border-radius: 10px; outline: none; font: inherit; font-size: 13px; }
.register-form input:focus { border-color: #6e9b7c; box-shadow: 0 0 0 4px rgba(71, 132, 91, .12); }
.register-form button, .success-button { min-height: 46px; margin-top: 5px; color: #fff; background: linear-gradient(135deg, #347553, #245d41); border: 0; border-radius: 10px; box-shadow: 0 7px 16px rgba(37, 94, 65, .18); font: inherit; font-size: 13px; font-weight: 750; cursor: pointer; }
.register-form button:disabled { opacity: .65; cursor: wait; }
.register-footnote { margin: 18px 0 0; color: #7b8c82; font-size: 12px; text-align: center; }
.register-footnote a { color: #286348; font-weight: 750; text-decoration: none; }
.register-footnote a:hover { text-decoration: underline; text-underline-offset: 3px; }
.register-error { padding: 10px 12px; color: #8b332e; background: #fff4f2; border: 1px solid #f0d4d0; border-radius: 9px; font-size: 12px; }
.success-button { width: 100%; padding: 10px 14px; }
</style>
