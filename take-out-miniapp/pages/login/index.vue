<template>
  <view class="login-page">
    <view class="welcome">
      <view class="brand"><text class="brand-mark">智</text><text>小智外卖</text></view>
      <view class="eyebrow">校园里的好味道</view>
      <view class="headline">今天的好心情，<br />从好好吃饭开始。</view>
      <view class="intro">发现校园店铺，让 AI 帮你选一餐。</view>
      <view class="scene"
        ><image src="/static/bg.png" mode="aspectFill" /><view class="scene-label"
          ><text>一日三餐 · 都有期待</text
          ><text class="scene-sub">选一家喜欢的店，吃一顿喜欢的饭。</text></view
        ></view
      >
    </view>
    <view class="shade"></view>
    <view class="login-sheet">
      <view class="handle"></view>
      <view class="sheet-brand"
        ><text class="small-mark">智</text
        ><view
          ><view class="sheet-name">小智外卖</view
          ><view class="sheet-caption">校园多商户智能点餐平台</view></view
        ></view
      >
      <view class="title">登录，开启你的校园食光</view>
      <view class="hint">使用微信身份快捷登录，即可点餐、查看订单和使用 AI 选餐助手。</view>
      <view class="account-note"
        ><text class="note-symbol">✓</text
        ><view
          ><view class="note-title">首次登录自动创建账户</view
          ><view class="note-detail">头像和昵称可在个人中心自愿完善</view></view
        ></view
      >
      <view v-if="error" class="error" role="alert">{{ error }}</view>
      <button class="login-button" :disabled="busy" :loading="busy" @tap="login">
        {{ busy ? '正在登录…' : '微信快捷登录' }}
      </button>
      <view class="privacy" @tap="openPrivacy">查看隐私保护指引 <text>›</text></view>
    </view>
  </view>
