package com.xiaozhi.mapper;

import com.github.pagehelper.Page;
import com.xiaozhi.dto.OrdersPageQueryDTO;
import com.xiaozhi.entity.Orders;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface OrdersMapper {
    /**
     * 插入订单数据
     */
    int insert(Orders orders);

    /**
     * 根据订单号查询订单
     */
    @Select(
        "select * from orders where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and (${@com.xiaozhi.context.ShopContext@userId()} = 0 or user_id = ${@com.xiaozhi.context.ShopContext@userId()}) and  number = #{orderNumber}"
    )
    Orders getByNumber(String orderNumber);

    /**
     * 修改订单信息
     */
    void update(Orders orders);

    // 处理超时订单
    @Select(
        "select * from orders where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and (${@com.xiaozhi.context.ShopContext@userId()} = 0 or user_id = ${@com.xiaozhi.context.ShopContext@userId()}) and  status = #{status} and order_time <= #{orderTime}"
    )
    List<Orders> listByStatusAndOrderTime(Integer status, LocalDateTime orderTime);

    /**
     * 分页条件查询并按下单时间排序
     */
    Page<Orders> pageQuery(OrdersPageQueryDTO ordersPageQueryDTO);

    /**
     * 根据id查询订单
     */
    @Select(
        "select * from orders where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and (${@com.xiaozhi.context.ShopContext@userId()} = 0 or user_id = ${@com.xiaozhi.context.ShopContext@userId()}) and  id=#{id}"
    )
    Orders getById(Long id);

    /**
     * 根据状态统计订单数量
     */
    @Select(
        "select count(id) from orders where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and (${@com.xiaozhi.context.ShopContext@userId()} = 0 or user_id = ${@com.xiaozhi.context.ShopContext@userId()}) and  status = #{status}"
    )
    Integer countStatus(Integer status);

    /**
     * 根据时间范围和状态统计订单金额
     */

    Double sumByMap(Map map);

    /**
     * 根据时间范围和状态统计订单数量
     */
    Integer countOrderByMap(Map map);
}
