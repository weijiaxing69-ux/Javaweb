import { request, uploadFile } from '../request.js'

const WORKER = 'FIELD_WORKER'
const MANAGER = 'ORG_MANAGER'
const recordsPath = table => `/api/execution/records/${table}`

async function listRecords(table, workflowRole = WORKER) {
  return request(recordsPath(table), { workflowRole })
}

async function createRecord(table, data, workflowRole = WORKER) {
  return request(recordsPath(table), {
    workflowRole,
    method: 'POST',
    data,
    header: { 'Content-Type': 'application/json' }
  })
}

async function updateRecord(table, id, data, workflowRole = MANAGER) {
  return request(`${recordsPath(table)}/${encodeURIComponent(id)}`, {
    workflowRole,
    method: 'PUT',
    data,
    header: { 'Content-Type': 'application/json' }
  })
}

function jsonValue(value, fallback = {}) {
  if (value && typeof value === 'object') return value
  if (typeof value === 'string') {
    try { return JSON.parse(value) } catch { return fallback }
  }
  return fallback
}

function localDateTime(value) {
  function formatLocal(date) {
    const pad = number => String(number).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
  }
  if (!value) return formatLocal(new Date())
  const raw = String(value).trim()
  if (/Z$|[+-]\d{2}:\d{2}$/.test(raw)) return formatLocal(new Date(raw))
  const text = raw.replace('T', ' ').replace(/\.\d+$/, '').slice(0, 19)
  if (text.length === 10) return `${text} 12:00:00`
  if (text.length === 16) return `${text}:00`
  return text
}

async function planForTask(taskId) {
  const plans = await listRecords('task_plan')
  const matching = plans.filter(row => String(row.task_id) === String(taskId))
    .sort((a, b) => Number(b.version_no) - Number(a.version_no) || Number(b.id) - Number(a.id))
  return matching.find(row => row.status === 'PUBLISHED') || matching[0] || null
}

async function executionForTask(taskId, createIfMissing = false) {
  const rows = await listRecords('field_execution')
  const matching = rows.filter(row => String(row.task_id) === String(taskId))
    .sort((a, b) => Number(b.id) - Number(a.id))
  const running = matching.find(row => !row.ended_at)
  if (running || !createIfMissing) return running || matching[0] || null

  const plan = await planForTask(taskId)
  if (!plan || plan.status !== 'PUBLISHED') throw new Error('请先由负责人保存并发布计划，再开始现场执行。')
  const userId = uni.getStorageSync('senzhi-user-id')
  if (!userId) throw new Error('当前会话没有用户编号，请重新选择外业执行身份。')
  return createRecord('field_execution', {
    task_id: Number(taskId),
    plan_id: Number(plan.id),
    started_by: Number(userId),
    started_at: localDateTime(),
    ended_at: null,
    summary: null
  })
}

function haversineMeters(a, b) {
  const radians = degrees => degrees * Math.PI / 180
  const lat1 = radians(Number(a[1]))
  const lat2 = radians(Number(b[1]))
  const deltaLat = lat2 - lat1
  const deltaLon = radians(Number(b[0]) - Number(a[0]))
  const h = Math.sin(deltaLat / 2) ** 2
    + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLon / 2) ** 2
  return 6371000 * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h))
}

function inRing(point, ring) {
  let inside = false
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
    const xi = Number(ring[i][0]); const yi = Number(ring[i][1])
    const xj = Number(ring[j][0]); const yj = Number(ring[j][1])
    const crosses = ((yi > point[1]) !== (yj > point[1]))
      && (point[0] < (xj - xi) * (point[1] - yi) / ((yj - yi) || Number.EPSILON) + xi)
    if (crosses) inside = !inside
  }
  return inside
}

function insideGeometry(point, geometry) {
  if (!geometry) return true
  if (geometry.type === 'Polygon') return inRing(point, geometry.coordinates?.[0] || [])
  if (geometry.type === 'MultiPolygon') return (geometry.coordinates || []).some(polygon => inRing(point, polygon[0] || []))
  return true
}

