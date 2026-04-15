<template>
  <view class="settings">
    <view class="account" @tap="editProfile"
      ><image v-if="profile.avatar" class="avatar" :src="profile.avatar" mode="aspectFill" /><view
        v-else
        class="avatar"
        >我</view
      ><view
        ><view class="heading">{{ profile.name || '我的账户' }}</view
        ><view class="sub">微信身份已登录 · 编辑资料 ›</view></view
      ></view
    >
    <view class="section-title">账户服务</view
    ><view class="group"
      ><view class="row" @tap="go('/pages/all-orders/index')"
        >全部订单 <text>所有店铺 ›</text></view
      ></view
    >
    <view class="group"
      ><view class="row" @tap="go('/pages/address/address?form=my')">收货地址 <text>›</text></view
      ><view class="row" @tap="browseShops">浏览全部店铺 <text>›</text></view></view
    >
    <view class="section-title">店铺服务</view
    ><view class="shop-context"
      ><text>{{ currentShop ? currentShop.name : '尚未选择店铺' }}</text
      ><text class="change" @tap="chooseShop">切换店铺 ›</text></view
    >
    <view class="group"
      ><view class="row" @tap="orders">本店订单 <text>›</text></view
      ><view class="row" @tap="clearChat">清除本店 AI 聊天记录 <text>›</text></view></view
    >
    <view class="section-title">通用设置</view
    ><view class="group"
      ><view class="row" @tap="permissions">定位与授权 <text>›</text></view
      ><view class="row" @tap="about">关于小智外卖 <text>›</text></view></view
    >
    <view v-if="editing" class="picker-mask"
      ><view class="picker-panel"
        ><view class="picker-title">编辑个人资料</view
        ><button
          class="avatar-choice"
          open-type="chooseAvatar"
          @chooseavatar="chooseAvatar"
          :disabled="saving"
        >
          <image
            v-if="draftAvatar || profile.avatar"
            class="avatar"
            :src="draftAvatar || profile.avatar"
            mode="aspectFill"
          /><text v-else>选择头像</text></button
        ><view class="sub">点击选择头像，昵称和头像仅用于账户展示</view
        ><input
          class="nickname"
          type="nickname"
          maxlength="32"
          v-model="draftName"
          @blur="draftName = $event.detail.value"
          placeholder="请输入昵称"
        /><view class="sub" v-if="profileError">{{ profileError }}</view
        ><button :disabled="saving" @tap="save">{{ saving ? '保存中…' : '保存资料' }}</button
        ><button :disabled="saving" @tap="editing = false">取消</button></view
      ></view
    >
    <button class="logout" @tap="signOut">退出登录</button>
    <view v-if="shopPicker" class="picker-mask" @tap="shopPicker = false"
      ><view class="picker-panel" @tap.stop
        ><view class="picker-title">选择店铺<text @tap="shopPicker = false">关闭</text></view
        ><scroll-view scroll-y class="picker-list"
          ><view v-for="shop in shopOptions" :key="shop.id" class="row" @tap="selectShop(shop)"
            ><view
              >{{ shop.name
              }}<view class="sub">{{ shop.status === 1 ? '营业中' : '休息中' }}</view></view
            ><text>{{
              currentShop && String(currentShop.id) === String(shop.id) ? '当前店铺' : '选择'
            }}</text></view
          ><view v-if="!shopOptions.length" class="sub">暂无可选店铺</view></scroll-view
        ></view
      ></view
    >
  </view>
