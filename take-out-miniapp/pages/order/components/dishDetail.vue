<!--菜品信息-->
<template>
  <view class="box order_list">
    <view class="word_text">
      <text class="word_style">{{ shopInfo.shopName }}</text>
    </view>
    <view class="order-type">
      <view class="type_item" v-for="(obj, index) in orderDataes" :key="index">
        <view class="dish_img">
          <image mode="aspectFill" :src="obj.image" class="dish_img_url"></image>
        </view>
        <view class="dish_info">
          <view class="dish_name"> {{ obj.name }} </view>
          <view class="dish_dishFlavor" v-if="obj.dishFlavor">
            {{ obj.dishFlavor }}
          </view>
          <view class="dish_price"
            >×
            <text v-if="obj.number && obj.number > 0" class="dish_number">{{ obj.number }}</text>
          </view>
          <view class="dish_active"> <text>￥</text> {{ obj.amount.toFixed(2) }} </view>
        </view>
      </view>
      <view class="dish-expand" v-if="orderListDataes.length > 3" @tap="$emit('toggle-display')">
        <text>{{ !showDisplay ? '展开更多' : '点击收起' }}</text>
        <image
          class="dish-expand-arrow"
          :class="{ expanded: showDisplay }"
          src="../../../static/toRight.png"
          mode="aspectFit"
        >
        </image>
      </view>
      <view class="orderList">
        <view class="orderInfo">
          <text class="text">打包费</text><text class="may">￥</text>{{ orderDishNumber }}
        </view>
        <view class="orderInfo">
          <text class="text">配送费</text><text class="may">￥</text>{{ deliveryFee }}
        </view>
        <view class="totalMoney">
          合计<text class="text"><text>￥</text>{{ orderDishPrice.toFixed(2) }}</text>
        </view>
      </view>
    </view>
  </view>
</template>
<script>
import { mapState } from 'vuex'
export default {
  // 获取父级传的数据
  props: {
    // 菜品数据
    orderDataes: {
      type: Array,
      default: () => [],
    },
    // 是否显示更多收起
    showDisplay: {
      type: Boolean,
      default: false,
    },
    // 菜品数据
    orderListDataes: {
      type: Array,
      default: () => [],
    },
    // 打包费
    orderDishNumber: {
      type: Number,
      default: 0,
    },
    // 合计总钱数
    orderDishPrice: {
      type: Number,
      default: 0,
    },
  },
  computed: {
    ...mapState(['deliveryFee', 'shopInfo']),
  },
}
</script>
<style src="./../style.scss" lang="scss" scoped></style>
<style scoped>
.dish-expand {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20rpx 0;
  color: #666;
  font-size: 24rpx;
}
.dish-expand-arrow {
  display: block;
  flex-shrink: 0;
  width: 24rpx;
  height: 24rpx;
  margin-left: 8rpx;
  transform: rotate(90deg);
}
.dish-expand-arrow.expanded {
  transform: rotate(-90deg);
}
</style>
