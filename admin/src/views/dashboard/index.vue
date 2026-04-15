<template>
  <div class="dashboard-container home">
    <section class="workspace-intro">
      <div>
        <span>经营工作台</span>
        <h1>今天的生意，一目了然。</h1>
        <p>关注订单进度，安排好每一份校园美味。</p>
      </div>
      <div class="workspace-mark">智<span>校园餐饮 · 商家工作空间</span></div>
    </section>
    <!-- 营业数据 -->
    <Overview :overviewData="overviewData" />
    <!-- end -->
    <!-- 订单管理 -->
    <Orderview :orderviewData="orderviewData" />
    <!-- end -->
    <div class="homeMain">
      <!-- 菜品总览 -->
      <CuisineStatistics :dishesData="dishesData" />
      <!-- end -->
      <!-- 套餐总览 -->
      <SetMealStatistics :setMealData="setMealData" />
      <!-- end -->
    </div>
    <!-- 订单信息 -->
    <OrderList :order-statics="orderStatics" @getOrderListBy3Status="getOrderListBy3Status" />
    <!-- end -->
  </div>
</template>

<script lang="ts">
import { Component, Vue } from 'vue-property-decorator'
import {
  getBusinessData,
  getDataOverView, //营业数据
  getOrderData, //订单管理今日订单
  getOverviewDishes, //菜品总览
  getSetMealStatistics, //套餐总览
} from '@/api/index'
import { getOrderListBy } from '@/api/order'
// 组件
// 营业数据
import Overview from './components/overview.vue'
// 订单管理
import Orderview from './components/orderview.vue'
// 菜品总览
import CuisineStatistics from './components/cuisineStatistics.vue'
// 套餐总览
import SetMealStatistics from './components/setMealStatistics.vue'
// 订单列表
import OrderList from './components/orderList.vue'
@Component({
  name: 'Dashboard',
  components: {
    Overview,
    Orderview,
    CuisineStatistics,
    SetMealStatistics,
    OrderList,
  },
})
export default class extends Vue {
  private todayData = {} as any
  private overviewData = {}
  private orderviewData = {} as any
  private flag = 2
  private tateData = []
  private dishesData = {} as any
  private setMealData = {}
  private orderListData = []
  private counts = 0
  private page: number = 1
  private pageSize: number = 10
  private status = 2
  private orderStatics = {} as any
  created() {
    this.init()
  }
  init() {
    this.$nextTick(() => {
      this.getBusinessData()
      this.getOrderStatisticsData()
      this.getOverStatisticsData()
      this.getSetMealStatisticsData()
    })
  }
  // 获取营业数据
  async getBusinessData() {
    const data = await getBusinessData()
    this.overviewData = data.data.data
  }
  // 获取今日订单
  async getOrderStatisticsData() {
    const data = await getOrderData()
    this.orderviewData = data.data.data
  }
  // 获取菜品总览数据
  async getOverStatisticsData() {
    const data = await getOverviewDishes()
    this.dishesData = data.data.data
  }
  // 获取套餐总览数据
  async getSetMealStatisticsData() {
    const data = await getSetMealStatistics()
    this.setMealData = data.data.data
  }
  //获取待处理，待派送，派送中数量
  getOrderListBy3Status() {
    getOrderListBy({})
      .then((res) => {
        if (res.data.code === 1) {
          this.orderStatics = res.data.data
        } else {
          this.$message.error(res.data.msg)
        }
      })
      .catch((err) => {
        this.$message.error('请求出错了：' + err.message)
      })
  }
}
</script>

<style lang="scss"></style>

<style scoped>
.workspace-intro {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 30px 34px;
  margin-bottom: 24px;
  background: #244b38;
  border-radius: 18px;
  color: white;
}
.workspace-intro > div > span {
  font-size: 13px;
  color: #dceda5;
  letter-spacing: 3px;
}
.workspace-intro h1 {
  font-size: 29px;
  font-weight: 600;
  margin: 12px 0;
}
.workspace-intro p {
  color: #d1dfca;
  margin: 0;
  font-size: 14px;
}
.workspace-mark {
  font-size: 54px;
  font-weight: bold;
  color: #dceda5;
  text-align: right;
}
.workspace-mark span {
  display: block;
  font-size: 12px;
  font-weight: normal;
  color: #d1dfca;
  letter-spacing: 1px;
}
</style>
