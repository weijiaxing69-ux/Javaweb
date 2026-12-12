import { createRecord, deleteRecord, getRecord, listRecords, updateRecord } from './records.js'

// 计划页仍按“草稿、计划点、版本”组织界面，底层只访问通用 CRUD 表接口。
function jsonValue(value, fallback = {}) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') {
    try { return JSON.parse(value) } catch { return fallback }
  }
  return fallback
}

function planView(row) {
  const areaSnapshot = jsonValue(row.area_snapshot)
  const requirements = jsonValue(row.requirements)
  const taskSnapshot = jsonValue(row.task_snapshot)
  return {
    planId: row.id,
    taskId: row.task_id,
    status: row.status,
    lockVersion: row.lock_version,
    versionNo: row.version_no,
    areaSnapshot,
    requirements,
    taskSnapshot,
    publishedBy: row.published_by,
    publishedAt: row.published_at,
    updatedAt: row.updated_at
  }
}

function siteView(row) {
  return {
    siteId: row.id,
    planId: row.plan_id,
    code: row.code,
    name: row.name,
    siteType: row.site_type,
    orderNo: row.order_no,
    geometry: jsonValue(row.geometry, null),
    mustVisit: row.must_visit === true || row.must_visit === 1 || row.must_visit === '1',
    arrivalRadiusM: row.arrival_radius_m,
    maxAccuracyM: row.max_accuracy_m,
    minPhotos: row.min_photos,
    minAudio: row.min_audio,
    instructions: row.instructions
  }
}

async function plansForTask(taskId) {
  const rows = await listRecords('task_plan')
  return rows.filter(row => String(row.task_id) === String(taskId))
    .sort((a, b) => Number(b.version_no) - Number(a.version_no) || Number(b.id) - Number(a.id))
}

async function sitesForPlan(planId) {
  const rows = await listRecords('plan_site')
  return rows.filter(row => String(row.plan_id) === String(planId))
    .sort((a, b) => Number(a.order_no) - Number(b.order_no) || Number(a.id) - Number(b.id))
}

function areaValues(areaSnapshot) {
  return {
    workAreaId: areaSnapshot.workAreaId ?? areaSnapshot.work_area_id ?? null,
    workAreaName: areaSnapshot.workAreaName ?? areaSnapshot.work_area_name ?? '',
    boundaryVersion: areaSnapshot.boundaryVersion ?? areaSnapshot.boundary_version ?? null,
    workAreaBoundary: areaSnapshot.workAreaBoundary ?? null,
    subareaId: areaSnapshot.subareaId ?? null,
    subareaName: areaSnapshot.subareaName ?? '',
    subareaCode: areaSnapshot.subareaCode ?? '',
    subareaBoundary: areaSnapshot.subareaBoundary ?? null,
    boundary: areaSnapshot.taskBoundary ?? areaSnapshot.boundary ?? areaSnapshot.scopeBoundary ?? areaSnapshot.workAreaBoundary ?? null
  }
}

// 任务本体由其他模块维护；这里从计划快照恢复展示上下文，首次建计划时用任务 ID 和所选方式初始化。
export async function getPlanContext(taskId, executionMethod = 'GROUND') {
  const plans = await plansForTask(taskId)
  const latest = plans[0] ? planView(plans[0]) : null
  const task = latest?.taskSnapshot || {}
  const area = latest?.areaSnapshot || {}
  return {
    taskId: Number(taskId),
    taskNo: task.taskNo || task.task_no || `任务 ${taskId}`,
    name: task.name || task.taskName || '',
    executionMethod: task.executionMethod || task.execution_method || executionMethod,
    taskStatus: task.taskStatus || task.status || 'DRAFT',
    startsAt: task.startsAt || task.starts_at || '',
    endsAt: task.endsAt || task.ends_at || '',
    currentPlanId: plans.find(row => row.status === 'PUBLISHED')?.id || null,
    areaSnapshot: area,
    taskSnapshot: task,
    ...areaValues(area),
    projectName: area.projectName || '',
    workAreaBoundary: area.workAreaBoundary || null,
    subareaBoundary: area.subareaBoundary || null,
    boundaryVersion: area.boundaryVersion || null,
    workAreaBoundaryVersion: area.workAreaBoundaryVersion || null,
    subareaBoundaryVersion: area.subareaBoundaryVersion || null
  }
}

