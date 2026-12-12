import { request } from '../http.js'

export function community(path, options = {}) {
  return request(path.startsWith('/api/') ? path : '/api/community' + path, options)
}

export const write = (path, method, body) => community(path, { method, body: JSON.stringify(body) })
export const get = (path) => community(path)
export const post = (path, body) => write(path, 'POST', body)
export const put = (path, body) => write(path, 'PUT', body)
export const patch = (path, body) => write(path, 'PATCH', body)
export const del = (path) => write(path, 'DELETE', null)

// —— 帖子 ——
export const listPosts = (query = {}) => community('/posts?' + new URLSearchParams(query))
export const getPost = (id) => community(`/posts/${id}`)
export const createPost = (body) => post('/posts', body)
export const updatePost = (id, body) => patch(`/posts/${id}`, body)
export const submitPost = (id) => post(`/posts/${id}/submit`, {})
export const deletePost = (id) => del(`/posts/${id}`)

// —— 评论与点赞 ——
export const listComments = (id, query = {}) => community(`/posts/${id}/comments?` + new URLSearchParams(query))
export const createComment = (id, body) => post(`/posts/${id}/comments`, body)
export const deleteComment = (id) => del(`/comments/${id}`)
export const like = (id) => put(`/posts/${id}/like`, {})
export const unlike = (id) => del(`/posts/${id}/like`)

// —— 举报与审核 ——
export const listReports = (query = {}) => community('/reports?' + new URLSearchParams(query))
export const createReport = (body) => post('/reports', body)
export const resolveReport = (id, body) => post(`/reports/${id}/resolve`, body)
export const listContentReviews = (query = {}) => community('/content-reviews?' + new URLSearchParams(query))
// 待审核帖子版本：审核页直接选择，不用手填版本编号
export const listPendingRevisions = () => community('/content-reviews/pending')
export const decideContent = (body) => post('/content-reviews', body)

// —— 专家申请与目录 ——
export const applyExpert = (body) => post('/expert-applications', body)
export const listApplications = (query = {}) => community('/expert-applications?' + new URLSearchParams(query))
export const getApplication = (id) => community(`/expert-applications/${id}`)
export const approveExpert = (id, body) => post(`/expert-applications/${id}/approve`, body)
export const returnApplication = (id, body) => post(`/expert-applications/${id}/return`, body)
export const listExperts = (query = {}) => community('/experts?' + new URLSearchParams(query))

// —— 专家问题 ——
export const listQuestions = (query = {}) => community('/expert-questions?' + new URLSearchParams(query))
export const getQuestion = (id) => community(`/expert-questions/${id}`)
export const createQuestion = (body) => post('/expert-questions', body)
export const assignQuestion = (id, body) => post(`/expert-questions/${id}/assign`, body)
export const acceptQuestion = (id) => post(`/expert-questions/${id}/accept`, {})
export const rejectQuestion = (id) => post(`/expert-questions/${id}/reject`, {})
export const addMessage = (id, body) => post(`/expert-questions/${id}/messages`, body)
export const closeQuestion = (id, body) => post(`/expert-questions/${id}/close`, body)
// 关闭后：自己关闭可直接重开，他人关闭需申请；已关闭问题可申请公开。
export const reopenQuestion = (id, body = {}) => post(`/expert-questions/${id}/reopen`, body)
export const approveReopen = (id) => post(`/expert-questions/${id}/reopen/approve`, {})
export const rejectReopen = (id, body = {}) => post(`/expert-questions/${id}/reopen/reject`, body)
// 公开由提问人或管理员直接设置，不需要申请审批。
export const decidePublic = (id, body) => post(`/expert-questions/${id}/public`, body)

// —— 专业复核 ——
export const listVerifications = (query = {}) => community('/verifications?' + new URLSearchParams(query))
export const createVerification = (body) => post('/verifications', body)

// —— 批量删除 ——
export const batchDelete = (resource, ids) => post(`/${resource}/batch-delete`, { ids })
