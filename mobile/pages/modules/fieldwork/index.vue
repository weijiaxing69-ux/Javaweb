<script setup>
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { request } from '../../../services/request.js'

const identities = ref([
  { label: '自然观察研究中心', value: 'member6-demo' },
  { label: '测试调查单位B', value: 'member6-sample-manager-b' },
  { label: '平台管理员', value: 'member6-sample-admin' }
])
const identity = ref(uni.getStorageSync('senzhi-workflow-identity') || identities[0].value)
const actor = ref(null)
const members = ref([])
const candidates = ref([])
const projects = ref([])
const projectOptions = ref({ managers: [], members: [], workAreas: [] })
const organizations = ref([])
const managerCandidates = ref([])
const tab = ref('members')
const loading = ref(false)
const error = ref('')
const memberModal = ref(false)
const projectModal = ref(false)
const organizationModal = ref(false)
const selectedCandidate = ref('')
const selectedManager = ref('')
const selectedMembers = ref([])
const selectedAreas = ref([])
const memberIndex = ref(0)
const managerIndex = ref(0)
const project = ref({ name: '', description: '', managerUserId: '', memberUserIds: [], workAreaIds: [] })
const organization = ref({ name: '', description: '', managerUserId: '' })
const isAdmin = computed(() => identity.value === 'member6-sample-admin')
const activeMembers = computed(() => members.value.filter(item => item.status === 'ACTIVE'))
const displayedMembers = computed(() => {
  const query = memberIndex.value
  return members.value.slice(query * 6, query * 6 + 6)
})

async function load() {
  loading.value = true
  error.value = ''
  uni.setStorageSync('senzhi-workflow-identity', identity.value)
  try {
    try {
      const managerRows = await request('/api/fieldwork/demo-manager-identities')
      identities.value = [...managerRows.map(item => ({ label: item.organizationName, value: item.identity })), { label: '平台管理员', value: 'member6-sample-admin' }]
    } catch { /* retain the two seeded manager choices when the service is offline */ }
    actor.value = await request('/api/fieldwork/context')
    if (isAdmin.value) {
      const [units, managers] = await Promise.all([
        request('/api/fieldwork/organizations'), request('/api/fieldwork/organizations/manager-candidates')
      ])
      organizations.value = units
      managerCandidates.value = managers
    } else {
      const [memberRows, people, projectRows, options] = await Promise.all([
        request('/api/fieldwork/members'), request('/api/fieldwork/members/candidates'),
        request('/api/fieldwork/projects'), request('/api/fieldwork/projects/options')
      ])
      members.value = memberRows
      candidates.value = people
      projects.value = projectRows
      projectOptions.value = options
    }
  } catch (e) { error.value = e.message || '无法读取单位资料。' }
  finally { loading.value = false }
}

