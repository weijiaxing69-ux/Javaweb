<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getPlanDraft, savePlanDraft, publishPlan, getPlanVersions, getPlanVersion } from '../../../../services/execution/plan.js'

const taskId = ref('')
const loading = ref(false)
const saving = ref(false)
const publishing = ref(false)
const dirty = ref(false)
const publishedPlanId = ref(null)
const message = ref('')
const lockVersion = ref(0)
const planId = ref(null)
const versionNo = ref(null)
const snapshots = ref({ area: '{}', requirements: '{}', task: '{}' })
const sites = ref([])
const publishedVersions = ref([])
const selectedVersion = ref(null)
const dronePlan = ref({ enabled: false, surveyAreaText: '', takeoffPointText: '', landingPointText: '', imageRequirementsText: '{}' })

function emptySite() {
  return {
    code: '', name: '', siteType: 'POINT',
    geometryText: '{"type":"Point","coordinates":[116.3,40.0]}',
    mustVisit: true, arrivalRadiusM: '50', maxAccuracyM: '30',
    minPhotos: '1', minAudio: '0', instructions: ''
  }
}

function notify(text, type = 'none') {
  message.value = text
  if (type !== 'none') uni.showToast({ title: text, icon: type, duration: 2200 })
}

function objectFrom(text, label) {
  let value
  try { value = JSON.parse(text) } catch { throw new Error(`${label}不是有效 JSON`) }
  if (!value || Array.isArray(value) || typeof value !== 'object') throw new Error(`${label}必须是 JSON 对象`)
  return value
}

function applyRequirements(value) {
  const requirements = value && typeof value === 'object' && !Array.isArray(value) ? { ...value } : {}
  const drone = requirements.drone && typeof requirements.drone === 'object' && !Array.isArray(requirements.drone)
    ? requirements.drone : {}
  delete requirements.drone
  snapshots.value.requirements = JSON.stringify(requirements, null, 2)
  dronePlan.value = {
    enabled: Boolean(drone.enabled),
    surveyAreaText: drone.surveyArea ? JSON.stringify(drone.surveyArea, null, 2) : '',
    takeoffPointText: drone.takeoffPoint ? JSON.stringify(drone.takeoffPoint, null, 2) : '',
    landingPointText: drone.landingPoint ? JSON.stringify(drone.landingPoint, null, 2) : '',
    imageRequirementsText: JSON.stringify(drone.imageRequirements ?? {}, null, 2)
  }
}

function buildRequirements() {
  const requirements = objectFrom(snapshots.value.requirements, '其他采集要求')
  const drone = {
    enabled: Boolean(dronePlan.value.enabled),
    imageRequirements: objectFrom(dronePlan.value.imageRequirementsText, '无人机影像要求')
  }
  for (const [key, text] of [
    ['surveyArea', dronePlan.value.surveyAreaText],
    ['takeoffPoint', dronePlan.value.takeoffPointText],
    ['landingPoint', dronePlan.value.landingPointText]
  ]) {
    if (!text.trim()) continue
    let geometry
    try { geometry = JSON.parse(text) } catch { throw new Error(`${key}几何 JSON 无效`) }
    if (!geometry || Array.isArray(geometry) || typeof geometry !== 'object') throw new Error(`${key}必须是 GeoJSON 对象`)
    const expectedType = key === 'surveyArea' ? 'Polygon' : 'Point'
    if (geometry.type !== expectedType) throw new Error(`${key}必须使用 GeoJSON ${expectedType}`)
    drone[key] = geometry
  }
  return { ...requirements, drone }
}

function changeDroneEnabled(event) { dronePlan.value.enabled = Boolean(event.detail.value) }

async function loadDraft() {
  if (!taskId.value) return notify('请从任务列表传入任务编号')
  loading.value = true
  try {
    const data = await getPlanDraft(taskId.value)
    planId.value = data.planId
    versionNo.value = data.versionNo
    lockVersion.value = data.lockVersion ?? 0
    snapshots.value = {
      area: JSON.stringify(data.areaSnapshot ?? {}, null, 2),
      requirements: '{}',
      task: JSON.stringify(data.taskSnapshot ?? {}, null, 2)
    }
    applyRequirements(data.requirements ?? {})
    sites.value = (data.sites ?? []).map(site => ({
      ...site,
      geometryText: JSON.stringify(site.geometry),
      arrivalRadiusM: site.arrivalRadiusM == null ? '' : String(site.arrivalRadiusM),
      maxAccuracyM: site.maxAccuracyM == null ? '' : String(site.maxAccuracyM),
      minPhotos: String(site.minPhotos),
      minAudio: String(site.minAudio)
    }))
    dirty.value = false
    publishedPlanId.value = null
    selectedVersion.value = null
    await loadVersions()
    notify(data.planId ? '草稿已载入' : '暂无草稿，可以创建并保存')
  } catch (error) {
    notify(error.message || '读取草稿失败')
  } finally {
    loading.value = false
  }
}

