import { ensureLocationPrivacy } from './privacy'
import { request } from './request'
export default {
  data() {
    return {
      distanceLabel: '点击开启步行距离更新',
      distanceRunning: false,
      distanceBusy: false,
      distanceTimer: null,
      distanceEpoch: 0,
    }
  },
  onShow() {
    this.distanceRunning = true
    uni.getSetting({
      success: (r) => {
        if (
          this.distanceRunning &&
          r.authSetting['scope.userLocation'] &&
          uni.getStorageSync('walking-refresh-consent')
        )
          this.startDistance()
      },
    })
  },
  onHide() {
    this.stopDistance()
  },
  onUnload() {
    this.stopDistance()
  },
  methods: {
    stopDistance() {
      this.distanceRunning = false
      this.distanceEpoch++
      clearInterval(this.distanceTimer)
      this.distanceTimer = null
      this.distanceBusy = false
    },
    enableDistance() {
      uni.showModal({
        title: '更新步行距离',
        content: '停留在点餐页时每分钟获取位置，并发送至后端和高德计算步行距离；离开页面即停止。',
        confirmText: '开启',
        success: (r) => {
          if (r.confirm) {
            uni.setStorageSync('walking-refresh-consent', true)
            this.startDistance()
          }
        },
      })
    },
    startDistance() {
      if (!this.distanceRunning) return
      this.refreshDistance()
      if (!this.distanceTimer) this.distanceTimer = setInterval(() => this.refreshDistance(), 60000)
    },
    async refreshDistance() {
      if (this.distanceBusy || !this.distanceRunning || !this.$store.state.token) return
      const epoch = this.distanceEpoch
      this.distanceBusy = true
      try {
        await ensureLocationPrivacy()
        if (!this.distanceRunning || epoch !== this.distanceEpoch) return
        const pos = await new Promise((resolve, reject) => {
          const timer = setTimeout(() => reject({ msg: '定位超时，点击重试' }), 12000)
          uni.getLocation({
            type: 'gcj02',
            success: (r) => {
              clearTimeout(timer)
              resolve(r)
            },
            fail: (e) => {
              clearTimeout(timer)
              reject(e)
            },
          })
        })
        if (!this.distanceRunning || epoch !== this.distanceEpoch) return
        const r = await request({
          url: '/user/shop/walking-distance',
          method: 'POST',
          params: { longitude: pos.longitude, latitude: pos.latitude },
        })
        if (!this.distanceRunning || epoch !== this.distanceEpoch) return
        const m = Number(r.data.distanceMeters)
        if (!Number.isFinite(m) || m < 0) throw { msg: '距离查询失败' }
        const now = new Date()
        this.distanceLabel =
          '距店步行约 ' +
          (m < 1000 ? Math.round(m) + ' 米' : (m / 1000).toFixed(1) + ' 公里') +
          ' · ' +
          String(now.getHours()).padStart(2, '0') +
          ':' +
          String(now.getMinutes()).padStart(2, '0') +
          ' 更新'
      } catch (e) {
        if (epoch !== this.distanceEpoch) return
        this.distanceLabel = (e.msg || '距离更新失败') + '，点击重试'
        clearInterval(this.distanceTimer)
        this.distanceTimer = null
        if (/auth|deny/i.test(e.errMsg || '')) {
          uni.removeStorageSync('walking-refresh-consent')
          this.distanceLabel = '未授权定位，点击开启'
        }
      } finally {
        if (epoch === this.distanceEpoch) this.distanceBusy = false
      }
    },
  },
}
