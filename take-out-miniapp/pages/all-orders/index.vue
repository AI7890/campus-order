<template>
  <view class="page"
    ><view class="intro">所有店铺的订单 · 按下单时间排列</view
    ><view v-for="order in records" :key="order.id" class="card"
      ><view class="top"
        ><text class="name">{{ order.shopName }}</text
        ><text class="status">{{ statuses[order.status] || '处理中' }}</text></view
      ><view class="muted">{{ order.orderTime }}</view
      ><view class="muted">订单号 {{ order.number }}</view
      ><view v-for="(item, i) in order.items" :key="i" class="item"
        ><view
          >{{ item.name }}<text class="flavor"> {{ item.dishFlavor || '' }}</text></view
        ><text>×{{ item.number }}</text></view
      ><view class="total">实付 / 应付 ¥{{ Number(order.amount || 0).toFixed(2) }}</view></view
    ><view v-if="error" class="message">{{ error }}<button @tap="load(false)">重试</button></view
    ><view v-else-if="loading" class="message">正在加载…</view
    ><view v-else-if="!records.length" class="message">还没有订单，去首页选一家店吧</view
    ><button v-else-if="records.length < total" class="more" @tap="load(false)">加载更多</button
    ><view v-else class="message">已显示全部订单</view></view
  >
</template>
<script>
import { request } from '../../utils/request'
export default {
  data() {
    return {
      records: [],
      total: 0,
      page: 1,
      loading: false,
      error: '',
      statuses: { 1: '待付款', 2: '待接单', 3: '待配送', 4: '派送中', 5: '已完成', 6: '已取消' },
    }
  },
  onShow() {
    this.load(true)
  },
  onPullDownRefresh() {
    this.load(true).finally(() => uni.stopPullDownRefresh())
  },
  onReachBottom() {
    if (this.records.length < this.total) this.load(false)
  },
  methods: {
    async load(reset) {
      if (this.loading) return
      this.loading = true
      this.error = ''
      const page = reset ? 1 : this.page
      try {
        const r = await request({ url: '/user/all-orders', params: { page } })
        this.records = reset ? r.data.records : this.records.concat(r.data.records)
        this.total = r.data.total
        this.page = page + 1
      } catch (e) {
        this.error = e.msg || '订单加载失败'
      } finally {
        this.loading = false
      }
    },
  },
}
</script>
<style scoped>
.page {
  padding: 28rpx;
  background: #f5f6f1;
  min-height: 100vh;
  box-sizing: border-box;
}
.intro,
.muted {
  font-size: 23rpx;
  color: #87907f;
  line-height: 1.8;
}
.intro {
  margin-bottom: 24rpx;
}
.card {
  background: white;
  padding: 28rpx;
  border-radius: 20rpx;
  margin-bottom: 22rpx;
}
.top {
  display: flex;
  justify-content: space-between;
  gap: 20rpx;
  margin-bottom: 16rpx;
}
.name {
  font-size: 30rpx;
  font-weight: bold;
  color: #344c33;
}
.status {
  font-size: 25rpx;
  white-space: nowrap;
  color: #8b6f31;
}
.item {
  display: flex;
  justify-content: space-between;
  gap: 20rpx;
  font-size: 26rpx;
  padding-top: 18rpx;
  color: #454e3f;
}
.flavor {
  font-size: 22rpx;
  color: #8a9185;
}
.total {
  text-align: right;
  border-top: 1rpx solid #edf0e8;
  margin-top: 24rpx;
  padding-top: 20rpx;
  font-size: 28rpx;
  color: #344c33;
}
.message {
  text-align: center;
  padding: 40rpx;
  font-size: 25rpx;
  color: #87907f;
}
.more {
  font-size: 26rpx;
  color: #344c33;
  background: white;
}
</style>
