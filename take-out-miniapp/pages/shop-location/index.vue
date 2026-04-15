<template>
  <view class="location-page">
    <view class="card">
      <view class="title">{{ shop ? shop.name : '店铺位置' }}</view>
      <view class="address">{{ shop ? shop.address : '正在加载…' }}</view>
      <view class="distance">{{ distanceText }}</view>
      <view class="hint"
        >步行距离由高德路线规划提供，校园道路、出入口及通行限制以实际情况为准。</view
      >
    </view>
    <map
      v-if="shop && shop.locationReady"
      class="shop-map"
      :longitude="shop.longitude"
      :latitude="shop.latitude"
      :scale="16"
      :markers="markers"
      :include-points="points"
    />
    <view v-else class="map-empty">{{ error || '正在读取店铺位置…' }}</view>
    <view class="card">
      <view class="hint"
        >点击定位后，您的位置将经后端发送给高德用于查询步行距离。本项目不保存此次位置；不授权也可继续点餐。</view
      >
      <view v-if="user" class="hint"
        >本次定位：{{ user.longitude.toFixed(6) }},
        {{
          user.latitude.toFixed(6)
        }}。开发者工具可能返回模拟位置，请在调试器的定位模拟设置中核对，或使用真机测试。</view
      >
      <view v-if="error && shop && shop.locationReady" class="error">{{ error }}</view>
      <button :disabled="busy || !shop || !shop.walkingReady" class="locate" @tap="locate">
        {{ busy ? '正在定位并查询…' : '定位并查询步行距离' }}
      </button>
      <button v-if="denied" @tap="openSettings">打开定位授权设置</button>
      <button v-if="!shop" @tap="loadShop">重新加载店铺信息</button>

      <view class="hint">地图标记显示店铺和本次定位位置，不表示路线轨迹。</view>
    </view>
  </view>
</template>
<script>
import { ensureLocationPrivacy } from '../../utils/privacy'
import { request } from '../../utils/request'
export default {
  data() {
    return {
      shop: null,
      user: null,
      meters: null,
      busy: false,
      denied: false,
      error: '',
      alive: true,
    }
  },
  computed: {
    distanceText() {
      if (this.meters === null) return '步行距离待查询'
      return this.meters < 1000
        ? '步行约 ' + Math.round(this.meters) + ' 米'
        : '步行约 ' + (this.meters / 1000).toFixed(1) + ' 公里'
    },
    markers() {
      if (!this.shop || !this.shop.locationReady) return []
      const result = [
        {
          id: 1,
          longitude: this.shop.longitude,
          latitude: this.shop.latitude,
          title: this.shop.name,
          callout: { content: this.shop.name, display: 'ALWAYS', padding: 8 },
        },
      ]
      if (this.user)
        result.push({
          id: 2,
          longitude: this.user.longitude,
          latitude: this.user.latitude,
          title: '我的位置',
          callout: { content: '我的位置', display: 'ALWAYS', padding: 8 },
        })
      return result
    },
    points() {
      // 远处模拟定位不参与自动缩放，保持店铺周边地图可见。
      const nearby =
        this.user &&
        this.shop &&
        Math.abs(this.user.longitude - this.shop.longitude) < 1 &&
        Math.abs(this.user.latitude - this.shop.latitude) < 1
      return this.markers
        .filter((m) => nearby || m.id === 1)
        .map((m) => ({ longitude: m.longitude, latitude: m.latitude }))
    },
  },
  onLoad() {
    this.loadShop().then(() => {
      if (!this.shop || !this.shop.walkingReady) return
      uni.showModal({
        title: '查看我的位置',
        content: '获取当前位置，并发送至后端和高德查询到店步行距离。',
        confirmText: '定位',
        success: (r) => {
          if (r.confirm && this.alive) this.locate()
        },
      })
    })
  },
  onUnload() {
    this.alive = false
  },
  methods: {
    async loadShop() {
      this.error = ''
      try {
        const res = await request({ url: '/user/shop/location' })
        this.shop = res.data
        if (!this.shop.locationReady) this.error = '店铺坐标尚未配置，暂时无法显示地图和步行距离'
        else if (!this.shop.walkingReady) this.error = '步行距离服务尚未启用，请稍后再试'
      } catch (err) {
        this.error = err.msg || '店铺信息读取失败，请重试'
      }
    },
    async locate() {
      if (this.busy) return
      if (!this.$store.state.token) {
        uni.showToast({ title: '请先返回首页完成登录', icon: 'none' })
        return
      }
      this.busy = true
      this.denied = false
      this.error = ''
      this.meters = null
      this.user = null
      try {
        await ensureLocationPrivacy()
        if (!this.alive) return
        const location = await new Promise((resolve, reject) => {
          const timer = setTimeout(
            () => reject({ msg: '定位超时，请检查设备定位服务后重试' }),
            12000,
          )
          uni.getLocation({
            type: 'gcj02',
            success: (value) => {
              clearTimeout(timer)
              resolve(value)
            },
            fail: (err) => {
              clearTimeout(timer)
              reject(err)
            },
          })
        })
        if (!this.alive) return
        const lng = Number(location.longitude),
          lat = Number(location.latitude)
        if (
          !Number.isFinite(lng) ||
          !Number.isFinite(lat) ||
          Math.abs(lng) > 180 ||
          Math.abs(lat) > 90
        )
          throw { msg: '定位坐标无效，请重新定位' }
        this.user = { longitude: lng, latitude: lat }
        const result = await request({
          url: '/user/shop/walking-distance',
          method: 'POST',
          params: this.user,
          timeout: 15000,
        })
        if (!this.alive) return
        const meters = Number(result.data.distanceMeters)
        if (!Number.isFinite(meters) || meters < 0) throw { msg: '步行距离数据异常，请重试' }
        this.meters = meters
      } catch (err) {
        this.denied = /auth deny|auth denied|authorize.*deny/i.test(err.errMsg || '')
        this.error = this.denied
          ? '未获得定位授权，您仍可返回首页点餐'
          : err.msg || '无法获取位置，请检查系统定位及小程序定位权限'
      } finally {
        this.busy = false
      }
    },
    openSettings() {
      uni.openSetting({})
    },
  },
}
</script>
<style scoped>
.location-page {
  min-height: 100vh;
  background: #f7f6f2;
  padding: 24rpx;
  box-sizing: border-box;
}
.card {
  background: white;
  border-radius: 20rpx;
  padding: 28rpx;
  margin-bottom: 24rpx;
}
.title {
  font-size: 36rpx;
  font-weight: 700;
  color: #344c33;
}
.address {
  font-size: 28rpx;
  margin-top: 14rpx;
}
.distance {
  font-size: 38rpx;
  font-weight: 600;
  margin: 24rpx 0;
  color: #344c33;
}
.hint {
  color: #777;
  font-size: 24rpx;
  line-height: 1.7;
  margin: 12rpx 0;
}
.shop-map {
  width: 100%;
  height: 580rpx;
  margin-bottom: 24rpx;
}
.map-empty {
  padding: 80rpx 24rpx;
  text-align: center;
  color: #777;
}
.error {
  color: #a54a2b;
  font-size: 26rpx;
  margin: 18rpx 0;
}
.locate {
  background: #344c33;
  color: white;
  margin: 24rpx 0;
  font-size: 28rpx;
}
</style>
