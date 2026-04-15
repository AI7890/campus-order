<template>
  <view class="navBar">
    <image class="index_bg" src="../../../static/bg.png" />
    <button
      class="shop-back"
      :style="{ top: buttonTop + 'px', height: buttonHeight + 'px' }"
      @tap="backToShops"
      aria-label="返回店铺列表"
    >
      <text class="back-chevron">‹</text><text>返回</text>
    </button>
  </view>
</template>
<script>
export default {
  data() {
    return { buttonTop: 28, buttonHeight: 32 }
  },
  created() {
    const info = uni.getSystemInfoSync()
    this.buttonTop = (info.statusBarHeight || 20) + 6
    const rect = uni.getMenuButtonBoundingClientRect && uni.getMenuButtonBoundingClientRect()
    if (rect && rect.height) {
      this.buttonTop = rect.top
      this.buttonHeight = rect.height
    }
  },
  methods: {
    backToShops() {
      uni.switchTab({ url: '/pages/shops/index' })
    },
  },
}
</script>
<style src="./navbar.scss" lang="scss"></style>
<style scoped>
.shop-back {
  position: fixed;
  left: 24rpx;
  z-index: 100;
  padding: 0 22rpx 0 16rpx;
  margin: 0;
  display: flex;
  align-items: center;
  gap: 8rpx;
  background: rgba(0, 0, 0, 0.28);
  border-radius: 40rpx;
  color: white;
  font-size: 26rpx;
  line-height: 1;
}
.shop-back::after {
  border: 1rpx solid rgba(255, 255, 255, 0.3);
  border-radius: 40rpx;
}
.back-chevron {
  font-size: 46rpx;
  line-height: 1;
  margin-top: -4rpx;
}
</style>
