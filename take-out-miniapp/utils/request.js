import store from './../store'
import { baseUrl, releaseConfigError } from './env'
import { requireLogin, logout } from './auth'

export function request({ url = '', params = {}, method = 'GET', timeout = 15000, form = false }) {
  const configError = releaseConfigError()
  if (configError) return Promise.reject({ msg: configError })
  const loginRequest = url === '/user/user/login'
  if (!loginRequest && !requireLogin()) return Promise.reject({ msg: '请先登录' })
  const selectedId = store.state.selectedShop && store.state.selectedShop.id
  const shopRequest =
    !loginRequest &&
    url !== '/user/shops' &&
    url !== '/user/banners' &&
    url !== '/user/all-orders' &&
    url !== '/user/user/logout' &&
    url !== '/user/user/profile' &&
    !url.startsWith('/user/addressBook')
  if (shopRequest && !selectedId) {
    uni.switchTab({ url: '/pages/shops/index' })
    return Promise.reject({ msg: '请先选择店铺' })
  }
  const sessionToken = store.state.token
  return new Promise((resolve, reject) => {
    let task,
      finished = false
    const settle = (callback, value) => {
      if (finished) return
      finished = true
      clearTimeout(timer)
      callback(value)
    }
    const timeoutMessage =
      url === '/user/ai/chat'
        ? 'AI 回复超时，请重试或直接从菜单点餐'
        : '请求超时；如果正在加购，请先查看购物车再重试'
    const timer = setTimeout(() => {
      settle(reject, { msg: timeoutMessage })
      if (task && task.abort) task.abort()
    }, timeout)
    task = uni.request({
      url: baseUrl + url,
      data: params,
      method,
      timeout,
      header: {
        Accept: 'application/json',
        'Content-Type': form ? 'application/x-www-form-urlencoded' : 'application/json',
        authentication: store.state.token,
        'X-Shop-Id': selectedId ? String(selectedId) : '',
      },
      success: (res) => {
        if (finished) return
        if (!loginRequest && sessionToken !== store.state.token) {
          settle(reject, { msg: '登录状态已变化，请重试' })
          return
        }
        if (res.statusCode === 401) {
          logout()
          settle(reject, { msg: '登录已过期，请重新登录' })
          return
        }
        if (
          shopRequest &&
          selectedId !== (store.state.selectedShop && store.state.selectedShop.id)
        ) {
          settle(reject, { msg: '店铺已切换' })
          return
        }
        const data = normalizeMedia(res.data || {})
        if (res.statusCode === 403 && shopRequest) {
          uni.switchTab({ url: '/pages/shops/index' })
        }
        if (res.statusCode >= 200 && res.statusCode < 300 && (data.code === 1 || data.code === 200))
          settle(resolve, data)
        else
          settle(reject, {
            msg:
              data.msg ||
              (res.statusCode === 404
                ? '接口不存在，请确认后端已重启并更新'
                : '服务暂时不可用，请稍后再试'),
          })
      },
      fail: (err) =>
        settle(reject, {
          msg: /timeout/i.test(err.errMsg || '')
            ? timeoutMessage
            : '网络请求失败，请检查后端地址和网络；加购请求失败时请先查看购物车',
        }),
    })
  })
}

// 本机上传的历史 localhost 地址在手机上不可达，仅修正受控 /media/ 路径。
function normalizeMedia(value) {
  if (typeof value === 'string')
    return value.replace(
      /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?(\/media\/[^?#]+)$/,
      (_, host, port, path) => baseUrl.replace(/\/$/, '') + path,
    )
  if (Array.isArray(value)) return value.map(normalizeMedia)
  if (value && typeof value === 'object') {
    Object.keys(value).forEach((k) => {
      value[k] = normalizeMedia(value[k])
    })
  }
  return value
}