function chooseIdentity(event) {
  identity.value = identities.value[Number(event.detail.value)].value
  uni.setStorageSync('senzhi-workflow-identity', identity.value)
  tab.value = 'members'
  load()
}
function openMemberForm() { selectedCandidate.value = ''; memberModal.value = true }
function openProjectForm() {
  project.value = { name: '', description: '', managerUserId: String(projectOptions.value.managers[0]?.userId || ''), memberUserIds: [], workAreaIds: [] }
  selectedMembers.value = []
  selectedAreas.value = []
  projectModal.value = true
}
function setManager(event) {
  const item = projectOptions.value.managers[Number(event.detail.value)]
  project.value.managerUserId = String(item?.userId || '')
  managerIndex.value = Number(event.detail.value)
}
function setOrganizationManager(event) {
  selectedManager.value = managerCandidates.value[Number(event.detail.value)]?.userId || ''
  organization.value.managerUserId = String(selectedManager.value)
}
function toggleId(items, id) {
  const value = Number(id)
  return items.includes(value) ? items.filter(item => item !== value) : [...items, value]
}
function saveChecked(type, event) {
  const ids = event.detail.value.map(Number)
  if (type === 'members') { selectedMembers.value = ids; project.value.memberUserIds = ids }
  else { selectedAreas.value = ids; project.value.workAreaIds = ids }
}
async function addMember() {
  if (!selectedCandidate.value) return uni.showToast({ title: '请选择人员', icon: 'none' })
  try {
    await request('/api/fieldwork/members', { method: 'POST', data: { userId: Number(selectedCandidate.value) } })
    memberModal.value = false
    uni.showToast({ title: '已加入本单位', icon: 'success' })
    load()
  } catch (e) { error.value = e.message }
}
async function updateMember(member) {
  const status = member.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  const action = status === 'DISABLED' ? '停用' : '恢复'
  const answer = await new Promise(resolve => uni.showModal({ title: `${action}成员`, content: `${action}${member.displayName}的本单位成员关系？`, success: res => resolve(res.confirm) }))
  if (!answer) return
  try { await request(`/api/fieldwork/members/${member.userId}/status`, { method: 'PATCH', data: { status } }); load() }
  catch (e) { error.value = e.message }
}
async function saveProject() {
  if (!project.value.name.trim() || !project.value.managerUserId || !project.value.workAreaIds.length) return uni.showToast({ title: '请填写名称、负责人和作业区', icon: 'none' })
  try {
    await request('/api/fieldwork/projects', { method: 'POST', data: project.value })
    projectModal.value = false
    tab.value = 'projects'
    uni.showToast({ title: '项目已保存', icon: 'success' })
    load()
  } catch (e) { error.value = e.message }
}
async function createOrganization() {
  if (!organization.value.name.trim() || !organization.value.managerUserId) return uni.showToast({ title: '请填写单位和负责人', icon: 'none' })
  try {
    await request('/api/fieldwork/organizations', { method: 'POST', data: organization.value })
    organizationModal.value = false
    uni.showToast({ title: '单位创建成功', icon: 'success' })
    load()
  } catch (e) { error.value = e.message }
}

onShow(load)
</script>

