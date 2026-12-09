<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { clearWorkflowRole, roles, workflowRole } from '../../auth/workflowRole.js'
import { endSession } from '../../api/identity/session.js'
import WorkAreaMapEditor from './WorkAreaMapEditor.vue'
import WorkAreaDirectoryMap from './WorkAreaDirectoryMap.vue'
import './fieldwork.css'
import { parseGeometry, validWgs84 } from '../../utils/coordinates.js'
import {
  addMember, authorizeManager, createOrganization, getFieldworkContext, getProjectOptions,
  listManagerCandidates, listMemberCandidates, listMembers, listOrganizations, listProjects,
  saveProject, updateMemberStatus, updateMemberStatuses, updateOrganizationStatus,
  deleteWorkAreas, getWorkArea, getWorkAreaOptions, getWorkAreaVersions, listWorkAreas,
  saveWorkArea, updateWorkAreaStatus, updateWorkAreaStatuses
} from '../../api/fieldwork/index.js'

const router = useRouter()
const isAdmin = computed(() => workflowRole.value === roles.admin)
const title = computed(() => isAdmin.value ? '单位与平台授权' : '成员管理与调查项目')
const loading = ref(true)
const busy = ref(false)
const error = ref('')
const success = ref('')
const context = ref(null)
const organizations = ref([])
const managerCandidates = ref([])
const members = ref([])
const memberCandidates = ref([])
const projects = ref([])
const workAreas = ref([])
const workAreaTotal = ref(0)
const workAreaPage = ref(1)
const workAreaPageSize = 8
const workAreaQuery = ref('')
const workAreaView = ref('list')
const selectedWorkAreas = ref([])
const workAreaOptions = ref({ managers: [] })
const workAreaModal = ref(false)
const workAreaHistoryModal = ref(false)
const workAreaHistory = ref([])
const workAreaForm = ref(createWorkAreaForm())
const projectOptions = ref({ managers: [], members: [], workAreas: [] })
const activeTab = ref('work-areas')
const searchText = ref('')
const page = ref(1)
const pageSize = 8
const selectedMembers = ref([])
const memberModal = ref(false)
const organizationModal = ref(false)
const managerModalOrganization = ref(null)
const projectModal = ref(false)
const selectedCandidateId = ref('')
const selectedManagerId = ref('')
const organizationForm = ref({ name: '', description: '', managerUserId: '' })
const projectForm = ref({ projectId: null, name: '', description: '', managerUserId: '', memberUserIds: [], workAreaIds: [] })