</template>
<script>
import { request } from '../../utils/request'
import { loadProfile, saveProfile } from '../../utils/profile'
import { logout } from '../../utils/auth'
export default {
  data() {
    return {
      shopPicker: false,
      shopOptions: [],
      shopLoading: false,
      editing: false,
      saving: false,
      draftName: '',
      draftAvatar: '',
      profileError: '',
    }
  },
  onShow() {
    if (this.$store.state.token)
      loadProfile().catch((e) => uni.showToast({ title: e.msg || '资料加载失败', icon: 'none' }))
  },
  computed: {
    profile() {
      return this.$store.state.baseUserInfo || {}
    },
    currentShop() {
      return this.$store.state.selectedShop
    },
  },
  methods: {
    editProfile() {
      this.draftName = this.profile.name || ''
      this.draftAvatar = ''
      this.profileError = ''
      this.editing = true
    },
    chooseAvatar(e) {
      this.draftAvatar = e.detail.avatarUrl
    },
    async save() {
      if (this.saving) return
      const name = this.draftName.trim()
      if (!name) {
        this.profileError = '请填写昵称'
        return
      }
      this.saving = true
      this.profileError = ''
      try {
        await saveProfile(name, this.draftAvatar)
        await loadProfile()
        this.editing = false
        uni.showToast({ title: '资料已保存' })
      } catch (e) {
        this.profileError = e.msg || '保存失败，请重试'
      } finally {
        this.saving = false
      }
    },
    go(url) {
      uni.navigateTo({ url })
    },
    browseShops() {
      uni.switchTab({ url: '/pages/shops/index' })
    },
    async chooseShop() {
      if (this.shopLoading) return
      this.shopLoading = true
      try {
        const r = await request({ url: '/user/shops' })
        this.shopOptions = r.data || []
        this.shopPicker = true
      } catch (e) {
        uni.showToast({ title: e.msg || '店铺加载失败', icon: 'none' })
      } finally {
        this.shopLoading = false
      }
    },
    selectShop(shop) {
      if (!this.currentShop || String(this.currentShop.id) !== String(shop.id))
        this.$store.commit('selectShop', shop)
      this.shopPicker = false
      uni.showToast({ title: '已切换店铺', icon: 'none' })
    },
    requireShop() {
      if (this.currentShop) return true
      uni.showModal({
        title: '请先选择店铺',
        content: '订单和 AI 聊天记录按店铺分别管理。',
        confirmText: '选择店铺',
        success: (r) => {
          if (r.confirm) this.chooseShop()
        },
      })
      return false
    },
    orders() {
      if (this.requireShop()) this.go('/pages/historyOrder/historyOrder')
    },
    permissions() {
      uni.openSetting({})
    },
    about() {
      uni.showModal({
        title: '小智外卖',
        content: '校园多店铺点餐。选一家店，浏览菜单、使用 AI 选餐，或查询到店步行距离。',
        showCancel: false,
      })
    },
    clearChat() {
      if (!this.requireShop()) return
      const shop = this.currentShop
      uni.showModal({
        title: '清除聊天记录',
        content: '删除“' + shop.name + '”在本机的 AI 聊天记录，其他店铺不受影响。此操作无法恢复。',
        confirmText: '清除记录',
        success: (r) => {
          if (!r.confirm) return
          try {
            uni.removeStorageSync(
              'xiaozhi-assistant-v2:' + this.$store.state.userId + ':' + shop.id,
            )
            uni.showToast({ title: '已清除' })
          } catch (_) {
            uni.showToast({ title: '清除失败，请重试', icon: 'none' })
          }
        },
      })
    },
    signOut() {
      uni.showModal({
        title: '退出登录',
        content: '退出后需要重新登录才能继续点餐。',
        success: async (r) => {
          if (!r.confirm) return
          try {
            await request({ url: '/user/user/logout', method: 'POST' })
            logout()
          } catch (e) {
            uni.showToast({ title: e.msg || '退出失败，请重试', icon: 'none' })
          }
        },
      })
    },
  },
}
</script>
<style scoped>
.nickname {
  background: #f5f6f1;
  padding: 24rpx;
  margin: 24rpx 0;
  border-radius: 12rpx;
}
.avatar-choice {
  background: transparent;
  margin: 20rpx auto;
}
.avatar-choice:after {
  border: 0;
}
.settings {
  padding: 32rpx 28rpx 60rpx;
  background: #f5f6f1;
  min-height: 100vh;
  box-sizing: border-box;
}
.account {
  display: flex;
  align-items: center;
  gap: 24rpx;
  padding: 12rpx 0 32rpx;
}
.avatar {
  width: 90rpx;
  height: 90rpx;
  line-height: 90rpx;
  text-align: center;
  background: #e4ecd9;
  color: #344c33;
  border-radius: 50%;
  font-size: 34rpx;
}
.heading {
  font-size: 36rpx;
  font-weight: 600;
  color: #344c33;
}
.sub {
  color: #7c8477;
  font-size: 24rpx;
  margin-top: 8rpx;
}
.section-title {
  font-size: 23rpx;
  color: #7c8477;
  margin: 20rpx 8rpx 12rpx;
}
.group {
  background: white;
  border-radius: 18rpx;
  padding: 0 24rpx;
  margin-bottom: 24rpx;
}
.row {
  padding: 27rpx 0;
  border-bottom: 1rpx solid #edf0e8;
  display: flex;
  justify-content: space-between;
  font-size: 28rpx;
  color: #30382c;
}
.row:last-child {
  border: 0;
}
.row text {
  color: #99a091;
}
.shop-context {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 14rpx 8rpx 20rpx;
  font-size: 26rpx;
  color: #344c33;
}
.shop-context > text:first-child {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.change {
  font-size: 23rpx;
  margin-left: 20rpx;
}
.logout {
  margin-top: 36rpx;
  color: #a34532;
  background: white;
  font-size: 28rpx;
  border-radius: 18rpx;
}
.logout:after {
  border: 0;
}
.picker-mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.4);
  z-index: 99;
  display: flex;
  align-items: center;
  justify-content: center;
}
.picker-panel {
  width: 86%;
  padding: 30rpx;
  background: white;
  border-radius: 24rpx;
  box-sizing: border-box;
}
.picker-title {
  display: flex;
  justify-content: space-between;
  font-size: 32rpx;
  font-weight: bold;
  color: #344c33;
  margin-bottom: 20rpx;
}
.picker-title text {
  font-size: 25rpx;
  font-weight: normal;
}
.picker-list {
  max-height: 60vh;
}
</style>