function siteView(row, check, position) {
  return {
    siteId: String(row.id),
    code: row.code,
    name: row.name,
    siteType: row.site_type,
    orderNo: row.order_no,
    geometry: jsonValue(row.geometry, null),
    mustVisit: row.must_visit === true || row.must_visit === 1 || row.must_visit === '1',
    arrivalRadiusM: row.arrival_radius_m || 50,
    maxAccuracyM: row.max_accuracy_m,
    minPhotos: row.min_photos || 0,
    minAudio: row.min_audio || 0,
    result: check?.result || 'PENDING',
    arrivalResult: check?.result || 'PENDING',
    reason: check?.reason || '尚未记录定位',
    positionId: position?.id || null,
    distanceM: check?.distance_m ?? null,
    lastDistanceM: check?.distance_m ?? null,
    longitude: position?.raw_longitude ?? null,
    latitude: position?.raw_latitude ?? null
  }
}

export async function startExecution(taskId) {
  const execution = await executionForTask(taskId, true)
  return { ...execution, executionId: execution.id, taskStatus: execution.ended_at ? 'COMPLETED' : 'RUNNING' }
}

export async function getExecutionProgress(taskId) {
  const execution = await executionForTask(taskId, false)
  const plan = execution
    ? (await listRecords('task_plan')).find(row => String(row.id) === String(execution.plan_id))
    : await planForTask(taskId)
  const areaSnapshot = jsonValue(plan?.area_snapshot)
  const boundary = areaSnapshot.taskBoundary || areaSnapshot.boundary
    || areaSnapshot.scopeBoundary || areaSnapshot.workAreaBoundary || null
  const planId = execution?.plan_id || plan?.id
  const planSites = planId
    ? (await listRecords('plan_site')).filter(row => String(row.plan_id) === String(planId))
      .sort((a, b) => Number(a.order_no) - Number(b.order_no))
    : []

  let positions = []
  let checks = []
  if (execution) {
    positions = (await listRecords('position_record')).filter(row => String(row.execution_id) === String(execution.id))
    checks = (await listRecords('arrival_check')).filter(row => String(row.execution_id) === String(execution.id))
  }
  const sites = planSites.map(site => {
    const check = checks.find(row => String(row.site_id) === String(site.id))
    const position = check ? positions.find(row => String(row.id) === String(check.position_id)) : null
    return siteView(site, check, position)
  })
  return {
    taskId: Number(taskId),
    taskStatus: execution ? (execution.ended_at ? 'COMPLETED' : 'RUNNING') : 'NOT_STARTED',
    executionId: execution?.id || null,
    planId: planId || null,
    boundary,
    sites,
    completedCount: sites.filter(site => site.result === 'PASSED').length,
    requiredCount: sites.filter(site => site.mustVisit).length,
    passedSiteCount: sites.filter(site => site.result === 'PASSED').length,
    requiredSiteCount: sites.filter(site => site.mustVisit).length
  }
}