export async function getPlanDraft(taskId) {
  const plans = await plansForTask(taskId)
  const draft = plans.find(row => row.status === 'DRAFT')
  if (!draft) {
    return { planId: null, taskId: Number(taskId), versionNo: null, lockVersion: 0,
      areaSnapshot: {}, requirements: {}, taskSnapshot: {}, updatedAt: null, sites: [] }
  }
  const plan = planView(draft)
  plan.sites = (await sitesForPlan(plan.planId)).map(siteView)
  return plan
}

export async function savePlanDraft(taskId, payload) {
  const plans = await plansForTask(taskId)
  const draft = plans.find(row => row.status === 'DRAFT')
  const nextVersion = Math.max(0, ...plans.map(row => Number(row.version_no) || 0)) + 1
  const draftData = {
    task_id: Number(taskId),
    status: 'DRAFT',
    lock_version: draft ? (Number(draft.lock_version) || 0) + 1 : 1,
    version_no: draft ? Number(draft.version_no) : nextVersion,
    area_snapshot: payload.areaSnapshot,
    requirements: payload.requirements,
    task_snapshot: payload.taskSnapshot,
    published_by: null,
    published_at: null
  }
  const savedPlan = draft
    ? await updateRecord('task_plan', draft.id, draftData)
    : await createRecord('task_plan', draftData)

  // 通用 CRUD 没有批量事务接口；先删旧计划点，再按页面顺序逐条写入。
  const oldSites = await sitesForPlan(savedPlan.id)
  for (const site of oldSites) await deleteRecord('plan_site', site.id)
  for (const site of payload.sites || []) {
    await createRecord('plan_site', {
      plan_id: savedPlan.id,
      code: site.code,
      name: site.name,
      site_type: site.siteType,
      order_no: site.orderNo,
      geometry: site.geometry,
      must_visit: site.mustVisit ? 1 : 0,
      arrival_radius_m: site.arrivalRadiusM,
      max_accuracy_m: site.maxAccuracyM,
      min_photos: site.minPhotos,
      min_audio: site.minAudio,
      instructions: site.instructions
    })
  }
  const result = planView(savedPlan)
  result.sites = (await sitesForPlan(savedPlan.id)).map(siteView)
  return result
}

export async function publishPlan(taskId, lockVersion) {
  const plans = await plansForTask(taskId)
  const draft = plans.find(row => row.status === 'DRAFT')
  if (!draft) throw new Error('没有可发布的计划草稿。')
  if (Number(draft.lock_version) !== Number(lockVersion)) throw new Error('草稿版本已变化，请重新载入后再发布。')
  const actorId = sessionStorage.getItem('senzhi-user-id')
  if (!actorId) throw new Error('当前会话没有读取到用户编号，请重新选择工作身份。')
  const saved = await updateRecord('task_plan', draft.id, {
    status: 'PUBLISHED',
    published_by: Number(actorId),
    published_at: new Date().toISOString().slice(0, 19).replace('T', ' ')
  })
  return planView(saved)
}

export async function getPlanVersions(taskId) {
  const plans = await plansForTask(taskId)
  return plans.filter(row => row.status === 'PUBLISHED').map(row => {
    const plan = planView(row)
    return { planId: plan.planId, versionNo: plan.versionNo, status: plan.status, publishedAt: plan.publishedAt, updatedAt: plan.updatedAt }
  })
}

export async function getPlanVersion(taskId, planId) {
  const row = await getRecord('task_plan', planId)
  if (!row || String(row.task_id) !== String(taskId)) throw new Error('找不到这个任务的计划版本。')
  const plan = planView(row)
  plan.sites = (await sitesForPlan(planId)).map(siteView)
  return plan
}