<template>
  <view class="page">
    <view class="page-head"><view><text class="eyebrow">野外作业 · 单位协作</text><view class="title">{{ isAdmin ? '单位管理' : '单位成员与项目' }}</view><view class="sub-title">{{ actor?.organizationName || '平台管理员' }}</view></view><picker :range="identities" range-key="label" @change="chooseIdentity"><view class="identity-switch">切换身份⌄</view></picker></view>
    <view v-if="error" class="error">{{ error }}</view>
    <view v-if="loading" class="card loading">正在读取资料…</view>

    <template v-else-if="isAdmin">
      <view class="summary"><view><text>调查单位</text><b>{{ organizations.length }}</b></view><view><text>待授权负责人</text><b>{{ managerCandidates.length }}</b></view></view>
      <view class="section-head"><text>单位与管理员</text><button class="primary small" @tap="organizationModal = true">新增单位</button></view>
      <view v-for="unit in organizations" :key="unit.organizationId" class="card unit-card"><view class="row"><text class="unit-name">{{ unit.name }}</text><text class="badge" :class="unit.status === 'ACTIVE' ? 'active' : 'disabled'">{{ unit.status === 'ACTIVE' ? '正常' : '已停用' }}</text></view><view class="meta">管理员：{{ unit.managerNames || '尚未授权' }}</view><view class="counts"><text>{{ unit.memberCount }} 位成员</text><text>{{ unit.projectCount }} 个项目</text><text>{{ unit.taskCount }} 项任务</text></view></view>
    </template>

    <template v-else>
      <view class="summary"><view><text>本单位成员</text><b>{{ activeMembers.length }}</b></view><view><text>调查项目</text><b>{{ projects.length }}</b></view><view><text>调查任务</text><b>{{ actor?.taskCount || 0 }}</b></view></view>
      <view class="tabs"><text :class="{chosen:tab==='members'}" @tap="tab='members'">本单位成员 {{ members.length }}</text><text :class="{chosen:tab==='projects'}" @tap="tab='projects'">调查项目 {{ projects.length }}</text></view>
      <template v-if="tab === 'members'"><view class="section-head"><text>本单位成员</text><button class="primary small" @tap="openMemberForm">新增成员</button></view><view v-for="person in displayedMembers" :key="person.userId" class="card member-card"><view class="row"><view><text class="person-name">{{ person.displayName }}</text><text class="person-duty">{{ person.duty === 'MANAGER' ? '单位管理员' : '外业执行人员' }}</text></view><text class="badge" :class="person.status === 'ACTIVE' ? 'active' : 'disabled'">{{ person.status === 'ACTIVE' ? '有效' : '停用' }}</text></view><view class="meta">参与项目：{{ person.projectNames || '暂未加入项目' }}</view><view v-if="person.duty === 'WORKER'" class="member-actions" @tap="updateMember(person)">{{ person.status === 'ACTIVE' ? '停用成员' : '恢复成员' }}</view></view><view class="pagination"><text>共 {{ members.length }} 位</text><button :disabled="memberIndex===0" @tap="memberIndex--">上一页</button><button :disabled="(memberIndex+1)*6>=members.length" @tap="memberIndex++">下一页</button></view></template>
      <template v-else><view class="section-head"><text>调查项目</text><button class="primary small" @tap="openProjectForm">创建项目</button></view><view v-for="item in projects" :key="item.projectId" class="card project-card"><view class="row"><text class="unit-name">{{ item.name }}</text><text class="badge active">{{ item.status === 'ACTIVE' ? '进行中' : '已归档' }}</text></view><view class="meta">负责人：{{ item.managerName }}</view><view class="meta">参与成员：{{ item.memberNames || '暂未添加' }}</view><view class="meta">作业区：{{ item.workAreaNames || '未关联' }}</view></view></template>
    </template>

    <view v-if="memberModal" class="mask"><view class="dialog"><view class="dialog-title">新增外业成员</view><picker :range="candidates" range-key="displayName" @change="selectedCandidate = String(candidates[$event.detail.value]?.userId || '')"><view class="picker-field">{{ candidates.find(item => String(item.userId) === selectedCandidate)?.displayName || '请选择已注册执行人员' }}⌄</view></picker><view class="dialog-actions"><button @tap="memberModal=false">取消</button><button class="primary" @tap="addMember">加入本单位</button></view></view></view>

    <view v-if="projectModal" class="mask"><view class="dialog large-dialog"><view class="dialog-title">创建调查项目</view><text class="field-label">项目名称</text><input v-model="project.name" class="input" placeholder="例如：秋季生物多样性调查" /><text class="field-label">调查目标</text><textarea v-model="project.description" class="textarea" placeholder="填写调查目标与范围" /><text class="field-label">负责人</text><picker :range="projectOptions.managers" range-key="displayName" @change="setManager"><view class="picker-field">{{ projectOptions.managers.find(item => String(item.userId) === project.managerUserId)?.displayName || '请选择项目负责人' }}⌄</view></picker><text class="field-label">参与成员</text><checkbox-group class="checks" @change="saveChecked('members',$event)"><label v-for="person in projectOptions.members" :key="person.userId"><checkbox :value="String(person.userId)" :checked="selectedMembers.includes(Number(person.userId))" />{{ person.displayName }}</label></checkbox-group><text class="field-label">关联作业区（至少一个）</text><checkbox-group class="checks" @change="saveChecked('areas',$event)"><label v-for="area in projectOptions.workAreas" :key="area.workAreaId"><checkbox :value="String(area.workAreaId)" :checked="selectedAreas.includes(Number(area.workAreaId))" />{{ area.name }}<text class="region">{{ area.adminRegion }}</text></label></checkbox-group><view class="dialog-actions"><button @tap="projectModal=false">取消</button><button class="primary" @tap="saveProject">保存项目</button></view></view></view>

    <view v-if="organizationModal" class="mask"><view class="dialog"><view class="dialog-title">创建调查单位</view><text class="field-label">单位名称</text><input v-model="organization.name" class="input" placeholder="单位名称" /><text class="field-label">单位简介</text><textarea v-model="organization.description" class="textarea" placeholder="单位工作范围" /><text class="field-label">授权负责人</text><picker :range="managerCandidates" range-key="displayName" @change="setOrganizationManager"><view class="picker-field">{{ managerCandidates.find(item => String(item.userId) === organization.managerUserId)?.displayName || '请选择注册管理员' }}⌄</view></picker><view class="dialog-actions"><button @tap="organizationModal=false">取消</button><button class="primary" @tap="createOrganization">创建并授权</button></view></view></view>
  </view>