async function loadVersions() {
  try {
    publishedVersions.value = await getPlanVersions(taskId.value)
  } catch (error) {
    publishedVersions.value = []
    notify(error.message || '发布历史暂不可用')
  }
}

async function openVersion(planVersionId) {
  try {
    selectedVersion.value = await getPlanVersion(taskId.value, planVersionId)
  } catch (error) {
    notify(error.message || '读取计划版本失败')
  }
}

function addSite() { sites.value.push(emptySite()); dirty.value = true }
function removeSite(index) { sites.value.splice(index, 1); dirty.value = true }
function changeSiteType(site, event) { site.siteType = ['POINT', 'LINE'][Number(event.detail.value)] || 'POINT' }
function changeMustVisit(site, event) { site.mustVisit = Boolean(event.detail.value) }

async function save() {
  if (saving.value || loading.value || !taskId.value) return
  saving.value = true
  try {
    const payload = {
      lockVersion: lockVersion.value,
      areaSnapshot: objectFrom(snapshots.value.area, '区域快照'),
      requirements: buildRequirements(),
      taskSnapshot: objectFrom(snapshots.value.task, '任务快照'),
      sites: sites.value.map((site, index) => {
        let geometry
        try { geometry = JSON.parse(site.geometryText) } catch { throw new Error(`第 ${index + 1} 个计划点的几何 JSON 无效`) }
        return {
          code: site.code,
          name: site.name,
          siteType: site.siteType,
          orderNo: index,
          geometry,
          mustVisit: site.siteType === 'LINE' ? false : Boolean(site.mustVisit),
          arrivalRadiusM: site.siteType === 'POINT' ? Number(site.arrivalRadiusM) : null,
          maxAccuracyM: site.siteType === 'POINT' ? Number(site.maxAccuracyM) : null,
          minPhotos: Number(site.minPhotos),
          minAudio: Number(site.minAudio),
          instructions: site.instructions || null
        }
      })
    }
    const data = await savePlanDraft(taskId.value, payload)
    planId.value = data.planId
    versionNo.value = data.versionNo
    lockVersion.value = data.lockVersion
    sites.value = (data.sites ?? []).map(site => ({
      ...site,
      geometryText: JSON.stringify(site.geometry),
      arrivalRadiusM: site.arrivalRadiusM == null ? '' : String(site.arrivalRadiusM),
      maxAccuracyM: site.maxAccuracyM == null ? '' : String(site.maxAccuracyM),
      minPhotos: String(site.minPhotos),
      minAudio: String(site.minAudio)
    }))
    dirty.value = false
    notify(`第 ${versionNo.value} 版草稿已保存`, 'success')
  } catch (error) {
    notify(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

function publish() {
  if (publishing.value || saving.value || loading.value || !taskId.value) return
  if (!planId.value) return notify('请先保存草稿，再发布计划')
  if (dirty.value) return notify('计划有未保存的修改，请先保存再发布')
  uni.showModal({
    title: '发布计划',
    content: '发布后本版本将只读，并绑定到任务。确认发布当前草稿吗？',
    success: async result => {
      if (!result.confirm) return
      publishing.value = true
      try {
        const version = await publishPlan(taskId.value, lockVersion.value)
        publishedPlanId.value = version.planId
        selectedVersion.value = version
        await loadVersions()
        notify(`第 ${version.versionNo} 版计划已发布`, 'success')
      } catch (error) {
        notify(error.message || '发布计划失败')
      } finally {
        publishing.value = false
      }
    }
  })
}

onLoad(options => {
  taskId.value = String(options?.taskId || '')
  loadDraft()
})
</script>

<template>
  <view class="page" @input="dirty = true" @change="dirty = true">
    <view class="title">任务计划草稿</view>
    <view class="meta">任务 {{ taskId || '未提供' }}　·　版本 {{ versionNo ?? '未创建' }}　·　并发锁 {{ lockVersion }}</view>
    <view v-if="message" class="notice">{{ message }}</view>
    <view class="section-head">
      <view class="section-title">计划点与样线</view>
      <button class="small-button" @tap="addSite">添加</button>
    </view>
    <view v-for="(site, index) in sites" :key="index" class="site-card">
      <view class="site-title">计划点 {{ index + 1 }} <text class="remove" @tap="removeSite(index)">删除</text></view>
      <input v-model="site.code" class="input" placeholder="编号，如 P01" maxlength="40" />
      <input v-model="site.name" class="input" placeholder="名称" maxlength="120" />
      <picker :range="['POINT', 'LINE']" @change="changeSiteType(site, $event)">
        <view class="picker">类型：{{ site.siteType === 'POINT' ? '样点' : '样线' }}　点击切换</view>
      </picker>
      <label v-if="site.siteType === 'POINT'" class="check"><switch :checked="site.mustVisit" color="#225d3e" @change="changeMustVisit(site, $event)" />必到样点</label>
      <view class="two-fields" v-if="site.siteType === 'POINT'">
        <input v-model="site.arrivalRadiusM" class="input" type="digit" placeholder="到达半径（30—300 米）" />
        <input v-model="site.maxAccuracyM" class="input" type="digit" placeholder="定位误差上限（米）" />
      </view>
      <view class="two-fields">
        <input v-model="site.minPhotos" class="input" type="number" placeholder="最低照片数 0—20" />
        <input v-model="site.minAudio" class="input" type="number" placeholder="最低音频数" />
      </view>
      <textarea v-model="site.geometryText" class="textarea" auto-height placeholder="GeoJSON；WGS84 经度在前、纬度在后" />
      <input v-model="site.instructions" class="input" placeholder="现场说明（可选）" />
    </view>
    <view v-if="sites.length === 0" class="empty">暂时没有计划点，可以先保存空草稿。</view>
    <view class="section-title drone-title">无人机巡查计划</view>
    <view class="hint">当前字段结构待组内确认。巡查区和起降点保存在 requirements.drone；发布前仍需服务端按任务边界校验。</view>
    <label class="check"><switch :checked="dronePlan.enabled" color="#225d3e" @change="changeDroneEnabled" />启用无人机巡查</label>
    <textarea v-model="dronePlan.surveyAreaText" class="textarea" auto-height placeholder="巡查区 GeoJSON Polygon" />
    <textarea v-model="dronePlan.takeoffPointText" class="textarea" auto-height placeholder="起飞点 GeoJSON Point，WGS84 经度在前" />
    <textarea v-model="dronePlan.landingPointText" class="textarea" auto-height placeholder="降落点 GeoJSON Point，WGS84 经度在前" />
    <textarea v-model="dronePlan.imageRequirementsText" class="textarea" auto-height placeholder="影像要求 JSON 对象 {}" />
    <view class="section-title snapshots-title">计划快照 JSON</view>
    <textarea v-model="snapshots.area" class="textarea" auto-height placeholder="区域快照 {}" />
    <textarea v-model="snapshots.requirements" class="textarea" auto-height placeholder="其他采集要求 {}" />
    <textarea v-model="snapshots.task" class="textarea" auto-height placeholder="任务快照 {}" />
    <view class="hint">发布时服务端会重新核对任务与区域信息。地图绘制和权限校验尚待组内接口接入。</view>
    <view class="section-title snapshots-title">已发布版本</view>
    <view v-if="publishedVersions.length === 0" class="hint">暂无已发布版本，或历史接口尚未接入。</view>
    <view v-for="version in publishedVersions" :key="version.planId" class="version-row">
      <text>第 {{ version.versionNo }} 版 · 发布人 {{ version.publishedBy }} · {{ version.publishedAt }}</text>
      <button class="small-button" @tap="openVersion(version.planId)">查看快照</button>
    </view>
    <textarea v-if="selectedVersion" class="textarea" auto-height :value="JSON.stringify(selectedVersion, null, 2)" disabled />
    <button class="action" :disabled="loading || saving" @tap="loadDraft">重新载入</button>
    <button class="action primary" :disabled="loading || saving || publishedPlanId" @tap="save">{{ saving ? '保存中…' : '保存草稿' }}</button>
    <button class="action" :disabled="loading || saving || publishing || !planId || dirty || publishedPlanId" @tap="publish">{{ publishing ? '发布中…' : publishedPlanId ? '已发布' : '发布计划' }}</button>
  </view>
</template>

<style scoped>
.page{padding:18px 16px 36px;color:#24362d}.title{font-size:24px;font-weight:700}.meta{margin:6px 0 14px;color:#607267;font-size:13px;word-break:break-all}.notice,.hint,.empty{padding:11px 12px;margin:10px 0;background:#edf3ee;border-radius:7px;color:#4b6653;font-size:13px}.section-head{display:flex;align-items:center;justify-content:space-between;margin:22px 0 10px}.section-title{font-size:17px;font-weight:700}.small-button{margin:0;padding:4px 14px;font-size:13px;background:#e5efe6;color:#225d3e}.site-card{margin:10px 0;padding:13px;background:#fff;border:1px solid #dce6dd;border-radius:9px}.site-title{display:flex;justify-content:space-between;font-weight:700;margin-bottom:8px}.remove{font-size:13px;color:#a44037;font-weight:400}.input,.picker,.textarea{box-sizing:border-box;width:100%;min-height:42px;margin:6px 0;padding:10px;border:1px solid #cedbd0;border-radius:6px;background:#fff;font-size:14px}.picker{color:#45624c}.check{display:flex;align-items:center;gap:8px;padding:5px 0}.two-fields{display:grid;grid-template-columns:1fr 1fr;gap:8px}.textarea{min-height:76px;font-family:monospace;line-height:1.5}.snapshots-title,.drone-title{margin:22px 0 8px}.action{margin:10px 0 0;background:#edf2ee;color:#225d3e}.primary{background:#225d3e;color:white}.hint{background:#fff5df;color:#785c21}
.version-row{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:10px 0;border-top:1px solid #e1e9e2;font-size:12px}.version-row text{overflow-wrap:anywhere;word-break:break-all}
</style>
