import axios from 'axios'

// 当前用户信息缓存在内存中（非 localStorage，关闭页面即清除）
let currentUser = null

const request = axios.create({
  // 使用相对路径，通过 vue.config.js 的 proxy 代理到后端
  baseURL: '/api',
  timeout: 10000
})

request.interceptors.request.use(
  config => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = 'Bearer ' + token
    }
    return config
  },
  error => {
    return Promise.reject(error)
  }
)

request.interceptors.response.use(
  response => {
    const res = response.data
    if (res.code !== 200) {
      console.error('请求失败:', res.msg)
      return Promise.reject(new Error(res.msg || 'Error'))
    }
    return res
  },
  error => {
    console.error('响应错误:', error)
    return Promise.reject(error)
  }
)

/**
 * 获取当前登录用户信息（内存缓存 + 后端查询）
 */
export async function getCurrentUser() {
  if (currentUser) return currentUser
  if (!localStorage.getItem('token')) return null
  try {
    const res = await request.get('/user/me')
    currentUser = res.data
    return currentUser
  } catch (e) {
    return null
  }
}

/**
 * 清除用户信息缓存（退出登录时调用）
 */
export function clearCurrentUser() {
  currentUser = null
}

export default request
