import Vue from 'vue'
export const tenant = Vue.observable({ role: '', shopId: '', shops: [] as any[], ready: false })
export function selectShop(id: any) {
  tenant.shopId = String(id || '')
  sessionStorage.setItem('xiaozhi-shop', tenant.shopId)
}