export async function recordPosition(taskId, data) {
  const execution = await executionForTask(taskId, true)
  const point = [Number(data.longitude), Number(data.latitude)]
  if (!Number.isFinite(point[0]) || point[0] < -180 || point[0] > 180
    || !Number.isFinite(point[1]) || point[1] < -90 || point[1] > 90) {
    throw new Error('经纬度格式不正确，请输入有效的 WGS84 坐标。')
  }

  const userId = uni.getStorageSync('senzhi-user-id')
  if (!userId) throw new Error('当前会话没有用户编号，请重新选择外业执行身份。')
  const measuredAt = localDateTime(data.measuredAt)
  const source = data.source || 'GPS'
  const position = await createRecord('position_record', {
    execution_id: Number(execution.id),
    user_id: Number(userId),
    raw_longitude: point[0],
    raw_latitude: point[1],
    measured_at: measuredAt,
    accuracy_m: data.accuracyM == null ? null : Number(data.accuracyM),
    source,
    coordinate_system: 'WGS84',
    original_payload: data.originalPayload || { source, coordinateSystem: 'WGS84' }
  })

  // 没选样点时只存位置，不伪造一条到达核验。
  if (!data.siteId) {
    return { positionId: position.id, siteId: null, result: null, distanceM: null,
      insideScope: null, accuracyOk: null, reason: '位置已保存；未选择计划点，因此没有执行到达核验。' }
  }

  const siteId = Number(data.siteId)
  const plan = (await listRecords('task_plan')).find(row => String(row.id) === String(execution.plan_id))
  const siteRow = (await listRecords('plan_site')).find(row => String(row.id) === String(siteId)
    && String(row.plan_id) === String(execution.plan_id))
  if (!siteRow) throw new Error('请先选择当前任务计划中的走查点。')
  const geometry = jsonValue(siteRow.geometry, null)
  if (siteRow.site_type !== 'POINT' || geometry?.type !== 'Point') throw new Error('当前计划点不是可核验的走查点。')

  const distanceM = haversineMeters(point, geometry.coordinates)
  const planData = jsonValue(plan?.area_snapshot)
  const taskBoundary = planData.taskBoundary || planData.boundary || planData.scopeBoundary || planData.workAreaBoundary
  const insideScope = insideGeometry(point, taskBoundary)
  const accuracyLimit = Number(siteRow.max_accuracy_m || 0)
  const hasAccuracy = data.accuracyM !== null && data.accuracyM !== undefined && data.accuracyM !== ''
    && Number.isFinite(Number(data.accuracyM))
  const accuracyOk = !accuracyLimit || (hasAccuracy && Number(data.accuracyM) <= accuracyLimit)
  const radius = Number(siteRow.arrival_radius_m || 50)
  const sourceCanAutoPass = source === 'GPS' || source === 'TEST'
  const passed = sourceCanAutoPass && distanceM <= radius && insideScope && accuracyOk
  let reason = '范围内且位于到达半径内，定位精度符合要求。'
  if (source !== 'GPS' && source !== 'TEST') reason = '人工补位位置已保存，需负责人处理例外，不会自动通过到达核验。'
  else if (!insideScope) reason = '当前位置超出计划任务范围。'
  else if (!accuracyOk) reason = '定位精度不足，请重新定位或提交例外申请。'
  else if (distanceM > radius) reason = `距计划点约 ${Math.round(distanceM)} 米，超过 ${radius} 米到达半径。`

  const check = await createRecord('arrival_check', {
    execution_id: Number(execution.id),
    site_id: siteId,
    position_id: Number(position.id),
    distance_m: Math.round(distanceM * 10) / 10,
    inside_scope: insideScope ? 1 : 0,
    accuracy_ok: accuracyOk ? 1 : 0,
    result: passed ? 'PASSED' : 'FAILED',
    reason
  })
  return {
    ...check,
    positionId: position.id,
    siteId: String(siteId),
    distanceM: Math.round(distanceM * 10) / 10,
    insideScope,
    accuracyOk,
    result: passed ? 'PASSED' : 'FAILED',
    reason
  }
}

export async function getFieldExceptions(taskId) {
  const execution = await executionForTask(taskId, false)
  if (!execution) return []
  return (await listRecords('field_exception'))
    .filter(row => String(row.execution_id) === String(execution.id))
    .sort((a, b) => Number(b.id) - Number(a.id))
    .map(row => ({ ...row, exceptionId: row.id, exceptionType: row.exception_type,
      siteId: row.site_id, positionId: row.position_id, reviewNote: row.review_note }))
}

export async function applyFieldException(taskId, payload) {
  const execution = await executionForTask(taskId, true)
  const userId = uni.getStorageSync('senzhi-user-id')
  const row = await createRecord('field_exception', {
    execution_id: Number(execution.id),
    site_id: payload.siteId ? Number(payload.siteId) : null,
    position_id: payload.positionId ? Number(payload.positionId) : null,
    applicant_id: Number(userId),
    exception_type: payload.exceptionType || 'OTHER',
    reason: payload.reason,
    waive_arrival: payload.waiveArrival ? 1 : 0,
    waive_material: payload.waiveMaterial ? 1 : 0,
    status: 'PENDING',
    reviewer_id: null,
    review_note: null,
    reviewed_at: null
  })
  return { ...row, exceptionId: row.id }
}

