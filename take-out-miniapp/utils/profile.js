import store from '../store'
import { request } from './request'
import { baseUrl, releaseConfigError } from './env'
import { logout } from './auth'
export async function loadProfile() {
  const r = await request({ url: '/user/user/profile' })
  store.commit('setBaseUserInfo', r.data)
  return r.data
}
export function saveProfile(name, filePath) {
  if (!filePath)
    return request({ url: '/user/user/profile', method: 'POST', params: { name }, form: true })
  const token = store.state.token
  if (releaseConfigError()) return Promise.reject({ msg: releaseConfigError() })
  return new Promise((resolve, reject) =>
    uni.uploadFile({
      url: baseUrl + '/user/user/profile',
      filePath,
      name: 'file',
      formData: { name },
      timeout: 20000,
      header: { authentication: token },
      success: (r) => {
        if (token !== store.state.token) return reject({ msg: '登录状态已变化，请重试' })
        if (r.statusCode === 401) {
          logout()
          return reject({ msg: '登录已过期，请重新登录' })
        }
        try {
          const data = JSON.parse(r.data)
          if (r.statusCode === 200 && data.code === 1) resolve(data)
          else reject({ msg: data.msg || '保存失败' })
        } catch (_) {
          reject({ msg: '保存失败，请重试' })
        }
      },
      fail: () => reject({ msg: '上传失败，请检查网络后重试' }),
    }),
  )
}
