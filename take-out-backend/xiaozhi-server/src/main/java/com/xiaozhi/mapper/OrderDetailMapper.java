package com.xiaozhi.mapper;

import com.xiaozhi.dto.GoodsSalesDTO;
import com.xiaozhi.entity.OrderDetail;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.MapKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface OrderDetailMapper {
    // 批量插入订单明细
    void insertBatch(List<OrderDetail> orderDetailList);

    // 根据订单id查询订单明细
    @Select(
        "select * from order_detail where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and (${@com.xiaozhi.context.ShopContext@userId()} = 0 or exists (select 1 from orders own_order where own_order.id=order_id and own_order.user_id=${@com.xiaozhi.context.ShopContext@userId()})) and  order_id = #{orderId}"
    )
    List<OrderDetail> getByOrderId(Long orderId);

    // 根据时间范围查询Top10销售商品统计
    @MapKey("name")
    List<GoodsSalesDTO> listTop10ByTime(LocalDateTime startTime, LocalDateTime endTime);
}
