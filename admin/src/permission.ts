import router from './router'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import Cookies from 'js-cookie'
import request from '@/utils/request'
import { tenant, selectShop } from '@/utils/tenant'
import { UserModule } from '@/store/modules/user'
NProgress.configure({ showSpinner: false })
router.beforeEach(async (to, from, next) => {
  NProgress.start()
  if (to.meta.notNeedAuth) {
    if (to.path === '/login') tenant.ready = false
    next()
    return
  }
  if (!Cookies.get('token')) {
    next('/login')
    return
  }
  try {
    if (!tenant.ready) {
      const response = await request({ url: '/session', method: 'get' })
      const me = response.data.data
      tenant.role = me.role
      tenant.shops = me.shops || []
      const saved = sessionStorage.getItem('xiaozhi-shop')
      const selected = tenant.shops.find((s) => String(s.id) === saved) || tenant.shops[0]
      selectShop(selected ? selected.id : '')
      tenant.ready = true
    }
    if (to.path.startsWith('/employee') || (to.path === '/shops' && tenant.role !== 'DEVELOPER')) {
      next('/dashboard')
      return
    }
    if (!tenant.shopId && to.path !== '/shops') {
      next('/shops')
      return
    }
    next()
  } catch (e) {
    UserModule.ResetToken()
    tenant.ready = false
    next('/login')
  }
})
router.afterEach((to) => {
  NProgress.done()
  document.title = (to.meta.title || '小智外卖') + ' · 小智外卖'
})
