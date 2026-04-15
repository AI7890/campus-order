<!--选择多规格弹层-->
<template>
  <!-- 餐品详情 -->
  <view class="dish_detail_pop" v-if="dishDetailes.type == 1">
    <image mode="aspectFill" class="div_big_image" :src="dishDetailes.image"></image>
    <view class="title">{{ dishDetailes.name }}</view>
    <view class="desc">{{ dishDetailes.description }}</view>
    <view class="but_item">
      <view class="price">
        <text class="ico">￥</text>
        {{ dishDetailes.price.toFixed(2) }}
      </view>
      <view class="active" v-if="dishDetailes.flavors.length === 0 && dishDetailes.dishNumber > 0">
        <image
          src="../../../static/btn_red.png"
          @click="redDishAction(dishDetailes, '普通')"
          class="dish_red"
          mode=""
        ></image>
        <text class="dish_number">{{ dishDetailes.dishNumber }}</text>
        <image
          src="../../../static/btn_add.png"
          class="dish_add"
          @click="addDishAction(dishDetailes, '普通')"
          mode=""
        ></image>
      </view>

      <view class="active" v-if="dishDetailes.flavors.length > 0"
        ><view class="dish_card_add" @click="moreNormDataesHandle(dishDetailes)"
          >选择规格</view
        ></view
      >
      <view
        class="active"
        v-if="dishDetailes.dishNumber === 0 && dishDetailes.flavors.length === 0"
      >
        <view class="dish_card_add" @click="addDishAction(dishDetailes, '普通')">加入购物车</view>
      </view>
    </view>
    <view class="close" @click="dishClose"
      ><image class="close_img" src="../../../static/but_close.png" mode=""></image
    ></view>
  </view>
  <!-- end -->
  <!-- 套餐详情 -->
  <view class="dish_detail_pop meal_detail_pop" v-else>
    <view class="meal_title">{{ dishDetailes.name }}</view>
    <view v-if="dishDetailes.description" class="meal_description">{{
      dishDetailes.description
    }}</view>
    <view class="meal_heading">套餐包含</view>
    <scroll-view
      class="meal_items"
      scroll-y="true"
      :style="{ height: Math.min(Math.max(dishMealData.length, 1), 3) * 164 + 'rpx' }"
    >
      <view class="meal_item" v-for="(item, index) in dishMealData" :key="item.id || index">
        <image class="meal_image" :src="item.image" mode="aspectFit"></image>
        <view class="meal_info">
          <view class="meal_name">{{ item.name }}</view>
          <view v-if="item.description" class="meal_description">{{ item.description }}</view>
        </view>
        <text class="meal_copies">× {{ item.copies }}</text>
      </view>
      <view v-if="!dishMealData.length" class="meal_description">暂无套餐明细</view>
    </scroll-view>
    <view class="meal_heading">套餐总价 · 每套</view>
    <view class="but_item">
      <view class="price">
        <text class="ico">￥</text>
        {{ dishDetailes.price }}
      </view>
      <view class="active" v-if="dishDetailes.dishNumber && dishDetailes.dishNumber > 0">
        <image
          src="../../../static/btn_red.png"
          @click="redDishAction(dishDetailes, '普通')"
          class="dish_red"
          mode=""
        ></image>
        <text class="dish_number">{{ dishDetailes.dishNumber }}</text>
        <image
          src="../../../static/btn_add.png"
          class="dish_add"
          @click="addDishAction(dishDetailes, '普通')"
          mode=""
        ></image>
      </view>
      <view class="active" v-else-if="dishDetailes.dishNumber == 0"
        ><view class="dish_card_add" @click="addDishAction(dishDetailes, '普通')"
          >加入购物车</view
        ></view
      >
    </view>
    <view class="close" @click="dishClose"
      ><image class="close_img" src="../../../static/but_close.png" mode=""></image
    ></view>
  </view>
  <!-- end -->