export async function reviewFieldException(taskId, exceptionId, payload) {
  const execution = await executionForTask(taskId, false)
  if (!execution) throw new Error('当前任务还没有执行记录。')
  const current = (await listRecords('field_exception', MANAGER))
    .find(row => String(row.id) === String(exceptionId) && String(row.execution_id) === String(execution.id))
  if (!current) throw new Error('找不到这条例外申请。')
  const userId = uni.getStorageSync('senzhi-user-id')
  return updateRecord('field_exception', exceptionId, {
    status: payload.decision === 'APPROVED' ? 'APPROVED' : 'REJECTED',
    reviewer_id: Number(userId),
    review_note: payload.reviewNote,
    reviewed_at: localDateTime()
  }, MANAGER)
}

export async function getFieldObservations(taskId) {
  const execution = await executionForTask(taskId, false)
  if (!execution) return []
  return request(`/api/execution/tasks/${encodeURIComponent(taskId)}/executions/${encodeURIComponent(execution.id)}/observations`, {
    workflowRole: WORKER
  })
}

export async function saveFieldObservation(taskId, siteId, payload, observationId = '') {
  const execution = await executionForTask(taskId, false)
  if (!execution) throw new Error('请先开始任务执行。')
  const path = `/api/execution/tasks/${encodeURIComponent(taskId)}/executions/${encodeURIComponent(execution.id)}/sites/${encodeURIComponent(siteId)}/observations`
  return request(observationId ? `${path}/${encodeURIComponent(observationId)}` : path, {
    workflowRole: WORKER,
    method: observationId ? 'PUT' : 'POST',
    data: {
      provisional_name: payload.provisionalName || '待鉴定',
      observed_at: localDateTime(payload.observedAt),
      habitat: payload.habitat,
      quantity: payload.quantity === '' ? null : Number(payload.quantity),
      description: payload.description || null
    },
    header: { 'Content-Type': 'application/json' }
  })
}

export function uploadObservationMedia(taskId, observationId, filePaths) {
  return Promise.all(filePaths.map(filePath => uploadFile(
    `/api/execution/tasks/${encodeURIComponent(taskId)}/observations/${encodeURIComponent(observationId)}/media`,
    filePath,
    WORKER,
    'files'
  )))
}

export async function getFlightRecords(taskId) {
  const execution = await executionForTask(taskId, false)
  if (!execution) return []
  return (await listRecords('flight_record'))
    .filter(row => String(row.execution_id) === String(execution.id))
    .sort((a, b) => Number(a.id) - Number(b.id))
    .map(row => ({ ...row, flightId: row.id, flightNo: row.flight_no, operatorId: row.operator_id,
      startedAt: row.started_at, endedAt: row.ended_at, exceptionNote: row.exception_note }))
}

export async function createFlightRecord(taskId, data) {
  const execution = await executionForTask(taskId, true)
  const userId = uni.getStorageSync('senzhi-user-id')
  const row = await createRecord('flight_record', {
    execution_id: Number(execution.id),
    operator_id: Number(userId),
    flight_no: data.flightNo,
    started_at: localDateTime(data.startedAt),
    ended_at: localDateTime(data.endedAt),
    description: data.description || null,
    exception_note: data.exceptionNote || null
  })
  return { ...row, flightId: row.id, flightNo: row.flight_no, operatorId: row.operator_id }
}

export function uploadFlightMedia(taskId, flightId, filePaths) {
  return Promise.all(filePaths.map(filePath => uploadFile(
    `/api/execution/tasks/${encodeURIComponent(taskId)}/flights/${encodeURIComponent(flightId)}/media`,
    filePath,
    WORKER,
    'files'
  )))
}

export function getFlightMedia(taskId, flightId) {
  return request(`/api/execution/tasks/${encodeURIComponent(taskId)}/flights/${encodeURIComponent(flightId)}/media`, {
    workflowRole: WORKER
  })
}
