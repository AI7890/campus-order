<template>
  <view class="page">
    <view class="nav" :style="{ paddingTop: statusHeight + 'px' }"
      ><view class="nav-row" :style="{ height: navHeight + 'px' }"
        ><text class="nav-title">小智外卖</text></view
      ></view
    >
    <view class="directory">
      <swiper
        v-if="banners.length"
        class="banners"
        indicator-dots
        autoplay
        circular
        :interval="5000"
      >
        <swiper-item v-for="banner in banners" :key="banner.id"
          ><view class="banner" @tap="openBanner(banner)"
            ><image
              :src="banner.image || '/static/bg.png'"
              mode="aspectFill"
              class="banner-image"
              @error="bannerError(banner)"
            /><view class="banner-caption"
              ><text>{{ banner.title }}</text
              ><text class="ad">广告 · 进店 ›</text></view
            ></view
          ></swiper-item
        >
      </swiper>
      <view class="search-box"
        ><input
          class="search"
          v-model="keyword"
          placeholder="搜索店铺名称"
          confirm-type="search"
        /><text v-if="keyword" class="clear" @tap="keyword = ''">清除</text></view
      >
      <view class="list-heading"
        ><text
          >发现店铺 <text class="count">{{ filtered.length }}</text></text
        ><view class="filter" role="checkbox" :aria-checked="onlyOpen" @tap="onlyOpen = !onlyOpen">
          <view class="filter-box" :class="{ checked: onlyOpen }"><text v-if="onlyOpen">✓</text></view>
          <text>只看营业中</text>
        </view></view
      >
      <view v-if="loading" class="message">正在加载店铺…</view>
      <view v-if="error" class="message">{{ error }}<button @tap="load">重试</button></view>
      <view v-for="shop in filtered" :key="shop.id" class="card" @tap="enter(shop)">
        <image
          class="cover"
          :src="shop.image || '/static/bg.png'"
          mode="aspectFill"
          @error="imageError(shop)"
        />
        <view class="info"
          ><view class="name">{{ shop.name }}</view
          ><view :class="['status', shop.status === 1 ? 'open' : 'closed']">{{
            shop.status === 1 ? '营业中' : '休息中'
          }}</view
          ><view class="description">{{ shop.description || '用心做好每一餐，欢迎进店选购' }}</view
          ><view class="address">{{ shop.address }}</view></view
        ><text class="arrow">›</text>
      </view>
      <view v-if="!loading && !error && !filtered.length" class="message"
        >{{
          keyword
            ? '没有找到匹配的店铺'
            : onlyOpen
              ? '暂时没有营业中的店铺'
              : '暂无店铺，稍后再来看看'
        }}<text
          v-if="keyword || onlyOpen"
          class="reset"
          @tap="
            keyword = ''
            onlyOpen = false
          "
          >查看全部店铺</text
        ></view
      >
    </view>
  </view>
</template>
<script>
import { request } from '../../utils/request'
export default {
  data() {
    return {
      shops: [],
      banners: [],
      keyword: '',
      onlyOpen: false,
      loading: false,
      error: '',
      statusHeight: 20,
      navHeight: 44,
    }
  },
  computed: {
    filtered() {
      return this.shops.filter(
        (s) => s.name.includes(this.keyword.trim()) && (!this.onlyOpen || s.status === 1),
      )
    },
  },
  onLoad() {
    const info = uni.getSystemInfoSync()
    this.statusHeight = info.statusBarHeight || 20
    const capsule = uni.getMenuButtonBoundingClientRect && uni.getMenuButtonBoundingClientRect()
    if (capsule && capsule.height)
      this.navHeight = capsule.height + Math.max(0, capsule.top - this.statusHeight) * 2
  },
  onShow() {
    if (this.$store.state.token) this.load()
  },
  onPullDownRefresh() {
    this.load().finally(() => uni.stopPullDownRefresh())
  },
  methods: {
    async load() {
      if (this.loading) return
      this.loading = true
      this.error = ''
      try {
        const results = await Promise.all([
          request({ url: '/user/shops' }),
          request({ url: '/user/banners' }).catch(() => ({ data: [] })),
        ])
        this.shops = results[0].data || []
        this.banners = results[1].data || []
      } catch (e) {
        this.error = e.msg || '店铺加载失败'
      } finally {
        this.loading = false
      }
    },
    imageError(shop) {
      this.$set(shop, 'image', '/static/bg.png')
    },
    bannerError(banner) {
      this.banners = this.banners.filter((b) => b.id !== banner.id)
    },
    openBanner(banner) {
      const shop = this.shops.find((s) => String(s.id) === String(banner.shopId))
      if (shop) this.enter(shop)
      else uni.showToast({ title: '店铺已下架，请刷新列表', icon: 'none' })
    },
    enter(shop) {
      this.$store.commit('selectShop', shop)
      uni.reLaunch({ url: '/pages/index/index' })
    },
    profile() {
      uni.switchTab({ url: '/pages/my/my' })
    },
  },
}
</script>
<style scoped>
.page {
  background: #f5f6f1;
  min-height: 100vh;
}
.nav {
  background: #344c33;
  color: white;
}
.nav-row {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}
.personal {
  position: absolute;
  left: 24rpx;
  font-size: 26rpx;
  padding: 12rpx 8rpx;
}
.nav-title {
  font-size: 30rpx;
  font-weight: 600;
}
.directory {
  padding: 24rpx 24rpx 60rpx;
}
.banners {
  height: 260rpx;
  margin-bottom: 24rpx;
  border-radius: 20rpx;
  overflow: hidden;
}
.banner {
  position: relative;
  height: 100%;
}
.banner-image {
  width: 100%;
  height: 100%;
}
.banner-caption {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 30rpx 24rpx 38rpx;
  color: white;
  background: linear-gradient(transparent, rgba(0, 0, 0, 0.65));
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 28rpx;
}
.ad {
  font-size: 20rpx;
  white-space: nowrap;
  margin-left: 14rpx;
}
.search {
  flex: 1;
  min-width: 0;
  background: white;
  border-radius: 16rpx;
  padding: 20rpx 24rpx;
  font-size: 27rpx;
  margin-bottom: 0;
}
.card {
  display: flex;
  align-items: center;
  background: white;
  border-radius: 18rpx;
  padding: 20rpx;
  margin-bottom: 18rpx;
  box-shadow: 0 4rpx 12rpx #00000006;
}
.cover {
  width: 150rpx;
  height: 150rpx;
  flex-shrink: 0;
  border-radius: 12rpx;
}
.info {
  flex: 1;
  min-width: 0;
  padding-left: 20rpx;
}
.name {
  font-size: 30rpx;
  font-weight: bold;
  color: #30382c;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.status {
  display: inline-block;
  font-size: 20rpx;
  padding: 3rpx 9rpx;
  border-radius: 6rpx;
  margin: 8rpx 0;
}
.open {
  background: #edf4e7;
  color: #344c33;
}
.closed {
  background: #f1f1f1;
  color: #888;
}
.description,
.address {
  font-size: 23rpx;
  color: #85877d;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.arrow {
  color: #81917d;
  font-size: 36rpx;
  margin-left: 12rpx;
}
.message {
  text-align: center;
  padding: 60rpx 0;
  color: #888;
}
.search-box {
  display: flex;
  align-items: center;
  background: white;
  border-radius: 16rpx;
  margin-bottom: 24rpx;
}
.clear {
  font-size: 24rpx;
  color: #63755b;
  padding: 20rpx;
}
.list-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 0 2rpx 20rpx;
  font-size: 29rpx;
  font-weight: 600;
  color: #344c33;
}
.count {
  font-size: 23rpx;
  font-weight: 400;
  color: #89927e;
  margin-left: 8rpx;
}
.filter {
  font-size: 23rpx;
  font-weight: 400;
  padding: 9rpx 16rpx;
  border-radius: 24rpx;
  background: #e9efe2;
}
.reset {
  display: block;
  color: #344c33;
  margin-top: 24rpx;
  text-decoration: underline;
}
</style>