</template>
<script>
import { openPrivacyContract } from '../../utils/privacy'
import { loadProfile } from '../../utils/profile'
import { request } from '../../utils/request'
export default {
  data() {
    return { busy: false, error: '' }
  },
  async onShow() {
    if (this.busy || !this.$store.state.token) return
    this.busy = true
    try {
      await loadProfile()
      uni.switchTab({ url: '/pages/shops/index' })
    } catch (e) {
      this.error = e.msg || '登录状态检查失败，请重试'
    } finally {
      this.busy = false
    }
  },
  methods: {
    openPrivacy: openPrivacyContract,
    async login() {
      if (this.busy) return
      this.busy = true
      this.error = ''
      try {
        const code = await new Promise((resolve, reject) =>
          uni.login({
            provider: 'weixin',
            timeout: 10000,
            success: (r) => (r.code ? resolve(r.code) : reject({ msg: '微信登录失败，请重试' })),
            fail: () => reject({ msg: '微信登录失败，请重试' }),
          }),
        )
        const r = await request({ url: '/user/user/login', method: 'POST', params: { code } })
        if (!r.data || !r.data.token || !r.data.id) throw { msg: '登录信息不完整，请重试' }
        this.$store.commit('resetSession')
        this.$store.commit('setUserId', r.data.id)
        this.$store.commit('setToken', r.data.token)
        await loadProfile()
        uni.switchTab({ url: '/pages/shops/index' })
      } catch (e) {
        this.$store.commit('resetSession')
        this.error = e.msg || '登录失败，请稍后重试'
      } finally {
        this.busy = false
      }
    },
  },
}
</script>
<style scoped>
.login-page {
  min-height: 100vh;
  box-sizing: border-box;
  background: #e9eee2;
  color: #244331;
  position: relative;
  display: flex;
  flex-direction: column;
  padding-top: 48rpx;
  overflow: hidden;
}
.welcome {
  padding: 0 40rpx 50rpx;
}
.brand {
  display: flex;
  align-items: center;
  gap: 16rpx;
  font-size: 30rpx;
  font-weight: 700;
}
.brand-mark,
.small-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  background: #284c38;
  color: #f4d779;
  border-radius: 20rpx;
  width: 64rpx;
  height: 64rpx;
  font-size: 42rpx;
  font-weight: 700;
}
.eyebrow {
  font-size: 22rpx;
  letter-spacing: 5rpx;
  margin-top: 44rpx;
  color: #60745b;
}
.headline {
  font-size: 48rpx;
  line-height: 1.5;
  font-weight: 700;
  margin-top: 16rpx;
}
.intro {
  font-size: 25rpx;
  color: #60745b;
  margin-top: 18rpx;
}
.scene {
  height: 220rpx;
  margin-top: 32rpx;
  border-radius: 24rpx;
  overflow: hidden;
  position: relative;
}
.scene image {
  width: 100%;
  height: 100%;
}
.scene-label {
  position: absolute;
  inset: 0;
  background: linear-gradient(transparent, rgba(20, 35, 23, 0.75));
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  padding: 26rpx;
  color: #fff;
  font-size: 28rpx;
  font-weight: 600;
}
.scene-sub {
  font-size: 21rpx;
  margin-top: 8rpx;
  font-weight: 400;
}
.shade {
  position: absolute;
  inset: 0;
  background: rgba(15, 27, 20, 0.38);
  pointer-events: none;
}
.login-sheet {
  position: relative;
  margin-top: auto;
  background: #fffefb;
  border-radius: 36rpx 36rpx 0 0;
  padding: 18rpx 40rpx 28rpx;
  padding-bottom: calc(28rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -12rpx 60rpx rgba(0, 0, 0, 0.12);
  z-index: 1;
}
.handle {
  width: 64rpx;
  height: 7rpx;
  border-radius: 8rpx;
  background: #dedfd8;
  margin: 0 auto 30rpx;
}
.sheet-brand {
  display: flex;
  align-items: center;
  gap: 18rpx;
}
.small-mark {
  width: 60rpx;
  height: 60rpx;
  font-size: 38rpx;
  border-radius: 18rpx;
}
.sheet-name {
  font-size: 28rpx;
  font-weight: 600;
}
.sheet-caption {
  font-size: 21rpx;
  color: #879082;
  margin-top: 5rpx;
}
.title {
  font-size: 38rpx;
  font-weight: 700;
  line-height: 1.45;
  margin-top: 32rpx;
}
.hint {
  font-size: 25rpx;
  color: #788072;
  line-height: 1.8;
  margin-top: 14rpx;
}
.account-note {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 24rpx 0;
  margin-top: 20rpx;
  border-top: 1rpx solid #e9ebe4;
  border-bottom: 1rpx solid #e9ebe4;
}
.note-symbol {
  color: #278453;
  background: #edf4e8;
  border-radius: 50%;
  width: 46rpx;
  height: 46rpx;
  line-height: 46rpx;
  text-align: center;
}
.note-title {
  font-size: 26rpx;
  color: #3b493a;
}
.note-detail {
  font-size: 22rpx;
  color: #889080;
  margin-top: 7rpx;
}
.login-button {
  background: #244b38;
  color: #fff;
  font-size: 30rpx;
  font-weight: 600;
  border-radius: 16rpx;
  margin-top: 30rpx;
  min-height: 92rpx;
  line-height: 92rpx;
}
.login-button::after {
  border: 0;
}
.login-button[disabled] {
  background: #819787;
  color: #fff;
}
.privacy {
  text-align: center;
  font-size: 23rpx;
  color: #687861;
  padding: 24rpx 0 6rpx;
}
.privacy text {
  margin-left: 8rpx;
}
.error {
  color: #a7452e;
  background: #fff0e9;
  padding: 18rpx 22rpx;
  border-radius: 12rpx;
  margin-top: 22rpx;
  font-size: 24rpx;
  line-height: 1.6;
}
</style>