const activeMembers = computed(() => members.value.filter(item => item.status === 'ACTIVE'))
const filteredMembers = computed(() => {
  const query = searchText.value.trim().toLowerCase()
  return members.value.filter(item => !query || `${item.displayName} ${item.username} ${item.projectNames}`.toLowerCase().includes(query))
})
const pageCount = computed(() => Math.max(1, Math.ceil(filteredMembers.value.length / pageSize)))
const visibleMembers = computed(() => filteredMembers.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const selectedOnPage = computed(() => visibleMembers.value.length > 0 && visibleMembers.value.every(item => selectedMembers.value.includes(Number(item.userId))))
const taskCount = computed(() => Number(context.value?.taskCount || 0))
const projectCount = computed(() => Number(context.value?.projectCount || projects.value.length))
const organizationCount = computed(() => organizations.value.length)
const workAreaPageCount = computed(() => Math.max(1, Math.ceil(workAreaTotal.value / workAreaPageSize)))
const allVisibleWorkAreasSelected = computed(() => workAreas.value.length > 0
  && workAreas.value.every(area => selectedWorkAreas.value.includes(Number(area.workAreaId))))
const workAreaMapCenter = computed(() => [Number(workAreaForm.value.centerLongitude) || 0, Number(workAreaForm.value.centerLatitude) || 0])

function createWorkAreaForm() {
  return { workAreaId: null, name: '', habitat: '', keySpecies: '', adminRegion: '',
    centerLongitude: '116.3500000', centerLatitude: '40.0100000', source: 'MANUAL', sourceReason: '', measuredAt: '', accuracyM: null,
    shapeType: 'RECTANGLE', radiusM: null, managerUserId: '', boundary: null }
}

async function load() {
  loading.value = true
  error.value = ''
  success.value = ''
  try {
    context.value = await getFieldworkContext()
    if (isAdmin.value) {
      const [units, candidates] = await Promise.all([listOrganizations(), listManagerCandidates()])
      organizations.value = units
      managerCandidates.value = candidates
    } else {
      const [memberRows, projectRows, candidates, options, areaPage, areaOptions] = await Promise.all([
        listMembers(), listProjects(), listMemberCandidates(), getProjectOptions()
        , listWorkAreas(1, workAreaPageSize, workAreaQuery.value), getWorkAreaOptions()
      ])
      members.value = memberRows
      projects.value = projectRows
      memberCandidates.value = candidates
      projectOptions.value = options
      workAreas.value = areaPage.items || []
      workAreaTotal.value = Number(areaPage.total || 0)
      workAreaPage.value = Number(areaPage.page || 1)
      workAreaOptions.value = areaOptions
      selectedWorkAreas.value = selectedWorkAreas.value.filter(id => workAreas.value.some(area => Number(area.workAreaId) === id))
    }
  } catch (e) {
    error.value = e.message || '读取单位资料失败。'
  } finally {
    loading.value = false
  }
}

async function loadWorkAreaPage(nextPage = 1) {
  try {
    const result = await listWorkAreas(nextPage, workAreaPageSize, workAreaQuery.value)
    workAreas.value = result.items || []
    workAreaTotal.value = Number(result.total || 0)
    workAreaPage.value = Number(result.page || nextPage)
    selectedWorkAreas.value = selectedWorkAreas.value.filter(id => workAreas.value.some(area => Number(area.workAreaId) === id))
  } catch (e) { error.value = e.message || '读取作业区失败。' }
}

function toggleWorkAreaPageSelection() {
  const ids = workAreas.value.map(area => Number(area.workAreaId))
  if (allVisibleWorkAreasSelected.value) selectedWorkAreas.value = selectedWorkAreas.value.filter(id => !ids.includes(id))
  else selectedWorkAreas.value = [...new Set([...selectedWorkAreas.value, ...ids])]
}

function setWorkAreaCenter(point) {
  workAreaForm.value.centerLongitude = Number(point[0]).toFixed(7)
  workAreaForm.value.centerLatitude = Number(point[1]).toFixed(7)
}

function setWorkAreaSource(source) {
  if (workAreaForm.value.source !== source) workAreaForm.value.sourceReason = ''
  workAreaForm.value.source = source
  if (source !== 'GPS' && source !== 'SYSTEM') {
    workAreaForm.value.measuredAt = ''
    workAreaForm.value.accuracyM = null
  }
}

function manualWorkAreaCenter() { setWorkAreaSource('MANUAL') }

function captureWorkAreaGps() {
  if (!navigator.geolocation) { error.value = '当前设备不支持定位，可手动输入或在地图上取点。'; return }
  error.value = ''
  navigator.geolocation.getCurrentPosition(position => {
    setWorkAreaCenter([position.coords.longitude, position.coords.latitude])
    workAreaForm.value.source = 'GPS'
    workAreaForm.value.measuredAt = new Date(position.timestamp).toISOString()
    workAreaForm.value.accuracyM = Number(position.coords.accuracy).toFixed(2)
    workAreaForm.value.sourceReason = ''
    success.value = `设备定位已获取，精度约 ${Math.round(position.coords.accuracy)} 米。`
  }, locationError => {
    error.value = `获取定位失败：${locationError.message || '请检查浏览器定位权限。'} 可保留草稿并手动输入或地图取点。`
  }, { enableHighAccuracy: true, timeout: 15000, maximumAge: 0 })
}

async function openWorkArea(area = null) {
  error.value = ''
  if (!area) {
    workAreaForm.value = createWorkAreaForm()
    workAreaForm.value.managerUserId = String(workAreaOptions.value.managers[0]?.userId || '')
    workAreaModal.value = true
    return
  }
  try {
    const detail = await getWorkArea(area.workAreaId)
    workAreaForm.value = {
      workAreaId: Number(detail.workAreaId), name: detail.name || '', habitat: detail.habitat || '',
      keySpecies: detail.keySpecies || '', adminRegion: detail.adminRegion || '',
      centerLongitude: Number(detail.centerLongitude).toFixed(7), centerLatitude: Number(detail.centerLatitude).toFixed(7),
      source: detail.centerSource || 'MANUAL', sourceReason: detail.sourceReason || '',
      measuredAt: detail.measuredAt || '', accuracyM: detail.accuracyM ?? null, shapeType: detail.shapeType || 'POLYGON',
      radiusM: detail.radiusM == null ? null : Number(detail.radiusM),
      managerUserId: String(detail.managerUserId || ''), boundary: parseGeometry(detail.boundaryJson)
    }
    workAreaModal.value = true
  } catch (e) { error.value = e.message || '读取作业区详情失败。' }
}

async function submitWorkArea() {
  const form = workAreaForm.value
  if (!form.name.trim() || !form.habitat.trim() || !form.adminRegion.trim()) return error.value = '请填写作业区名称、生境和行政区划。'
  if (!validWgs84(form.centerLongitude, form.centerLatitude)) return error.value = '经度需在 -180 至 180，纬度需在 -90 至 90。'
  if (['MAP', 'MANUAL', 'TEST'].includes(form.source) && !form.sourceReason.trim()) return error.value = '地图选点或手工补位请填写位置来源说明。'
  if (!form.boundary || form.boundary.type !== 'Polygon') return error.value = '请先在地图上绘制作业区边界。'
  if (form.shapeType === 'CIRCLE' && !(Number(form.radiusM) > 0)) return error.value = '圆形边界半径必须大于 0 米。'
  if (!form.managerUserId) return error.value = '请选择作业区负责人。'
  busy.value = true; error.value = ''
  try {
    const saved = await saveWorkArea({
      workAreaId: form.workAreaId, name: form.name.trim(), habitat: form.habitat.trim(),
      keySpecies: form.keySpecies.trim() || null, adminRegion: form.adminRegion.trim(),
      centerLongitude: Number(form.centerLongitude), centerLatitude: Number(form.centerLatitude),
      coordinateSystem: 'WGS84', source: form.source, sourceReason: form.sourceReason.trim() || null,
      measuredAt: form.measuredAt || null, accuracyM: form.accuracyM === '' ? null : Number(form.accuracyM), shapeType: form.shapeType,
      radiusM: form.shapeType === 'CIRCLE' ? Number(form.radiusM) : null,
      managerUserId: Number(form.managerUserId), boundary: form.boundary
    })
    workAreaModal.value = false
    activeTab.value = 'work-areas'
    success.value = saved.boundaryChanged ? `作业区已保存，边界版本 v${saved.boundaryVersion}。` : '作业区资料已保存。'
    await load()
  } catch (e) { error.value = e.message || '保存作业区失败。' }
  finally { busy.value = false }
}

async function setWorkAreaState(area, status) {
  const action = status === 'DISABLED' ? '停用' : '启用'
  if (status === 'DISABLED' && !window.confirm(`停用“${area.name}”？历史任务的边界快照会保留。`)) return
  busy.value = true; error.value = ''
  try { await updateWorkAreaStatus(area.workAreaId, status); success.value = `作业区已${action}。`; await load() }
  catch (e) { error.value = e.message || '更新作业区状态失败。' }
  finally { busy.value = false }
}

async function setSelectedWorkAreasState(status) {
  if (!selectedWorkAreas.value.length) return
  const count = selectedWorkAreas.value.length
  if (status === 'DISABLED' && !window.confirm(`停用选中的 ${count} 个作业区？历史任务快照会保留。`)) return
  busy.value = true; error.value = ''
  try { await updateWorkAreaStatuses(selectedWorkAreas.value, status); selectedWorkAreas.value = []; success.value = `已更新 ${count} 个作业区。`; await load() }
  catch (e) { error.value = e.message || '批量更新作业区失败。' }
  finally { busy.value = false }
}

async function deleteSelectedWorkAreas() {
  if (!selectedWorkAreas.value.length || !window.confirm(`删除选中的 ${selectedWorkAreas.value.length} 个作业区？有任务、现场记录、分区或项目引用的区域会被拒绝删除。`)) return
  busy.value = true; error.value = ''
  try { await deleteWorkAreas(selectedWorkAreas.value); selectedWorkAreas.value = []; success.value = '作业区已从名录移除。'; await load() }
  catch (e) { error.value = e.message || '无法删除部分作业区；含历史数据的区域应停用。' }
  finally { busy.value = false }
}

async function showWorkAreaHistory(area) {
  error.value = ''
  try { workAreaHistory.value = await getWorkAreaVersions(area.workAreaId); workAreaHistoryModal.value = true }
  catch (e) { error.value = e.message || '读取边界版本失败。' }
}

async function signOut() {
  try { await endSession() } catch { /* 会话失效时仍允许返回身份选择页 */ }
  clearWorkflowRole()
  router.push('/login')
}

function togglePageSelection() {
  const ids = visibleMembers.value.map(item => Number(item.userId))
  if (selectedOnPage.value) selectedMembers.value = selectedMembers.value.filter(id => !ids.includes(id))
  else selectedMembers.value = [...new Set([...selectedMembers.value, ...ids])]
}

async function setMemberState(member, status) {
  const action = status === 'DISABLED' ? '停用' : '恢复'
  if (status === 'DISABLED' && !window.confirm(`停用 ${member.displayName} 的本单位成员资格？`)) return
  busy.value = true
  error.value = ''
  try {
    await updateMemberStatus(member.userId, status)
    selectedMembers.value = selectedMembers.value.filter(id => id !== Number(member.userId))
    success.value = `${member.displayName} 已${action}。`
    await load()
  } catch (e) { error.value = e.message || '更新成员状态失败。' }
  finally { busy.value = false }
}

async function setSelectedMembersState(status) {
  if (!selectedMembers.value.length) return
  if (status === 'DISABLED' && !window.confirm(`停用选中的 ${selectedMembers.value.length} 位成员？`)) return
  busy.value = true
  error.value = ''
  try {
    await updateMemberStatuses(selectedMembers.value, status)
    success.value = `已更新 ${selectedMembers.value.length} 位成员。`
    selectedMembers.value = []
    await load()
  } catch (e) { error.value = e.message || '批量更新失败。' }
  finally { busy.value = false }
}

async function openMemberModal() {
  selectedCandidateId.value = ''
  error.value = ''
  try { memberCandidates.value = await listMemberCandidates() }
  catch (e) { error.value = e.message || '读取可加入人员失败。'; return }
  memberModal.value = true
}

async function submitMember() {
  if (!selectedCandidateId.value) return
  busy.value = true
  error.value = ''
  try {
    await addMember(Number(selectedCandidateId.value))
    memberModal.value = false
    success.value = '成员已加入本单位。'
    await load()
  } catch (e) { error.value = e.message || '添加成员失败。' }
  finally { busy.value = false }
}

function openProject(project = null) {
  error.value = ''
  projectForm.value = project ? {
    projectId: Number(project.projectId), name: project.name || '', description: project.description || '',
    managerUserId: String(project.managerUserId || ''),
    memberUserIds: String(project.memberIds || '').split(',').filter(Boolean).map(Number),
    workAreaIds: String(project.workAreaIds || '').split(',').filter(Boolean).map(Number)
  } : {
    projectId: null, name: '', description: '',
    managerUserId: String(projectOptions.value.managers[0]?.userId || ''), memberUserIds: [], workAreaIds: []
  }
  projectModal.value = true
}

async function submitProject() {
  if (!projectForm.value.name.trim() || !projectForm.value.managerUserId || !projectForm.value.workAreaIds.length) return
  busy.value = true
  error.value = ''
  try {
    await saveProject({
      ...projectForm.value,
      managerUserId: Number(projectForm.value.managerUserId),
      memberUserIds: projectForm.value.memberUserIds.map(Number),
      workAreaIds: projectForm.value.workAreaIds.map(Number)
    })
    projectModal.value = false
    success.value = projectForm.value.projectId ? '项目资料已保存。' : '调查项目已创建。'
    await load()
  } catch (e) { error.value = e.message || '保存项目失败。' }
  finally { busy.value = false }
}

async function submitOrganization() {
  if (!organizationForm.value.name.trim() || !organizationForm.value.managerUserId) return
  busy.value = true
  error.value = ''
  try {
    await createOrganization({ ...organizationForm.value, managerUserId: Number(organizationForm.value.managerUserId) })
    organizationModal.value = false
    organizationForm.value = { name: '', description: '', managerUserId: '' }
    success.value = '单位已创建，负责人授权已生效。'
    await load()
  } catch (e) { error.value = e.message || '创建单位失败。' }
  finally { busy.value = false }
}

async function openAuthorizeManager(organization) {
  managerModalOrganization.value = organization
  selectedManagerId.value = ''
  try { managerCandidates.value = await listManagerCandidates() }
  catch (e) { error.value = e.message || '读取单位管理员候选人失败。' }
}

async function submitAuthorizeManager() {
  if (!managerModalOrganization.value || !selectedManagerId.value) return
  busy.value = true
  error.value = ''
  try {
    await authorizeManager(managerModalOrganization.value.organizationId, selectedManagerId.value)
    managerModalOrganization.value = null
    success.value = '单位管理员授权已更新。'
    await load()
  } catch (e) { error.value = e.message || '授权负责人失败。' }
  finally { busy.value = false }
}

async function toggleOrganization(organization) {
  const status = organization.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  if (status === 'DISABLED' && !window.confirm(`停用“${organization.name}”？停用后单位成员将无法进入管理工作台。`)) return
  busy.value = true
  error.value = ''
  try {
    await updateOrganizationStatus(organization.organizationId, status)
    success.value = `单位已${status === 'ACTIVE' ? '启用' : '停用'}。`
    await load()
  } catch (e) { error.value = e.message || '更新单位状态失败。' }
  finally { busy.value = false }
}

function toggleSelection(list, id) {
  const numeric = Number(id)
  const values = new Set(list)
  values.has(numeric) ? values.delete(numeric) : values.add(numeric)
  return [...values]
}

onMounted(load)
</script>

<template>
  <div class="fieldwork-page page-stack">
    <section class="welcome-banner fieldwork-banner">
      <div><span class="eyebrow light-eyebrow">野外作业 · 单位协作</span><h1>{{ title }}</h1>
        <p v-if="!isAdmin && context">{{ context.organizationName }} · 管理本单位成员关系、调查项目与执行范围</p>
        <p v-else>管理调查单位与管理员授权，按单位边界隔离项目和成员数据</p>
      </div><span class="banner-emblem">⌂</span>
    </section>
    <p v-if="error" class="inline-error" role="alert">{{ error }}</p><p v-if="success" class="inline-success" role="status">{{ success }}</p>

    <template v-if="isAdmin">
      <div class="fieldwork-stats">
        <article class="surface-card mini-stat"><span>单位总数</span><strong>{{ organizationCount }}</strong><small>含停用单位</small></article>
        <article class="surface-card mini-stat"><span>待授权负责人</span><strong>{{ managerCandidates.length }}</strong><small>已注册且拥有管理员角色</small></article>
        <article class="surface-card mini-stat"><span>单位数据范围</span><strong>{{ organizations.reduce((sum, item) => sum + Number(item.projectCount || 0), 0) }}</strong><small>调查项目</small></article>
      </div>
      <header class="fieldwork-section-heading"><div><span class="eyebrow">平台管理</span><h2>单位与管理员</h2></div><button class="primary-button" @click="organizationModal = true; error = ''; organizationForm.managerUserId = String(managerCandidates[0]?.userId || '')">＋ 新建单位</button></header>
      <div v-if="loading" class="surface-card fieldwork-empty">正在读取单位资料…</div>
      <div v-else-if="organizations.length" class="organization-grid">
        <article v-for="organization in organizations" :key="organization.organizationId" class="surface-card organization-card">
          <header><div><span class="unit-mark">⌂</span><div><h3>{{ organization.name }}</h3><small>单位编号 {{ organization.organizationId }}</small></div></div><span class="state-badge" :class="organization.status === 'ACTIVE' ? 'state-active' : 'state-disabled'">{{ organization.status === 'ACTIVE' ? '正常' : '已停用' }}</span></header>
          <div class="organization-manager"><span>单位管理员</span><strong>{{ organization.managerNames || '尚未授权' }}</strong></div>
          <div class="organization-stats"><span><b>{{ organization.memberCount }}</b> 成员</span><span><b>{{ organization.projectCount }}</b> 项目</span><span><b>{{ organization.taskCount }}</b> 任务</span></div>
          <footer><button class="secondary-button" @click="openAuthorizeManager(organization)">授权负责人</button><button class="text-button" @click="toggleOrganization(organization)">{{ organization.status === 'ACTIVE' ? '停用单位' : '重新启用' }}</button></footer>
        </article>
      </div>
      <div v-else class="surface-card fieldwork-empty">目前还没有单位。</div>
      <p class="fieldwork-footnote">单位管理员只能访问本人所属单位的数据；平台管理员负责单位和管理员授权。</p>
    </template>

    <template v-else>
      <div class="fieldwork-stats">
        <article class="surface-card mini-stat"><span>本单位成员</span><strong>{{ activeMembers.length }}</strong><small>有效成员关系</small></article>
        <article class="surface-card mini-stat"><span>进行中项目</span><strong>{{ projectCount }}</strong><small>只统计本单位项目</small></article>
        <article class="surface-card mini-stat"><span>调查任务</span><strong>{{ taskCount }}</strong><small>由项目关联的任务</small></article>
      </div>
      <div class="fieldwork-tabs" role="tablist" aria-label="单位管理模块">
        <button role="tab" :aria-selected="activeTab === 'members'" :class="{ active: activeTab === 'members' }" @click="activeTab = 'members'">成员管理 <span>{{ members.length }}</span></button>
        <button role="tab" :aria-selected="activeTab === 'work-areas'" :class="{ active: activeTab === 'work-areas' }" @click="activeTab = 'work-areas'">作业区 <span>{{ workAreaTotal }}</span></button>
        <button role="tab" :aria-selected="activeTab === 'projects'" :class="{ active: activeTab === 'projects' }" @click="activeTab = 'projects'">调查项目 <span>{{ projects.length }}</span></button>
        <button class="quiet-button" :disabled="loading" @click="load">{{ loading ? '刷新中…' : '刷新' }}</button>
      </div>
      <section v-if="activeTab === 'members'" class="surface-card data-panel">
        <header class="panel-heading"><div><span class="eyebrow">{{ context?.organizationName }}</span><h2>本单位成员</h2><p>成员必须由已注册账号加入；停用只影响本单位关系，保留历史任务记录。</p></div><button class="primary-button" @click="openMemberModal">＋ 新增成员</button></header>
        <div class="table-tools"><label class="search-field"><span>⌕</span><input v-model="searchText" @input="page = 1" placeholder="搜索成员、账号或参与项目" /></label><div class="bulk-actions"><span>已选 {{ selectedMembers.length }} 项</span><button class="text-button" :disabled="!selectedMembers.length || busy" @click="setSelectedMembersState('DISABLED')">批量停用</button><button class="text-button" :disabled="!selectedMembers.length || busy" @click="setSelectedMembersState('ACTIVE')">批量恢复</button></div></div>
        <div class="table-scroll"><table class="fieldwork-table"><thead><tr><th class="checkbox-col"><input type="checkbox" :checked="selectedOnPage" @change="togglePageSelection" /></th><th>成员姓名</th><th>岗位身份</th><th>参与项目</th><th>状态</th><th>操作</th></tr></thead><tbody>
          <tr v-for="member in visibleMembers" :key="member.userId"><td><input v-model="selectedMembers" type="checkbox" :value="Number(member.userId)" /></td><td><strong class="member-name">{{ member.displayName }}</strong><small class="account-id">{{ member.username }}</small></td><td><span class="duty-pill" :class="member.duty === 'MANAGER' ? 'duty-manager' : ''">{{ member.duty === 'MANAGER' ? '单位管理员' : '外业执行人员' }}</span></td><td class="project-cell">{{ member.projectNames || '—' }}</td><td><span class="state-badge" :class="member.status === 'ACTIVE' ? 'state-active' : 'state-disabled'">{{ member.status === 'ACTIVE' ? '有效' : '已停用' }}</span></td><td><button v-if="member.duty === 'WORKER'" class="text-button" :disabled="busy" @click="setMemberState(member, member.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE')">{{ member.status === 'ACTIVE' ? '停用' : '恢复' }}</button><span v-else class="muted-action">管理者</span></td></tr>
          <tr v-if="!visibleMembers.length"><td colspan="6" class="empty-row">{{ searchText ? '没有匹配的成员。' : '当前单位还没有成员。' }}</td></tr>
        </tbody></table></div>
        <footer class="table-footer"><span>共 {{ filteredMembers.length }} 位成员</span><div class="pagination"><button :disabled="page <= 1" @click="page--">上一页</button><span>{{ page }} / {{ pageCount }}</span><button :disabled="page >= pageCount" @click="page++">下一页</button></div><span>每页 {{ pageSize }} 条</span></footer>
      </section>

      <section v-else-if="activeTab === 'work-areas'" class="surface-card data-panel work-area-panel">
        <header class="panel-heading"><div><span class="eyebrow">{{ context?.organizationName }} · 空间资料</span><h2>作业区名录与边界</h2><p>先建档并划定有效边界，再将一个或多个作业区关联到调查项目。</p></div><button class="primary-button" @click="openWorkArea()">＋ 新建作业区</button></header>
        <div class="work-area-toolbar"><label class="search-field"><span>⌕</span><input v-model="workAreaQuery" @input="loadWorkAreaPage(1)" placeholder="搜索名称、生境或行政区划" /></label><div class="work-area-actions"><button :class="{active:workAreaView==='list'}" @click="workAreaView='list'">名录</button><button :class="{active:workAreaView==='map'}" @click="workAreaView='map'">地图</button></div></div>
        <div v-if="selectedWorkAreas.length" class="work-area-bulk"><span>已选 {{ selectedWorkAreas.length }} 个</span><button class="text-button" :disabled="busy" @click="setSelectedWorkAreasState('DISABLED')">批量停用</button><button class="text-button" :disabled="busy" @click="setSelectedWorkAreasState('ACTIVE')">批量启用</button><button class="text-button danger-text" :disabled="busy" @click="deleteSelectedWorkAreas">批量删除</button></div>
        <WorkAreaDirectoryMap v-if="workAreaView==='map'" :areas="workAreas" @select="openWorkArea" />
        <div v-else class="table-scroll"><table class="fieldwork-table work-area-table"><thead><tr><th><input type="checkbox" :checked="allVisibleWorkAreasSelected" @change="toggleWorkAreaPageSelection" /></th><th>作业区</th><th>负责人</th><th>中心点 WGS84</th><th>边界版本</th><th>区内数据</th><th>状态</th><th>操作</th></tr></thead><tbody>
          <tr v-for="area in workAreas" :key="area.workAreaId"><td><input v-model="selectedWorkAreas" type="checkbox" :value="Number(area.workAreaId)" /></td><td><strong class="member-name">{{ area.name }}</strong><small class="account-id">{{ area.adminRegion }} · {{ area.shapeType }} <template v-if="area.shapeType==='CIRCLE'">· 半径 {{ area.radiusM }} 米</template></small></td><td>{{ area.managerName }}</td><td class="coordinate-cell">{{ Number(area.centerLongitude).toFixed(6) }}° E<br/>{{ Number(area.centerLatitude).toFixed(6) }}° N</td><td>v{{ area.boundaryVersion }}</td><td><button class="text-button task-count-link" @click="router.push(`/manager/areas/${area.workAreaId}/tasks`)">查看区域与任务</button><small class="account-id">{{ area.taskCount }} 项任务 · {{ area.subareaCount }} 个分区</small></td><td><span class="state-badge" :class="area.status==='ACTIVE'?'state-active':'state-disabled'">{{ area.status==='ACTIVE'?'启用':'停用' }}</span></td><td class="area-row-actions"><button class="text-button" @click="openWorkArea(area)">编辑</button><button class="text-button" @click="showWorkAreaHistory(area)">版本</button><button class="text-button" @click="setWorkAreaState(area,area.status==='ACTIVE'?'DISABLED':'ACTIVE')">{{ area.status==='ACTIVE'?'停用':'启用' }}</button></td></tr>
          <tr v-if="!workAreas.length"><td colspan="8" class="empty-row">{{ workAreaQuery?'没有匹配的作业区。':'尚未建档作业区。请先创建作业区并划定边界。' }}</td></tr>
        </tbody></table></div>
        <footer class="table-footer"><span>共 {{ workAreaTotal }} 个作业区</span><div class="pagination"><button :disabled="workAreaPage<=1" @click="loadWorkAreaPage(workAreaPage-1)">上一页</button><span>{{ workAreaPage }} / {{ workAreaPageCount }}</span><button :disabled="workAreaPage>=workAreaPageCount" @click="loadWorkAreaPage(workAreaPage+1)">下一页</button></div><span>每页 {{ workAreaPageSize }} 条</span></footer>
        <p class="fieldwork-footnote">边界采用 WGS84 GeoJSON；修改中心点或边界会生成新版本。含历史任务、现场记录或分区的作业区只能停用，不能删除。</p>
      </section>

      <section v-else class="surface-card data-panel">
        <header class="panel-heading"><div><span class="eyebrow">项目组织</span><h2>调查项目</h2><p>项目可关联多个本单位作业区，并为项目单独配置负责人和参与成员。</p></div><button class="primary-button" @click="openProject()">＋ 创建调查项目</button></header>
        <div v-if="loading" class="fieldwork-empty">正在读取项目…</div>
        <div v-else-if="projects.length" class="project-grid">
          <article v-for="project in projects" :key="project.projectId" class="project-card"><header><div class="project-symbol">▤</div><span class="state-badge" :class="project.status === 'ACTIVE' ? 'state-active' : 'state-disabled'">{{ project.status === 'ACTIVE' ? '进行中' : '已归档' }}</span></header>
            <h3>{{ project.name }}</h3><p class="project-description">{{ project.description || '尚未填写项目目标' }}</p>
            <div class="project-detail"><span>负责人</span><strong>{{ project.managerName }}</strong></div><div class="project-detail"><span>参与成员</span><strong>{{ project.memberNames || '暂未添加' }}</strong></div><div class="project-detail"><span>作业区</span><strong>{{ project.workAreaNames || '未关联' }}</strong></div>
            <footer><span>{{ project.memberCount }} 位成员 · {{ String(project.workAreaIds || '').split(',').filter(Boolean).length }} 个作业区</span><button class="text-button" :disabled="project.status !== 'ACTIVE'" @click="openProject(project)">编辑项目 →</button></footer>
          </article>
        </div>
        <div v-else class="fieldwork-empty"><strong>还没有调查项目</strong><span>创建项目并关联作业区后，即可组织本单位的任务。</span><button class="primary-button" @click="openProject()">创建第一个项目</button></div>
      </section>
    </template>

    <div v-if="memberModal" class="modal-backdrop" @click.self="memberModal = false"><section class="surface-card fieldwork-modal" role="dialog" aria-modal="true" aria-labelledby="member-modal-title"><header><div><span class="eyebrow">本单位成员关系</span><h2 id="member-modal-title">新增外业成员</h2></div><button class="close-button" aria-label="关闭" @click="memberModal = false">×</button></header><p class="modal-copy">从已注册且未加入其他单位的外业人员中选择。</p><label class="form-field"><span>注册执行人员</span><select v-model="selectedCandidateId"><option value="">请选择人员</option><option v-for="person in memberCandidates" :key="person.userId" :value="String(person.userId)">{{ person.displayName }} · {{ person.username }}</option></select></label><p v-if="!memberCandidates.length" class="empty-hint">没有可加入的注册执行人员。</p><footer><button class="secondary-button" @click="memberModal = false">取消</button><button class="primary-button" :disabled="busy || !selectedCandidateId" @click="submitMember">{{ busy ? '保存中…' : '加入本单位' }}</button></footer></section></div>

    <div v-if="projectModal" class="modal-backdrop" @click.self="projectModal = false"><section class="surface-card fieldwork-modal project-form-modal" role="dialog" aria-modal="true" aria-labelledby="project-modal-title"><header><div><span class="eyebrow">调查项目</span><h2 id="project-modal-title">{{ projectForm.projectId ? '编辑项目' : '创建调查项目' }}</h2></div><button class="close-button" aria-label="关闭" @click="projectModal = false">×</button></header><label class="form-field"><span>项目名称</span><input v-model.trim="projectForm.name" maxlength="180" placeholder="例如：秋季生物多样性调查" /></label><label class="form-field"><span>调查目标</span><textarea v-model.trim="projectForm.description" rows="3" placeholder="简要描述调查目标与范围" /></label><label class="form-field"><span>负责人</span><select v-model="projectForm.managerUserId"><option value="">请选择负责人</option><option v-for="person in projectOptions.managers" :key="person.userId" :value="String(person.userId)">{{ person.displayName }}</option></select></label><fieldset class="choice-field"><legend>参与成员</legend><div v-if="projectOptions.members.length" class="choice-grid"><label v-for="person in projectOptions.members" :key="person.userId" class="choice-row"><input type="checkbox" :checked="projectForm.memberUserIds.includes(Number(person.userId))" @change="projectForm.memberUserIds = toggleSelection(projectForm.memberUserIds, person.userId)" /><span>{{ person.displayName }}</span></label></div><p v-else class="empty-hint">先在“成员管理”加入外业人员。</p></fieldset><fieldset class="choice-field"><legend>关联作业区 <small>至少选择一个</small></legend><div v-if="projectOptions.workAreas.length" class="choice-grid"><label v-for="area in projectOptions.workAreas" :key="area.workAreaId" class="choice-row"><input type="checkbox" :checked="projectForm.workAreaIds.includes(Number(area.workAreaId))" @change="projectForm.workAreaIds = toggleSelection(projectForm.workAreaIds, area.workAreaId)" /><span>{{ area.name }} <small>{{ area.adminRegion }}</small></span></label></div><p v-else class="empty-hint">本单位还没有可关联的作业区。</p></fieldset><footer><button class="secondary-button" @click="projectModal = false">取消</button><button class="primary-button" :disabled="busy || !projectForm.name.trim() || !projectForm.managerUserId || !projectForm.workAreaIds.length" @click="submitProject">{{ busy ? '保存中…' : '保存项目' }}</button></footer></section></div>

    <div v-if="organizationModal" class="modal-backdrop" @click.self="organizationModal = false"><section class="surface-card fieldwork-modal" role="dialog" aria-modal="true" aria-labelledby="organization-modal-title"><header><div><span class="eyebrow">平台管理</span><h2 id="organization-modal-title">创建调查单位</h2></div><button class="close-button" aria-label="关闭" @click="organizationModal = false">×</button></header><label class="form-field"><span>单位名称</span><input v-model.trim="organizationForm.name" maxlength="160" placeholder="输入单位名称" /></label><label class="form-field"><span>单位简介</span><textarea v-model.trim="organizationForm.description" rows="3" placeholder="单位工作范围或简介" /></label><label class="form-field"><span>授权单位管理员</span><select v-model="organizationForm.managerUserId"><option value="">请选择已注册管理员</option><option v-for="person in managerCandidates" :key="person.userId" :value="String(person.userId)">{{ person.displayName }} · {{ person.username }}</option></select></label><p v-if="!managerCandidates.length" class="empty-hint">没有尚未加入单位的管理员账号。</p><footer><button class="secondary-button" @click="organizationModal = false">取消</button><button class="primary-button" :disabled="busy || !organizationForm.name.trim() || !organizationForm.managerUserId" @click="submitOrganization">{{ busy ? '创建中…' : '创建并授权' }}</button></footer></section></div>

    <div v-if="managerModalOrganization" class="modal-backdrop" @click.self="managerModalOrganization = null"><section class="surface-card fieldwork-modal" role="dialog" aria-modal="true" aria-labelledby="authorize-modal-title"><header><div><span class="eyebrow">{{ managerModalOrganization.name }}</span><h2 id="authorize-modal-title">授权单位管理员</h2></div><button class="close-button" aria-label="关闭" @click="managerModalOrganization = null">×</button></header><label class="form-field"><span>管理员账号</span><select v-model="selectedManagerId"><option value="">请选择已注册管理员</option><option v-for="person in managerCandidates" :key="person.userId" :value="String(person.userId)">{{ person.displayName }} · {{ person.username }}</option></select></label><p v-if="!managerCandidates.length" class="empty-hint">没有尚未加入单位的管理员账号。</p><footer><button class="secondary-button" @click="managerModalOrganization = null">取消</button><button class="primary-button" :disabled="busy || !selectedManagerId" @click="submitAuthorizeManager">{{ busy ? '授权中…' : '确认授权' }}</button></footer></section></div>

    <div v-if="workAreaModal" class="modal-backdrop area-modal-backdrop" @click.self="workAreaModal = false"><section class="surface-card fieldwork-modal work-area-modal" role="dialog" aria-modal="true" aria-labelledby="work-area-modal-title">
      <header><div><span class="eyebrow">{{ context?.organizationName }} · WGS84</span><h2 id="work-area-modal-title">{{ workAreaForm.workAreaId ? '编辑作业区' : '新建作业区' }}</h2><p>先填写区域资料，再在地图上设置中心点和闭合边界。</p></div><button class="close-button" aria-label="关闭" @click="workAreaModal=false">×</button></header>
      <div class="area-form-grid">
        <div class="area-form-fields">
          <label class="form-field"><span>作业区名称</span><input v-model.trim="workAreaForm.name" maxlength="160" placeholder="例如：林地A" /></label>
          <label class="form-field"><span>生境</span><textarea v-model.trim="workAreaForm.habitat" rows="3" placeholder="森林、湿地、河岸带等" /></label>
          <label class="form-field"><span>重点动植物</span><textarea v-model.trim="workAreaForm.keySpecies" rows="2" placeholder="可填写重点观察物种；未知可留空" /></label>
          <label class="form-field"><span>行政区划</span><input v-model.trim="workAreaForm.adminRegion" maxlength="160" placeholder="省、市、区县" /></label>
          <label class="form-field"><span>作业区负责人</span><select v-model="workAreaForm.managerUserId"><option value="">请选择本单位管理员</option><option v-for="person in workAreaOptions.managers" :key="person.userId" :value="String(person.userId)">{{ person.displayName }}</option></select></label>
          <div class="coordinate-form-row"><label class="form-field"><span>经度 longitude（WGS84）</span><input v-model="workAreaForm.centerLongitude" type="number" min="-180" max="180" step="0.0000001" @input="manualWorkAreaCenter" /></label><label class="form-field"><span>纬度 latitude（WGS84）</span><input v-model="workAreaForm.centerLatitude" type="number" min="-90" max="90" step="0.0000001" @input="manualWorkAreaCenter" /></label></div>
          <div class="coordinate-actions"><button type="button" class="secondary-button" @click="captureWorkAreaGps">使用设备 GPS</button><span>当前来源：{{ {GPS:'设备 GPS',SYSTEM:'系统定位',MAP:'地图选点',MANUAL:'手工输入',TEST:'测试模拟'}[workAreaForm.source] || workAreaForm.source }}<template v-if="workAreaForm.accuracyM"> · 精度 {{ workAreaForm.accuracyM }} 米</template><template v-if="workAreaForm.measuredAt"> · {{ new Date(workAreaForm.measuredAt).toLocaleString() }}</template></span></div>
          <label v-if="['MAP','MANUAL','TEST'].includes(workAreaForm.source)" class="form-field"><span>位置来源说明</span><textarea v-model.trim="workAreaForm.sourceReason" rows="2" maxlength="1000" placeholder="说明为何使用地图选点、手工输入或测试坐标" /></label>
          <div class="area-version-hint">边界形状：{{ {RECTANGLE:'矩形',CIRCLE:'圆形',POLYGON:'多边形'}[workAreaForm.shapeType] || '未设置' }}<template v-if="workAreaForm.shapeType==='CIRCLE'"> · 半径 {{ workAreaForm.radiusM || 500 }} 米</template><template v-if="workAreaForm.workAreaId"> · 当前 v{{ workAreas.find(row=>Number(row.workAreaId)===Number(workAreaForm.workAreaId))?.boundaryVersion || '—' }}</template></div>
        </div>
        <WorkAreaMapEditor :center="workAreaMapCenter" v-model:boundary="workAreaForm.boundary" v-model:shape-type="workAreaForm.shapeType" v-model:radius-m="workAreaForm.radiusM" @update:center="setWorkAreaCenter" @source-change="setWorkAreaSource" />
      </div>
      <footer><span>保存后再次进入可还原边界；边界变更会生成新版本。</span><div><button class="secondary-button" @click="workAreaModal=false">取消</button><button class="primary-button" :disabled="busy" @click="submitWorkArea">{{ busy ? '保存中…' : '确认并保存作业区' }}</button></div></footer>
    </section></div>

    <div v-if="workAreaHistoryModal" class="modal-backdrop" @click.self="workAreaHistoryModal=false"><section class="surface-card fieldwork-modal history-modal" role="dialog" aria-modal="true" aria-labelledby="area-history-title"><header><div><span class="eyebrow">不可变空间快照</span><h2 id="area-history-title">作业区边界版本</h2></div><button class="close-button" aria-label="关闭" @click="workAreaHistoryModal=false">×</button></header><div v-if="workAreaHistory.length" class="area-version-list"><article v-for="version in workAreaHistory" :key="version.versionNo"><span class="area-version-number">v{{ version.versionNo }}</span><div><strong>{{ {RECTANGLE:'矩形',CIRCLE:'圆形',POLYGON:'多边形'}[version.shapeType] || version.shapeType }} · {{ version.source }}</strong><small>中心 {{ Number(version.centerLongitude).toFixed(6) }}° E, {{ Number(version.centerLatitude).toFixed(6) }}° N<template v-if="version.radiusM"> · 半径 {{ version.radiusM }} 米</template></small><small v-if="version.measuredAt || version.accuracyM">定位时间 {{ version.measuredAt || '—' }} · 精度 {{ version.accuracyM ?? '—' }} 米</small><small v-if="version.sourceReason">来源说明：{{ version.sourceReason }}</small><small>操作人 {{ version.createdByName || '历史迁移记录' }} · {{ version.createdAt }}</small></div></article></div><p v-else class="empty-hint">暂无边界版本记录。</p><footer><button class="secondary-button" @click="workAreaHistoryModal=false">关闭</button></footer></section></div>
  </div>
</template>

<style scoped>
.fieldwork-page{gap:19px}.fieldwork-banner{min-height:172px;padding:27px 34px}.fieldwork-banner h1{margin:7px 0;font-size:clamp(24px,2.6vw,31px)}.fieldwork-banner p{font-size:12px}.fieldwork-banner .banner-emblem{width:78px;height:78px;font-size:30px}.fieldwork-stats{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:13px}.fieldwork-stats .mini-stat{padding:14px 17px}.fieldwork-stats .mini-stat strong{font-size:23px}.fieldwork-stats .mini-stat small{font-size:10px}.fieldwork-section-heading,.fieldwork-tabs,.panel-heading,.table-tools,.table-footer,.organization-card header,.organization-card footer,.project-card header,.project-card footer,.fieldwork-modal header,.fieldwork-modal footer{display:flex;align-items:center;justify-content:space-between;gap:12px}.fieldwork-section-heading h2,.panel-heading h2{margin:4px 0 0;font-size:19px}.fieldwork-section-heading .primary-button,.panel-heading .primary-button{padding:9px 13px;border-radius:8px;font-size:11px}.organization-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:13px}.organization-card{padding:17px 19px;border-radius:13px}.organization-card header>div{display:flex;align-items:center;gap:10px}.unit-mark,.project-symbol{display:grid;place-items:center;width:38px;height:38px;border-radius:11px;background:#eaf3eb;color:#34714a;font-size:18px}.organization-card h3,.project-card h3{margin:0;color:#2a4132;font-size:14px}.organization-card header small{color:#98a29a;font-size:9px}.state-badge{display:inline-flex;align-items:center;padding:4px 8px;border-radius:50px;font-size:9px;font-weight:600;white-space:nowrap}.state-active{background:#e9f3eb;color:#34764a}.state-disabled{background:#f1f1ee;color:#7d827d}.organization-manager{display:flex;justify-content:space-between;gap:12px;margin:15px 0;padding:10px 0;border-top:1px solid #edf0ec;border-bottom:1px solid #edf0ec;font-size:10px}.organization-manager span{color:#829087}.organization-manager strong{color:#435b49}.organization-stats{display:flex;gap:20px;color:#839087;font-size:10px}.organization-stats b{color:#315a3b;font-size:16px}.organization-card footer{justify-content:flex-start;margin-top:13px}.secondary-button,.quiet-button{padding:7px 11px;border:1px solid #dbe4dc;border-radius:7px;background:#fff;color:#46664f;font-size:10px}.text-button{padding:4px 6px;background:transparent;color:#39774d;font-size:10px}.text-button:disabled{color:#aab2ac}.fieldwork-tabs{justify-content:flex-start;border-bottom:1px solid #e5eae4}.fieldwork-tabs button[role=tab]{display:flex;align-items:center;gap:7px;margin-bottom:-1px;padding:11px 12px;border-bottom:2px solid transparent;background:transparent;color:#718078;font-size:11px}.fieldwork-tabs button[role=tab].active{border-color:#2d7148;color:#285f3e;font-weight:700}.fieldwork-tabs button[role=tab] span{display:grid;place-items:center;min-width:19px;height:19px;padding:0 5px;border-radius:20px;background:#eef3ee;color:#68786d;font-size:9px}.fieldwork-tabs .quiet-button{margin-left:auto}.data-panel{padding:20px 21px}.panel-heading{align-items:flex-start;margin-bottom:16px}.panel-heading p{margin:6px 0 0;color:#869188;font-size:10px}.table-tools{flex-wrap:wrap;margin-bottom:12px}.search-field{display:flex;align-items:center;gap:7px;width:min(350px,100%);padding:7px 10px;border:1px solid #e1e8e1;border-radius:8px;color:#809087}.search-field input{width:100%;border:0;outline:0;background:transparent;color:#314639;font-size:10px}.bulk-actions{display:flex;align-items:center;gap:9px;color:#87928a;font-size:10px}.table-scroll{overflow:auto}.fieldwork-table{width:100%;border-collapse:collapse;text-align:left}.fieldwork-table th{padding:10px 9px;background:#f1f5ef;color:#59705e;font-size:10px;font-weight:700;white-space:nowrap}.fieldwork-table td{padding:10px 9px;border-bottom:1px solid #edf0ec;color:#596a5e;font-size:10px;vertical-align:middle}.fieldwork-table input[type=checkbox],.choice-row input{accent-color:#2b7148}.fieldwork-table th:first-child,.fieldwork-table td:first-child{width:34px}.fieldwork-table td strong,.fieldwork-table td small{display:block}.member-name{color:#304737;font-size:11px}.account-id{margin-top:2px;color:#9aa49c;font-size:9px}.duty-pill{display:inline-flex;padding:4px 7px;border-radius:50px;background:#edf2f4;color:#567287;font-size:9px}.duty-manager{background:#edf4ec;color:#477451}.project-cell{max-width:230px;color:#65766b!important}.muted-action{color:#abb3ac;font-size:9px}.empty-row{text-align:center;color:#98a29b!important;padding:29px!important}.table-footer{padding-top:12px;color:#929c94;font-size:9px}.pagination{display:flex;align-items:center;gap:10px}.pagination button{padding:5px 8px;border:1px solid #e0e7df;border-radius:6px;background:#fff;color:#506a57;font-size:9px}.pagination button:disabled{opacity:.45}.project-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}.project-card{padding:16px;border:1px solid #e5ebe4;border-radius:12px;background:#fff}.project-card header{margin-bottom:12px}.project-symbol{width:32px;height:32px;font-size:15px}.project-card h3{font-size:14px}.project-description{min-height:30px;margin:6px 0 12px;color:#87938a;font-size:10px;line-height:1.5}.project-detail{display:grid;grid-template-columns:74px minmax(0,1fr);gap:10px;padding:7px 0;border-top:1px solid #f0f2ef;font-size:9px}.project-detail span{color:#8e9991}.project-detail strong{color:#536458;font-weight:500;overflow-wrap:anywhere}.project-card footer{margin-top:8px;color:#95a097;font-size:9px}.fieldwork-empty{display:grid;justify-items:center;gap:9px;padding:40px 20px;color:#87938a;font-size:11px;text-align:center}.fieldwork-empty strong{color:#435a49;font-size:13px}.fieldwork-footnote{margin:0;padding:11px 13px;border-radius:8px;background:#eaf2e8;color:#527057;font-size:10px}.inline-success{margin:0;padding:9px 12px;border-radius:8px;background:#e9f4ea;color:#32734a;font-size:10px}.modal-backdrop{position:fixed;inset:0;z-index:40;display:grid;place-items:center;padding:18px;background:#13251bb0}.fieldwork-modal{display:grid;gap:13px;width:min(520px,100%);max-height:90vh;overflow:auto;padding:22px;border-radius:15px;background:#fff}.fieldwork-modal header{align-items:flex-start}.fieldwork-modal h2{margin:4px 0 0;color:#2c4233;font-size:18px}.fieldwork-modal footer{justify-content:flex-end;padding-top:4px}.fieldwork-modal footer button{min-height:35px;padding:0 13px;border-radius:8px;font-size:10px}.fieldwork-modal footer .primary-button{background:#28734a;color:#fff}.fieldwork-modal footer .secondary-button{border:1px solid #dbe4dc;background:#fff;color:#486c52}.close-button{width:29px;height:29px;border-radius:8px;background:#f3f6f2;color:#617469;font-size:18px}.modal-copy,.empty-hint{margin:0;color:#859188;font-size:10px;line-height:1.6}.form-field{display:grid;gap:6px;color:#526458;font-size:10px;font-weight:600}.form-field input,.form-field select,.form-field textarea{width:100%;padding:9px 10px;border:1px solid #dce5dc;border-radius:8px;background:#fff;color:#2d4434;outline:none;font:inherit;font-size:10px}.form-field textarea{resize:vertical}.form-field input:focus,.form-field select:focus,.form-field textarea:focus{border-color:#78a985;box-shadow:0 0 0 3px #4e9c6918}.choice-field{min-width:0;margin:0;padding:11px;border:1px solid #e5ebe4;border-radius:9px}.choice-field legend{padding:0 5px;color:#526458;font-size:10px;font-weight:700}.choice-field legend small{color:#8b978e;font-weight:400}.choice-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:7px;max-height:150px;overflow:auto}.choice-row{display:flex;align-items:center;gap:8px;min-width:0;padding:8px;border:1px solid #edf0ec;border-radius:7px;color:#53665a;font-size:9px}.choice-row span{overflow-wrap:anywhere}.choice-row span small{display:block;color:#98a29a;font-size:8px}.project-form-modal{width:min(610px,100%)}
@media(max-width:800px){.fieldwork-stats{grid-template-columns:1fr 1fr}.fieldwork-stats .mini-stat:last-child{grid-column:1/-1}.organization-grid,.project-grid{grid-template-columns:1fr}.panel-heading{flex-direction:column}.panel-heading .primary-button{align-self:flex-start}.bulk-actions{width:100%;flex-wrap:wrap}.table-footer{flex-wrap:wrap}.table-footer>span:last-child{display:none}.fieldwork-table{min-width:670px}}
@media(max-width:520px){.fieldwork-banner{min-height:142px;padding:22px}.fieldwork-banner .banner-emblem{display:none}.fieldwork-stats{gap:8px}.fieldwork-stats .mini-stat{padding:11px}.fieldwork-stats .mini-stat strong{font-size:19px}.fieldwork-stats .mini-stat small{font-size:8px}.fieldwork-section-heading h2{font-size:16px}.fieldwork-section-heading .primary-button{padding:8px 9px;font-size:9px}.data-panel{padding:15px 11px}.fieldwork-tabs button[role=tab]{padding:10px 8px;font-size:10px}.fieldwork-tabs .quiet-button{padding:6px 8px;font-size:9px}.search-field{width:100%}.organization-stats{gap:14px}.choice-grid{grid-template-columns:1fr}.fieldwork-modal{padding:18px}.table-footer{gap:8px}.pagination{gap:6px}}
</style>