<style scoped>
/* Codex frontend-design: campus visual refresh */
.account {
  padding: 28rpx 24rpx 34rpx;
  background: #eaf0e2;
  border-radius: 24rpx;
  margin-bottom: 30rpx;
}
.avatar {
  flex-shrink: 0;
  background: #344c33;
  color: #ffda70;
}
.heading {
  font-size: 34rpx;
}
.group {
  border: 1rpx solid #e4e8df;
  border-radius: 20rpx;
}
.section-title {
  letter-spacing: 2rpx;
  margin-top: 32rpx;
}
.row {
  padding: 30rpx 0;
}
.logout {
  border: 1rpx solid #eadcd4;
  min-height: 88rpx;
}
.picker-panel {
  max-height: 80vh;
  overflow-y: auto;
}
.picker-panel button {
  margin-top: 18rpx;
  border-radius: 16rpx;
}
.sub {
  line-height: 1.6;
}
.nickname {
  min-height: 60rpx;
}
</style>

<style scoped>
/* Campus identity: touch-first visual redesign */
.settings {
  background: #edf2e7;
  padding-top: 32rpx;
}
.account {
  background: #244b38;
  padding: 38rpx 28rpx;
  border-radius: 26rpx;
  margin-bottom: 36rpx;
  box-shadow: 0 14rpx 32rpx rgba(25, 60, 35, 0.12);
}
.account .heading {
  color: #fff;
  font-size: 38rpx;
}
.account .sub {
  color: #d8e5c9;
}
.avatar {
  background: #dceda5;
  color: #244b38;
  border: 4rpx solid rgba(255, 255, 255, 0.3);
  box-sizing: border-box;
}
.group {
  border: 0;
  border-radius: 22rpx;
  padding: 0 28rpx;
}
.section-title {
  font-size: 24rpx;
  color: #4f6547;
  font-weight: 600;
  letter-spacing: 3rpx;
}
.row {
  padding: 32rpx 0;
  font-size: 29rpx;
}
.row text {
  font-size: 25rpx;
}
.logout {
  border: 0;
  color: #a64f39;
  margin-bottom: 24rpx;
}
.picker-panel {
  border-radius: 26rpx;
}
.picker-title {
  font-size: 34rpx;
}
</style>
