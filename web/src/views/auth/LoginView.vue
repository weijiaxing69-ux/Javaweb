<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { homeForRole, roles, setWorkflowRole } from '../../auth/workflowRole.js'
import { listDemoManagerIdentities } from '../../api/fieldwork/index.js'
import { chooseDemoIdentity } from '../../api/identity/session.js'

const router = useRouter()
const route = useRoute()
const choosing = ref('')
const extraManagers = ref([])

onMounted(async () => {
  try {
    const identities = await listDemoManagerIdentities()
    extraManagers.value = identities.filter(item => !['member6-demo', 'member6-sample-manager-b'].includes(item.identity))
  } catch { extraManagers.value = [] }
})

async function enter(role, identity) {
  choosing.value = identity
  try {
    const session = await chooseDemoIdentity(role, identity)
    if (session?.id) sessionStorage.setItem('senzhi-user-id', String(session.id))
    setWorkflowRole(role, identity)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect || homeForRole(role))
  } catch (error) {
    window.alert(error.message || '无法建立演示会话。')
  } finally {
    choosing.value = ''
  }
}
</script>

<template>
  <main class="login-screen">
    <section class="login-brand-panel">
      <div class="login-brand"><span class="brand-mark">森</span><span><strong>森知</strong><small>野外调查协作平台</small></span></div>
      <div class="login-message">
        <span class="kicker">FIELDWORK · PLANNING · REVIEW</span>
        <h1>让每一次野外调查<br />都有清晰的计划与记录</h1>
        <p>负责人编制调查计划，外业人员记录现场定位与成果，管理者核验提交结果。</p>
      </div>
      <div class="login-landscape" aria-hidden="true"><i /><i /><i /><span>自然调查 · 协同执行</span></div>
      <small class="login-copyright">森知野外调查协作平台</small>
    </section>

    <section class="login-select-panel">
      <div class="select-content">
        <span class="eyebrow">WELCOME TO SENZHI</span>
        <h2>选择工作身份</h2>
        <p class="login-subtitle">选择身份后进入对应的计划或现场执行工作台。</p>

        <button class="role-choice" :disabled="Boolean(choosing)" @click="enter(roles.manager, 'member6-demo')">
          <span class="role-icon manager-icon">▤</span>
          <span class="role-description"><strong>单位管理员 · 自然观察研究中心</strong><small>编制计划、查看成果验收和执行概览</small></span>
          <span class="role-arrow">{{ choosing === 'member6-demo' ? '进入中…' : '→' }}</span>
        </button>
        <button class="role-choice" :disabled="Boolean(choosing)" @click="enter(roles.manager, 'member6-sample-manager-b')">
          <span class="role-icon manager-icon">▤</span>
          <span class="role-description"><strong>单位管理员 · 测试调查单位B</strong><small>查看本单位任务计划</small></span>
          <span class="role-arrow">{{ choosing === 'member6-sample-manager-b' ? '进入中…' : '→' }}</span>
        </button>
        <button v-for="person in extraManagers" :key="person.identity" class="role-choice" :disabled="Boolean(choosing)" @click="enter(roles.manager, person.identity)">
          <span class="role-icon manager-icon">▤</span>
          <span class="role-description"><strong>单位管理员 · {{ person.organizationName }}</strong><small>{{ person.displayName }} · 计划工作台</small></span>
          <span class="role-arrow">{{ choosing === person.identity ? '进入中…' : '→' }}</span>
        </button>
        <button class="role-choice" :disabled="Boolean(choosing)" @click="enter(roles.admin, 'member6-sample-admin')">
          <span class="role-icon admin-icon">⌂</span>
          <span class="role-description"><strong>平台管理员</strong><small>查看执行模块数据表</small></span>
          <span class="role-arrow">{{ choosing === 'member6-sample-admin' ? '进入中…' : '→' }}</span>
        </button>
        <button class="role-choice" :disabled="Boolean(choosing)" @click="enter(roles.worker, 'member6-field-worker')">
          <span class="role-icon worker-icon">◎</span>
          <span class="role-description"><strong>外业执行人员</strong><small>记录 GPS 到达核验、无人机架次并提交成果</small></span>
          <span class="role-arrow">{{ choosing === 'member6-field-worker' ? '进入中…' : '→' }}</span>
        </button>
      </div>
      <div class="login-bottom"><span>© 2026 森知调查平台</span><span>执行模块基础 CRUD 演示</span></div>
    </section>
  </main>
</template>

<style scoped>
.admin-icon{background:#f8f0e4;color:#9b6b22}
@media(max-height:900px){.login-select-panel{padding-top:28px;padding-bottom:28px}.role-choice{margin:8px 0;padding:13px 15px}.login-subtitle{margin-bottom:17px}}
</style>