</template>

<style scoped>
.page{min-height:100vh;padding:18px 15px 30px;background:#f3f6f2;color:#273c2e}.page-head,.row,.section-head,.tabs,.summary,.counts,.pagination,.dialog-actions{display:flex;align-items:center;justify-content:space-between;gap:10px}.page-head{margin-bottom:17px}.eyebrow{color:#78907e;font-size:10px;letter-spacing:1px}.title{margin-top:4px;font-size:21px;font-weight:700}.sub-title{margin-top:3px;color:#829087;font-size:11px}.identity-switch{padding:7px 9px;border:1px solid #dce6dc;border-radius:7px;background:#fff;color:#45664e;font-size:10px}.summary{gap:8px;margin-bottom:16px}.summary>view{display:grid;flex:1;gap:4px;padding:12px;border:1px solid #e5ebe4;border-radius:10px;background:#fff}.summary text{color:#87938a;font-size:9px}.summary b{color:#2d6440;font-size:21px}.tabs{justify-content:flex-start;margin:6px 0 13px;border-bottom:1px solid #dfe7df}.tabs text{padding:10px 8px;color:#7e8b81;font-size:11px}.tabs text.chosen{border-bottom:2px solid #2d7148;color:#2d6841;font-weight:700}.section-head{margin:14px 0 10px;font-size:14px;font-weight:700}.primary{background:#286b46!important;color:#fff!important}.small{margin:0;padding:7px 11px;border-radius:7px;font-size:10px}.card{margin:9px 0;padding:13px;border:1px solid #e2e9e1;border-radius:10px;background:#fff;box-shadow:0 3px 12px #183b2706}.unit-name,.person-name{color:#304737;font-size:13px;font-weight:700}.person-duty{margin-left:8px;color:#718478;font-size:9px}.badge{padding:4px 7px;border-radius:30px;font-size:9px}.badge.active{background:#eaf4ec;color:#36764a}.badge.disabled{background:#f1f1ee;color:#7e847e}.meta{margin-top:8px;color:#77857b;font-size:10px;line-height:1.5}.counts{justify-content:flex-start;gap:17px;margin-top:12px;padding-top:10px;border-top:1px solid #eef1ed;color:#65766b;font-size:9px}.member-actions{margin-top:10px;padding-top:9px;border-top:1px solid #eef1ed;color:#34774b;text-align:right;font-size:10px}.pagination{justify-content:flex-end;margin-top:12px;color:#87938a;font-size:9px}.pagination button,.dialog-actions button{min-height:30px;padding:5px 9px;border:1px solid #dfe7df;border-radius:7px;background:#fff;color:#526a58;font-size:9px}.pagination button:disabled{opacity:.4}.project-card{padding:14px}.error{margin:8px 0;padding:10px;border-radius:8px;background:#fff0ec;color:#a3493f;font-size:10px}.loading{color:#75847a;text-align:center}.mask{position:fixed;inset:0;z-index:99;display:flex;align-items:center;justify-content:center;padding:18px;background:#10241bb0}.dialog{width:100%;max-height:88vh;overflow:auto;padding:17px;border-radius:13px;background:#fff}.large-dialog{max-height:92vh}.dialog-title{margin-bottom:14px;color:#293f30;font-size:17px;font-weight:700}.field-label{display:block;margin:11px 0 6px;color:#596c5e;font-size:10px;font-weight:600}.input,.textarea,.picker-field{width:100%;min-height:38px;padding:9px 10px;border:1px solid #dce5dc;border-radius:7px;background:#fff;color:#2c4233;font-size:10px}.textarea{height:65px}.picker-field{color:#556b5c}.checks{display:grid;grid-template-columns:1fr 1fr;gap:5px 8px;max-height:130px;overflow:auto;padding:8px;border:1px solid #e6ece5;border-radius:8px}.checks label{display:flex;align-items:center;min-width:0;color:#506458;font-size:9px}.checks checkbox{transform:scale(.75);margin-left:-4px}.region{display:block;color:#96a098;font-size:8px}.dialog-actions{justify-content:flex-end;margin-top:15px}.dialog-actions button.primary{border:0}
</style>
