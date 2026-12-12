<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login } from '../../api/identity/auth.js'
import { setCurrentUser } from '../../state/auth.js'

const route = useRoute()
const router = useRouter()
const username = ref('')
const password = ref('')
const errorMessage = ref('')
const loading = ref(false)

async function handleLogin() {
  errorMessage.value = ''
  loading.value = true

  try {
    // 登录接口验证账号密码、建立Session，并返回当前用户资料。
    const user = await login(username.value.trim(), password.value)
    setCurrentUser(user)
    // 登录前被拦下的受保护页面作为 redirect 带回，登录后原路返回。
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
      ? route.query.redirect
      : '/'
    await router.replace(redirect)
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-card" aria-labelledby="login-title">
      <div class="login-mark" aria-hidden="true">森</div>
      <p class="eyebrow">SENZHI · 森知平台</p>
      <h1 id="login-title">欢迎回来</h1>
      <p class="login-intro">登录后可保存识别记录、参与社区与专家问答，作业人员还能接收野外任务。</p>

      <p v-if="errorMessage" class="login-error" role="alert">
        {{ errorMessage }}
      </p>

      <form class="login-form" @submit.prevent="handleLogin">
        <label>
          <span>账号</span>
          <input
            v-model="username"
            name="username"
            autocomplete="username"
            placeholder="请输入账号"
            required
          />
        </label>
        <label>
          <span>密码</span>
          <input
            v-model="password"
            name="password"
            type="password"
            autocomplete="current-password"
            placeholder="请输入密码"
            required
          />
        </label>
        <button type="submit" :disabled="loading">
          {{ loading ? '正在登录…' : '登录' }}
        </button>
      </form>
      <div class="login-links">
        <span>还没有账号？<RouterLink to="/register">注册账号</RouterLink></span>
        <RouterLink to="/forgot-password">忘记密码？</RouterLink>
        <RouterLink class="login-guest" to="/">游客浏览 →</RouterLink>
      </div>
    </section>
  </main>
</template>

<style scoped>
.login-page {
  display: grid;
  min-height: 100vh;
  place-items: center;
  padding: 24px;
  background:
    radial-gradient(ellipse at 18% 14%, rgba(197, 224, 202, .56), transparent 35%),
    radial-gradient(ellipse at 90% 90%, rgba(221, 234, 219, .74), transparent 34%),
    #f2f7f2;
}

.login-card {
  width: min(100%, 440px);
  padding: clamp(28px, 6vw, 48px);
  color: #18392f;
  background: rgba(255, 255, 255, .94);
  border: 1px solid #dce7df;
  border-radius: 24px;
  box-shadow: 0 24px 70px rgba(26, 58, 43, .13);
}

.login-mark {
  display: grid;
  width: 48px;
  height: 48px;
  margin-bottom: 25px;
  place-items: center;
  color: #fff;
  background: linear-gradient(145deg, #43805a, #24583e);
  border-radius: 16px;
  box-shadow: 0 8px 18px rgba(37, 94, 65, .2);
  font-size: 22px;
  font-weight: 800;
}

.eyebrow {
  margin: 0 0 8px;
  color: #638271;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: .17em;
}

h1 {
  margin: 0;
  color: #18392f;
  font-size: 32px;
  letter-spacing: -.04em;
}

.login-intro {
  margin: 10px 0 27px;
  color: #718178;
  font-size: 14px;
  line-height: 1.7;
}

.login-form {
  display: grid;
  gap: 18px;
}

.login-form label {
  display: grid;
  gap: 8px;
  color: #385749;
  font-size: 13px;
  font-weight: 700;
}

.login-form input {
  width: 100%;
  min-height: 48px;
  padding: 12px 14px;
  color: #203d31;
  background: #fbfdfb;
  border: 1px solid #d6e2d9;
  border-radius: 11px;
  outline: none;
  font: inherit;
  font-size: 14px;
  transition: border-color .18s ease, box-shadow .18s ease;
}

.login-form input:focus {
  border-color: #6e9b7c;
  box-shadow: 0 0 0 4px rgba(71, 132, 91, .12);
}

.login-form button {
  min-height: 48px;
  margin-top: 5px;
  color: white;
  background: linear-gradient(135deg, #347553, #245d41);
  border: 0;
  border-radius: 11px;
  box-shadow: 0 7px 16px rgba(37, 94, 65, .18);
  font: inherit;
  font-size: 14px;
  font-weight: 750;
  cursor: pointer;
}

.login-form button:hover:not(:disabled) { filter: brightness(1.05); }
.login-form button:disabled { opacity: .65; cursor: wait; }
.login-form button:focus-visible { outline: 3px solid rgba(67, 127, 85, .3); outline-offset: 3px; }

.login-links { display: flex; justify-content: space-between; gap: 12px; margin-top: 20px; color: #8a9990; font-size: 12px; }
.login-links a { color: #286348; font-weight: 750; text-decoration: none; }
.login-links a:hover { text-decoration: underline; text-underline-offset: 3px; }

.login-error {
  margin: 0 0 18px;
  padding: 11px 13px;
  color: #8b332e;
  background: #fff4f2;
  border: 1px solid #f0d4d0;
  border-radius: 10px;
  font-size: 13px;
}

@media (prefers-reduced-motion: reduce) {
  .login-form input { transition: none; }
}
</style>
