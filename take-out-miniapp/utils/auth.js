import store from '../store'
let redirecting = false
export function requireLogin() {
  if (store.state.token) return true
  const pages = getCurrentPages()
  if (pages.length && pages[pages.length - 1].route === 'pages/login/index') return false
  if (!redirecting) {
    redirecting = true
    uni.reLaunch({
      url: '/pages/login/index',
      complete: () => {
        redirecting = false
      },
    })
  }
  return false
}
export function logout() {
  store.commit('resetSession')
  requireLogin()
}
export function installAuth(Vue) {
  Vue.mixin({
    onLoad() {
      requireLogin()
    },
    onShow() {
      requireLogin()
    },
  })
  for (const method of ['navigateTo', 'redirectTo', 'reLaunch', 'switchTab']) {
    uni.addInterceptor(method, {
      invoke(args) {
        if (args.url.split('?')[0] === '/pages/login/index') return
        if (!requireLogin()) return false
      },
    })
  }
}
