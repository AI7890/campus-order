<template>
  <view>
    <view v-if="shopStatus === 1 && !openOrderCartList" class="ai-entry" @tap="openAssistant">✦ AI 帮我选餐</view>
    <!-- 导航 -->
    <navBar></navBar>
    <!-- end -->
    <view
      class="home_content"
      :style="{ paddingTop: ht + 'px' }"
      @touchmove.stop.prevent="disabledScroll"
    >
      <!-- 店铺基本信息 -->
      <view class="restaurant_info_box">
        <view class="restaurant_info">
          <!-- 上部 -->
          <view class="info_top">
            <view class="info_top_left">
              <image
                v-if="shopInfo().image"
                :src="shopInfo().image"
                style="width: 100rpx; height: 100rpx; border-radius: 18rpx"
                mode="aspectFill"
              /><view v-else class="xiaozhi-logo">智</view>
            </view>
            <view class="info_top_right">
              <view class="right_title">
                <text>{{ shopInfo().shopName }}</text>
                <view class="businessStatus" v-if="shopStatus === 1">营业中</view>
                <view class="businessStatus close" v-else>休息中</view>
              </view>
              <view class="right_details">
                <!-- 中 -->
                <view class="details_flex">
                  <image class="top_icon" src="../../static/money.png"></image>
                  <text class="icon_text">配送费{{ deliveryFee() }}元</text>
                </view>
              </view>
            </view>
          </view>
          <!-- 下部---信息简介 -->
          <view class="info_bottom">
            <view>
              <view class="word">{{ shopInfo().description || '欢迎进店选购' }}</view>
              <view class="address" @tap="openShopLocation">
                <icon></icon>
                {{ shopInfo().shopAddress || '校园餐厅' }}
              </view>
              <view class="live-distance" @tap="enableDistance">{{
                distanceBusy ? '正在更新骑行距离…' : distanceLabel
              }}</view>
            </view>
            <view class="shop-contact-actions">
              <button class="map-button" @tap="openShopLocation" aria-label="查看地图">
                <view class="map-pin"></view>
              </button>
              <view class="phone" @click="handlePhone('bottom')">
                <icon class="phoneIcon"></icon>
              </view>
            </view>
          </view>
        </view>
      </view>
      <!-- end -->
      <!-- 菜单列表 -->
      <view class="restaurant_menu_list" v-if="shopStatus === 1">
        <view class="type_list">
          <scroll-view
            scroll-y
            scroll-with-animation
            class="u-tab-view menu-scroll-view"
            :scroll-top="scrollTop"
            :scroll-into-view="itemId"
          >
            <view
              class="type_item"
              id="target"
              :class="[typeIndex == index ? 'active' : '']"
              v-for="(item, index) in typeListData"
              :key="index"
              @tap.stop="swichMenu(item, index)"
            >
              <view class="item" :class="item.name.length > 5 ? 'allLine' : ''">{{
                item.name
              }}</view>
            </view>
            <view class="seize_seat"></view>
          </scroll-view>
        </view>
        <scroll-view
          class="vegetable_order_list"
          scroll-y="true"
          scroll-top="0rpx"
          v-if="dishListItems && dishListItems.length > 0"
        >
          <view class="type_item" v-for="(item, index) in dishListItems" :key="index">
            <!-- 点击查看详情 -->
            <view class="dish_img" @click="openDetailHandle(item)">
              <view v-if="item.imageFailed" class="image-failed" @tap.stop="retryDishImage(item)"
                >图片加载失败<text>查看原因 / 重试</text></view
              >
              <image
                v-else
                mode="aspectFill"
                :src="item.image"
                class="dish_img_url"
                @error="dishImageFailed(item, $event)"
              ></image>
            </view>
            <view class="dish_info">
              <view class="dish_name" @click="openDetailHandle(item)">{{ item.name }}</view>
              <view class="dish_label" @click="openDetailHandle(item)">{{
                item.description || item.name
              }}</view>
              <view class="dish_label" @click="openDetailHandle(item)">月销量0</view>
              <view class="dish_price">
                <text class="ico">￥</text>
                {{ item.price.toFixed(2) }}
              </view>
              <view class="dish_active" v-if="!item.flavors || item.flavors.length === 0">
                <!-- 减菜 -->
                <image
                  v-if="item.dishNumber >= 1"
                  src="../../static/btn_red.png"
                  @click="redDishAction(item, '普通')"
                  class="dish_red"
                ></image>
                <text v-if="item.dishNumber > 0" class="dish_number">{{ item.dishNumber }}</text>
                <!-- 加菜 -->
                <image
                  src="../../static/btn_add.png"
                  class="dish_add"
                  @click="addDishAction(item, '普通')"
                ></image>
              </view>
              <view class="dish_active_btn" v-else>
                <view class="check_but" @click="moreNormDataesHandle(item)">选择规格</view>
              </view>
            </view>
          </view>
          <view class="seize_seat"></view>
        </scroll-view>
        <view class="no_dish" v-else>
          <view v-if="typeListData.length > 0">该分类下暂无菜品</view>
        </view>
      </view>
      <view class="restaurant_close" v-if="shopStatus === 0">店铺已打烊</view>
      <!-- end -->
      <view class="mask-box"></view>
      <!-- 底部去结算 -->
      <!-- 购物车里没有订单的状态 -->
      <view class="footer_order_buttom" v-if="orderListData().length === 0 || shopStatus !== 1">
        <view class="order_number">
          <image src="../../static/btn_waiter_nor.png" class="order_number_icon" mode=""></image>
        </view>
        <view class="order_price">
          <text class="ico">￥</text>
          0
        </view>
        <view class="ord<strong></strong>er_but">去结算</view>
      </view>
      <!-- end -->
      <!-- 购物车里有订单结算 -->
      <view class="footer_order_buttom order_form" v-else>
        <view class="orderCar" @click="() => (openOrderCartList = !openOrderCartList)">
          <view class="order_number">
            <image src="../../static/btn_waiter_sel.png" class="order_number_icon" mode=""></image>
            <view class="order_dish_num">{{ orderDishNumber }}</view>
          </view>
          <view class="order_price">
            <text class="ico">￥</text>
            {{ orderDishPrice.toFixed(2) }}
          </view>
        </view>
        <view class="order_but" @click="goOrder()">去结算</view>
      </view>
      <!-- end -->
      <!-- 选择多规格弹层 - start -->
      <view class="pop_mask" v-show="openMoreNormPop">
        <popMask
          :moreNormDishdata="moreNormDishdata"
          :moreNormdata="moreNormdata"
          :flavorDataes="flavorDataes"
          @checkMoreNormPop="checkMoreNormPop"
          @addShop="addShop"
          @closeMoreNorm="closeMoreNorm"
        ></popMask>
      </view>
      <!-- 选择多规格 - end -->
      <!-- 菜品详情弹层 - start -->
      <!-- openDetailHandle 这个函数触发的菜品详情 -->
      <view class="pop_mask" v-show="openDetailPop" style="z-index: 9999">
        <dishDetail
          :dishDetailes="dishDetailes"
          :openDetailPop="openDetailPop"
          :dishMealData="dishMealData"
          @redDishAction="redDishAction"
          @addDishAction="addDishAction"
          @moreNormDataesHandle="moreNormDataesHandle"
          @dishClose="dishClose"
        ></dishDetail>
      </view>
      <!-- 菜品详情 - end -->
      <!-- 购物车弹框 - start -->
      <view
        class="pop_mask"
        v-show="openOrderCartList"
        @click="openOrderCartList = !openOrderCartList"
      >
        <popCart
          :openOrderCartList="openOrderCartList"
          :orderAndUserInfo="orderAndUserInfo"
          @clearCardOrder="clearCardOrder"
          @addDishAction="addDishAction"
          @redDishAction="redDishAction"
        ></popCart>
      </view>
      <!-- 购物车弹框 - end -->
      <view class="pop_mask" v-show="loaddingSt">
        <view class="lodding">
          <image class="lodding_ico" src="../../static/lodding.gif" mode=""></image>
        </view>
      </view>
      <!-- 电话弹层 -->
      <phone ref="phone" :phoneData="phoneData" @closePopup="closePopup"></phone>
      <!-- end -->
      <!-- 店面打烊弹层 -->
      <view class="colseShop" v-if="shopStatus === 0">
        <view class="shop">本店已打烊</view>
      </view>
      <!-- end -->
    </view>
  </view>
