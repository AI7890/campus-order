package com.xiaozhi.task;

import com.xiaozhi.entity.Orders;
import com.xiaozhi.mapper.OrdersMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class OrderTask {

    @Autowired
    private com.xiaozhi.multishop.ShopRegistry shops;

    @Autowired
    private OrdersMapper ordersMapper;

    @Scheduled(cron = "0 * * * * ?")
    public void processTimeoutOrder() {
        for (Long shopId : shops.ids()) {
            com.xiaozhi.context.ShopContext.setCurrentId(shopId);
            try {
                processTimeoutShop();
            } finally {
                com.xiaozhi.context.ShopContext.clear();
            }
        }
    }

    private void processTimeoutShop() {
        // 处理超时订单
        log.info("定时处理超时订单：{}", LocalDateTime.now());
        LocalDateTime orderTime = LocalDateTime.now().plusMinutes(-15);
        List<Orders> orders = ordersMapper.listByStatusAndOrderTime(
            Orders.PENDING_PAYMENT,
            orderTime
        );
        for (Orders order : orders) {
            order.setStatus(Orders.CANCELLED);
            order.setCancelReason("超时未支付");
            order.setCancelTime(LocalDateTime.now());
            ordersMapper.update(order);
        }
    }

    // 处理处于派送中的订单,每天凌晨1点更新状态为已完成
    @Scheduled(cron = "0 0 1 * * ?") // 每天凌晨1点执行
    public void processDeliveryOrder() {
        for (Long shopId : shops.ids()) {
            com.xiaozhi.context.ShopContext.setCurrentId(shopId);
            try {
                processDeliveryShop();
            } finally {
                com.xiaozhi.context.ShopContext.clear();
            }
        }
    }

    private void processDeliveryShop() {
        log.info("定时处理处于派送中的订单：{}", LocalDateTime.now());
        LocalDateTime orderTime = LocalDateTime.now().plusHours(-1);
        List<Orders> orders = ordersMapper.listByStatusAndOrderTime(
            Orders.DELIVERY_IN_PROGRESS,
            orderTime
        );
        for (Orders order : orders) {
            order.setStatus(Orders.COMPLETED);
            ordersMapper.update(order);
        }
    }
}
