// 社区模块移动端 API（uni-app）
// 对齐团队约定：服务层位于 mobile/services/{module}/，复用共享 http 封装（http.js 的 request）。
// 与桌面端 web/src/api/community/index.js 对应同一套后端接口与业务 ID。
import { request } from '../http.js'

// 手动拼接 query string，替代 URLSearchParams（小程序环境不支持）。
export function buildQuery(query = {}) {
  const parts = []
  Object.keys(query || {}).forEach((k) => {
    const v = query[k]
    if (v === undefined || v === null || v === '') return
    parts.push(encodeURIComponent(k) + '=' + encodeURIComponent(v))
  })
  return parts.length ? '?' + parts.join('&') : ''
}

// 社区模块请求：自动补 /api/community 前缀，复用 request 的 Cookie/CSRF/401 处理。
// options 与 http.js 的 request 一致：{ method, data, header }；为兼容旧调用同时接受 { body }。
export function community(path, options = {}) {
  const { body, ...rest } = options
  const opts = { ...rest }
  if (body !== undefined && opts.data === undefined) opts.data = body
  return request('/api/community' + path, opts)
}

export const get = (path) => community(path)
export const write = (path, method, body) => community(path, { method, data: body })
export const post = (path, body) => write(path, 'POST', body)
export const put = (path, body) => write(path, 'PUT', body)
export const patch = (path, body) => write(path, 'PATCH', body)
export const del = (path) => write(path, 'DELETE', null)

// —— 帖子 ——
export const listPosts = (query = {}) => community('/posts' + buildQuery(query))
export const getPost = (id) => community(`/posts/${id}`)
export const createPost = (body) => post('/posts', body)
export const updatePost = (id, body) => patch(`/posts/${id}`, body)
export const submitPost = (id) => post(`/posts/${id}/submit`, {})
export const deletePost = (id) => del(`/posts/${id}`)

// —— 评论与点赞 ——
export const listComments = (id, query = {}) => community(`/posts/${id}/comments` + buildQuery(query))
export const createComment = (id, body) => post(`/posts/${id}/comments`, body)
export const deleteComment = (id) => del(`/comments/${id}`)
export const like = (id) => put(`/posts/${id}/like`, {})
export const unlike = (id) => del(`/posts/${id}/like`)

// —— 举报与审核 ——
export const listReports = (query = {}) => community('/reports' + buildQuery(query))
export const createReport = (body) => post('/reports', body)
export const resolveReport = (id, body) => post(`/reports/${id}/resolve`, body)
export const listContentReviews = (query = {}) => community('/content-reviews' + buildQuery(query))
export const decideContent = (body) => post('/content-reviews', body)

// —— 专家申请与目录 ——
export const applyExpert = (body) => post('/expert-applications', body)
export const listApplications = (query = {}) => community('/expert-applications' + buildQuery(query))
export const getApplication = (id) => community(`/expert-applications/${id}`)
export const approveExpert = (id, body) => post(`/expert-applications/${id}/approve`, body)
export const returnApplication = (id, body) => post(`/expert-applications/${id}/return`, body)
export const listExperts = (query = {}) => community('/experts' + buildQuery(query))

// —— 专家问题 ——
export const listQuestions = (query = {}) => community('/expert-questions' + buildQuery(query))
export const getQuestion = (id) => community(`/expert-questions/${id}`)
export const createQuestion = (body) => post('/expert-questions', body)
export const assignQuestion = (id, body) => post(`/expert-questions/${id}/assign`, body)
export const acceptQuestion = (id) => post(`/expert-questions/${id}/accept`, {})
export const rejectQuestion = (id) => post(`/expert-questions/${id}/reject`, {})
export const addMessage = (id, body) => post(`/expert-questions/${id}/messages`, body)
export const closeQuestion = (id, body) => post(`/expert-questions/${id}/close`, body)

// —— 专业复核 ——
export const listVerifications = (query = {}) => community('/verifications' + buildQuery(query))
export const createVerification = (body) => post('/verifications', body)

// —— 批量删除 ——
export const batchDelete = (resource, ids) => post(`/${resource}/batch-delete`, { ids })