</template>
<script>
export default {
  // 获取父级传的数据
  props: {
    dishDetailes: {
      type: Object,
      default: () => ({}),
    },
    openDetailPop: {
      type: Boolean,
      default: false,
    },
    dishMealData: {
      type: Array,
      default: () => [],
    },
  },
  methods: {
    // 加入购物车
    addDishAction(obj, item) {
      console.log(obj, item)
      this.$emit('addDishAction', { obj: obj, item: item })
    },
    redDishAction(obj, item) {
      this.$emit('redDishAction', { obj: obj, item: item })
    },
    // 选择规格
    moreNormDataesHandle(obj) {
      this.$emit('moreNormDataesHandle', obj)
    },
    // 关闭菜单详情
    dishClose() {
      this.$emit('dishClose')
    },
  },
}
</script>
<style lang="scss" scoped>
.dish_detail_pop {
  width: calc(100vw - 160rpx);
  box-sizing: border-box;
  position: relative;
  top: 50%;
  left: 50%;
  padding: 40rpx;
  transform: translateX(-50%) translateY(-50%);
  background: #fff;
  border-radius: 20rpx;
  .div_big_image {
    width: 100%;
    height: 320rpx;
    border-radius: 10rpx;
  }
  .title {
    font-size: 40rpx;
    line-height: 80rpx;
    text-align: center;
    font-weight: bold;
  }
  .dish_items {
    height: 60vh;
  }
  .but_item {
    display: flex;
    position: relative;
    flex: 1;
    .price {
      text-align: left;
      color: #e94e3c;
      line-height: 88rpx;
      box-sizing: border-box;
      font-size: 48rpx;
      font-weight: bold;
      .ico {
        font-size: 28rpx;
      }
    }
    .active {
      position: absolute;
      right: 0rpx;
      bottom: 20rpx;
      display: flex;
      .dish_add,
      .dish_red {
        display: block;
        width: 72rpx;
        height: 72rpx;
      }
      .dish_number {
        padding: 0 10rpx;
        line-height: 72rpx;
        font-size: 30rpx;
        font-family: PingFangSC, PingFangSC-Medium;
        font-weight: 500;
      }
      .dish_card_add {
        width: 200rpx;
        line-height: 60rpx;
        text-align: center;
        font-weight: 500;
        font-size: 28rpx;
        opacity: 1;
        background: #ffc200;
        border-radius: 30rpx;
      }
    }
  }
}
.close {
  position: absolute;
  bottom: -180rpx;
  left: 50%;
  transform: translateX(-50%);
  .close_img {
    width: 88rpx;
    height: 88rpx;
  }
}
</style>
<style lang="scss" scoped>
.meal_detail_pop {
  width: calc(100vw - 80rpx);
  padding: 32rpx;
}
.meal_title {
  font-size: 36rpx;
  font-weight: 700;
  color: #263725;
  line-height: 1.5;
}
.meal_description {
  font-size: 24rpx;
  color: #81877c;
  line-height: 1.5;
  margin-top: 8rpx;
}
.meal_heading {
  font-size: 24rpx;
  color: #6c7467;
  margin: 24rpx 0 12rpx;
}
.meal_items {
  max-height: 40vh;
}
.meal_item {
  min-height: 164rpx;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  padding: 16rpx 0;
  border-bottom: 1rpx solid #f0f1ed;
}
.meal_image {
  width: 112rpx;
  height: 112rpx;
  flex-shrink: 0;
  border-radius: 12rpx;
  background: #f7f8f4;
}
.meal_info {
  flex: 1;
  min-width: 0;
  padding: 0 16rpx;
}
.meal_name {
  font-size: 28rpx;
  font-weight: 600;
}
.meal_copies {
  font-size: 26rpx;
  color: #344c33;
  flex-shrink: 0;
}
.meal_detail_pop .close {
  bottom: -112rpx;
}
</style>
<style scoped>
.meal_info .meal_description {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
</style>