</template>
<script src="./index.js"></script>
<style src="./style.scss" lang="scss" scoped></style>
<style scoped>
/* 打烊仅拦截底部结算区，不能遮挡导航和店铺信息。 */
.colseShop {
  top: auto;
  height: 200rpx;
}

.location-entry {
  flex-shrink: 0;
  padding: 14rpx 24rpx;
  color: #344c33;
  font-size: 24rpx;
  background: #edf3e7;
  width: 100%;
  box-sizing: border-box;
  text-align: center;
  margin-top: 12rpx;
}
.xiaozhi-logo {
  width: 100rpx;
  height: 100rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 28rpx;
  background: #344c33;
  color: #ffcf4a;
  font-size: 62rpx;
  font-weight: 700;
}
.ai-entry {
  position: fixed;
  right: 24rpx;
  bottom: 190rpx;
  z-index: 90;
  background: #344c33;
  color: white;
  border-radius: 40rpx;
  padding: 24rpx 32rpx;
  font-size: 27rpx;
  box-shadow: 0 8rpx 24rpx #0002;
}
/* #ifdef MP-WEIXIN || APP-PLUS */
::v-deep ::-webkit-scrollbar {
  display: none !important;
  width: 0 !important;
  height: 0 !important;
  -webkit-appearance: none;
  background: transparent;
  color: transparent;
}

