// 社区模块移动端 API 封装（uni-app）
// 与桌面端 web/src/api/community/index.js 对应，复用同一套后端接口与业务 ID。
import { getApiBaseUrl, getCsrfToken, setCsrfToken, setApiBaseUrl } from '../config/env'

// 提供给登录模块：登录成功后注入 CSRF Token / 配置 API 基址。
export { setCsrfToken, setApiBaseUrl }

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

// 统一请求封装：自动拼 API 基址、带 Cookie、写操作带 CSRF 头、解析统一响应结构。
export function community(path, options = {}) {
  const base = getApiBaseUrl()
  return new Promise((resolve, reject) => {
    uni.request({
      url: (base || '') + '/api/community' + path,
      method: options.method || 'GET',
      data: options.body,
      header: {
        'Content-Type': 'application/json',
        ...(getCsrfToken() ? { 'X-CSRF-Token': getCsrfToken() } : {}),
        ...(options.header || {})
      },
      withCredentials: true,
      success: (res) => {
        const body = res.data || {}
        // 未登录 / 登录失效：统一提示
        if (res.statusCode === 401) {
          reject(new Error('请先登录'))
          return
        }
        if (res.statusCode !== 200 || body.code !== 'OK') {
          reject(new Error(body.message || '请求失败'))
          return
        }
        // 登录等接口可能在 data 里回传新的 csrfToken，持久化供后续写操作使用
        if (body.data && body.data.csrfToken) setCsrfToken(body.data.csrfToken)
        resolve(body.data)
      },
      fail: () => reject(new Error('网络连接失败，请检查网络'))
    })
  })
}

export const get = (path) => community(path)
export const write = (path, method, body) => community(path, { method, body })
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
