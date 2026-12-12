<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { resetPassword } from '../../api/identity/auth.js'

const router = useRouter()
const form = reactive({ username: '', email: '', newPassword: '', confirm: '' })
const loading = ref(false)
const error = ref('')
const notice = ref('')

async function submit() {
  error.value = ''
  notice.value = ''
  if (form.newPassword !== form.confirm) {
    error.value = '两次输入的新密码不一致'
    return
  }
  loading.value = true
  try {
    await resetPassword(form.username.trim(), form.email.trim(), form.newPassword)
    notice.value = '密码已重置，2 秒后返回登录页'
    setTimeout(() => router.replace('/login'), 2000)
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-card" aria-labelledby="reset-title">
      <div class="login-mark" aria-hidden="true">森</div>
      <p class="eyebrow">SENZHI · 密码重置</p>
      <h1 id="reset-title">忘记密码</h1>
      <p class="login-intro">用注册时填写的邮箱验证身份后设置新密码。未填写邮箱的账号请联系管理员重置。</p>

      <p v-if="error" class="login-error" role="alert">{{ error }}</p>
      <p v-if="notice" class="notice-ok" role="status">{{ notice }}</p>

      <form class="login-form" @submit.prevent="submit">
        <label><span>账号</span><input v-model="form.username" autocomplete="username" placeholder="请输入账号" required /></label>
        <label><span>注册邮箱</span><input v-model="form.email" type="email" autocomplete="email" placeholder="注册时填写的邮箱" required /></label>
        <label><span>新密码（8 至 64 位）</span><input v-model="form.newPassword" type="password" minlength="8" maxlength="64" autocomplete="new-password" required /></label>
        <label><span>确认新密码</span><input v-model="form.confirm" type="password" minlength="8" maxlength="64" autocomplete="new-password" required /></label>
        <button type="submit" :disabled="loading">{{ loading ? '提交中…' : '重置密码' }}</button>
      </form>

      <div class="login-links">
        <RouterLink to="/login">← 返回登录</RouterLink>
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
  padding: clamp(28px, 6vw, 46px);
  color: #18392f;
  background: rgba(255, 255, 255, .94);
  border: 1px solid #dce7df;
  border-radius: 24px;
  box-shadow: 0 24px 70px rgba(26, 58, 43, .13);
}
.login-mark {
  display: grid;
  width: 48px; height: 48px;
  margin-bottom: 24px;
  place-items: center;
  color: #fff;
  background: linear-gradient(145deg, #43805a, #24583e);
  border-radius: 16px;
  box-shadow: 0 8px 18px rgba(37, 94, 65, .2);
  font-size: 22px; font-weight: 800;
}
.eyebrow { margin: 0 0 8px; color: #638271; font-size: 11px; font-weight: 800; letter-spacing: .17em; }
h1 { margin: 0; color: #18392f; font-size: 30px; letter-spacing: -.04em; }
.login-intro { margin: 10px 0 24px; color: #718178; font-size: 13.5px; line-height: 1.7; }
.login-form { display: grid; gap: 15px; }
.login-form label { display: grid; gap: 7px; color: #385749; font-size: 13px; font-weight: 700; }
.login-form input {
  width: 100%;
  min-height: 46px;
  padding: 11px 14px;
  color: #203d31;
  background: #fbfdfb;
  border: 1px solid #d6e2d9;
  border-radius: 11px;
  outline: none;
  font: inherit;
  font-size: 14px;
}
.login-form input:focus { border-color: #6e9b7c; box-shadow: 0 0 0 4px rgba(71, 132, 91, .12); }
.login-form button {
  min-height: 48px;
  margin-top: 4px;
  color: white;
  background: linear-gradient(135deg, #347553, #245d41);
  border: 0;
  border-radius: 11px;
  font: inherit;
  font-size: 14px;
  font-weight: 750;
}
.login-form button:disabled { opacity: .65; cursor: wait; }
.login-links { display: flex; justify-content: space-between; gap: 12px; margin-top: 20px; color: #8a9990; font-size: 12.5px; }
.login-links a { color: #286348; font-weight: 750; text-decoration: none; }
.login-error { margin: 0 0 16px; padding: 10px 12px; color: #8b332e; background: #fff4f2; border: 1px solid #f0d4d0; border-radius: 10px; font-size: 13px; }
.notice-ok { margin: 0 0 16px; padding: 10px 12px; color: #21603c; background: #eef8f1; border: 1px solid #d3e9d9; border-radius: 10px; font-size: 13px; }
</style>