<style scoped>
/* Codex frontend-design: campus visual refresh */
.directory {
  padding: 28rpx 24rpx 64rpx;
}
.banners {
  height: 248rpx;
  border-radius: 24rpx;
}
.search-box {
  border: 1rpx solid #e1e7dc;
  box-shadow: 0 5rpx 18rpx rgba(40, 60, 38, 0.03);
}
.card {
  border: 1rpx solid #e4e8df;
  padding: 22rpx;
  border-radius: 20rpx;
  margin-bottom: 20rpx;
}
.cover {
  width: 136rpx;
  height: 136rpx;
  border-radius: 16rpx;
}
.name {
  font-size: 31rpx;
  color: #263c2b;
}
.description,
.address {
  color: #697466;
}
.list-heading {
  margin-top: 30rpx;
  margin-bottom: 22rpx;
}
.filter {
  padding: 14rpx 20rpx;
  color: #344c33;
}
.clear {
  padding: 24rpx;
}
.message {
  line-height: 1.8;
  color: #65705f;
}
</style>

<style scoped>
/* Campus identity: touch-first visual redesign */
.page {
  background: #edf2e7;
}
.nav {
  background: #1d4432;
}
.directory {
  padding-top: 28rpx;
}
.banners {
  height: 280rpx;
  border-radius: 26rpx;
}
.banner-caption {
  padding: 44rpx 26rpx 40rpx;
  font-size: 32rpx;
  font-weight: 600;
}
.search-box {
  border: 2rpx solid #d9e3cf;
  border-radius: 20rpx;
}
.search {
  background: transparent;
  padding: 26rpx;
  font-size: 28rpx;
}
.list-heading {
  padding: 20rpx 0;
  border-bottom: 1rpx solid #d5dfca;
  color: #244b38;
  font-size: 34rpx;
}
.filter {
  background: #dce9bd;
  border-radius: 12rpx;
  font-size: 22rpx;
}
.card {
  border: 0;
  border-left: 6rpx solid #dce9bd;
  border-radius: 22rpx;
  padding: 24rpx;
  margin-bottom: 22rpx;
  box-shadow: 0 8rpx 24rpx rgba(30, 65, 40, 0.045);
}
.cover {
  width: 144rpx;
  height: 144rpx;
  border-radius: 18rpx;
}
.open {
  background: #244b38;
  color: #fff;
  padding: 5rpx 12rpx;
}
.name {
  font-size: 33rpx;
}
.arrow {
  background: #edf3e4;
  border-radius: 50%;
  width: 42rpx;
  height: 42rpx;
  text-align: center;
  line-height: 38rpx;
  color: #244b38;
}
.info {
  padding-left: 22rpx;
}
.address {
  margin-top: 6rpx;
  font-size: 22rpx;
}
</style>

<style scoped>
.filter { display: flex; align-items: center; gap: 10rpx; min-height: 56rpx; }
.filter-box { width: 28rpx; height: 28rpx; box-sizing: border-box; border: 2rpx solid #63755b; border-radius: 4rpx; background: transparent; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.filter-box.checked { background: #244b38; border-color: #244b38; color: #fff; }
.filter-box text { font-size: 23rpx; line-height: 1; }
</style>