/* #endif */
</style>

<style scoped>
.shop-contact-actions {
  display: flex;
  align-items: center;
  flex-shrink: 0;
}
.map-button {
  width: 64rpx;
  height: 64rpx;
  padding: 0;
  margin: 0 8rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: transparent;
}
.map-button::after {
  border: 0;
}
.map-pin {
  width: 24rpx;
  height: 30rpx;
  border: 4rpx solid #666;
  border-radius: 50% 50% 50% 0;
  transform: rotate(-45deg);
  position: relative;
}
.map-pin::after {
  content: '';
  position: absolute;
  left: 6rpx;
  top: 7rpx;
  width: 8rpx;
  height: 8rpx;
  border: 3rpx solid #666;
  border-radius: 50%;
}
.live-distance {
  font-size: 22rpx;
  color: #344c33;
  line-height: 1.5;
  margin-top: 10rpx;
}
.info_bottom > view:first-child {
  flex: 1;
  min-width: 0;
}
</style>

<style scoped>
.image-failed {
  width: 172rpx;
  height: 172rpx;
  background: #f1f3ed;
  border-radius: 8rpx;
  color: #7a8371;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  font-size: 22rpx;
}
.image-failed text {
  margin-top: 12rpx;
  color: #344c33;
}
</style>

<style scoped>
/* Campus identity: touch-first visual redesign */
.home_content {
  background: #edf2e7;
}
.home_content .restaurant_info_box .restaurant_info {
  border-radius: 24rpx;
  background: #fffdf7;
  box-shadow: 0 8rpx 24rpx rgba(25, 55, 35, 0.09);
}
.home_content .restaurant_info .right_title {
  color: #244b38;
}
.home_content .restaurant_menu_list {
  background: #fff;
  border-radius: 24rpx 24rpx 0 0;
  overflow: hidden;
}
.home_content .restaurant_menu_list .type_list {
  background: #edf2e7;
}
.home_content .restaurant_menu_list .type_list .active {
  background: #fff;
  color: #244b38;
  font-weight: 700;
  border-left: 6rpx solid #244b38;
  box-sizing: border-box;
}
.home_content .vegetable_order_list > .type_item {
  border-bottom: 1rpx solid #edf0e7;
  padding-bottom: 24rpx;
  margin-bottom: 20rpx;
}
.home_content .dish_img_url {
  border-radius: 18rpx;
}
.home_content .dish_info .dish_name {
  color: #244b38;
}
.home_content .dish_info .dish_price {
  color: #b05c31;
}
.ai-entry {
  background: #244b38;
  border: 2rpx solid #dceda5;
  box-shadow: 0 8rpx 24rpx rgba(24, 52, 30, 0.2);
}
</style>
