package com.xiaozhi.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.xiaoymin.knife4j.core.util.CollectionUtils;
import com.xiaozhi.constant.MessageConstant;
import com.xiaozhi.context.BaseContext;
import com.xiaozhi.dto.*;
import com.xiaozhi.entity.*;
import com.xiaozhi.exception.OrderBusinessException;
import com.xiaozhi.exception.ShoppingCartBusinessException;
import com.xiaozhi.mapper.*;
import com.xiaozhi.result.PageResult;
import com.xiaozhi.service.OrdersService;
import com.xiaozhi.utils.WeChatPayUtil;
import com.xiaozhi.vo.OrderPaymentVO;
import com.xiaozhi.vo.OrderStatisticsVO;
import com.xiaozhi.vo.OrderSubmitVO;
import com.xiaozhi.vo.OrderVO;
import com.xiaozhi.websocket.WebSocketServer;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class OrdersServiceImpl implements OrdersService {

    @Autowired
    private com.xiaozhi.multishop.ShopRegistry shops;

    @Autowired
    private com.xiaozhi.security.PaymentSafety paymentSafety;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired
    private DishMapper dishMapper;

    @Autowired
    private SetmealMapper setmealMapper;

    @Autowired
    private AddressBookMapper addressBookMapper;

    @Autowired
    private ShoppingCartMapper shoppingCartMapper;

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private OrderDetailMapper orderDetailMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private WeChatPayUtil weChatPayUtil;

    @Autowired
    private WebSocketServer webSocketServer;

    @Override
    @Transactional
    public OrderSubmitVO submitOrder(OrdersSubmitDTO ordersSubmitDTO) {
        jdbc.queryForList(
            "select id from shop where id=? and deleted=0 for update",
            com.xiaozhi.context.ShopContext.requiredId()
        );
        shops.requireOpen();
        Long userId = BaseContext.getCurrentId();
        // 处理各种异常（如地址簿不存在、购物车数据为空）
        AddressBook addressBook = addressBookMapper.getById(ordersSubmitDTO.getAddressBookId());
        // 判断地址簿是否存在
        if (addressBook == null) {
            throw new ShoppingCartBusinessException(MessageConstant.ADDRESS_BOOK_IS_NULL);
        }
        // 判断购物车是否为空
        List<ShoppingCart> shoppingCartList = shoppingCartMapper.getShoppingCartList(userId);
        if (shoppingCartList == null || shoppingCartList.isEmpty()) {
            throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);
        }
        // 向订单表中插入一条数据
        Orders orders = new Orders();
        BeanUtils.copyProperties(ordersSubmitDTO, orders, "packAmount", "tablewareNumber");
        orders.setTablewareNumber(
            ordersSubmitDTO.getTablewareNumber() == null ? 0 : ordersSubmitDTO.getTablewareNumber()
        );
        orders.setTablewareStatus(
            ordersSubmitDTO.getTablewareStatus() == null ? 1 : ordersSubmitDTO.getTablewareStatus()
        );
        orders.setDeliveryStatus(
            ordersSubmitDTO.getDeliveryStatus() == null ? 1 : ordersSubmitDTO.getDeliveryStatus()
        );
        BigDecimal total = BigDecimal.ZERO;
        int portions = 0;
        for (ShoppingCart item : shoppingCartList) {
            if (
                item.getNumber() == null || item.getNumber() < 1 || item.getNumber() > 99
            ) throw new OrderBusinessException("购物车数量无效");
            BigDecimal price;
            if (item.getDishId() != null) {
                Dish dish = dishMapper.selectById(item.getDishId());
                if (
                    dish == null || !Integer.valueOf(1).equals(dish.getStatus())
                ) throw new OrderBusinessException("购物车中有已停售菜品");
                price = dish.getPrice();
            } else {
                Setmeal meal = setmealMapper.getById(item.getSetmealId());
                if (
                    meal == null || !Integer.valueOf(1).equals(meal.getStatus())
                ) throw new OrderBusinessException("购物车中有已停售套餐");
                price = meal.getPrice();
            }
            item.setAmount(price);
            total = total.add(price.multiply(BigDecimal.valueOf(item.getNumber())));
            portions += item.getNumber();
        }
        orders.setPackAmount(portions);
        orders.setAmount(total.add(BigDecimal.valueOf(portions)));
        orders.setAddress(addressBook.getDetail());
        orders.setOrderTime(LocalDateTime.now());
        orders.setPayStatus(Orders.UN_PAID);
        orders.setStatus(Orders.PENDING_PAYMENT);
        orders.setNumber(String.valueOf(System.currentTimeMillis()));
        orders.setPhone(addressBook.getPhone());
        orders.setConsignee(addressBook.getConsignee());
        orders.setUserId(userId);
        ordersMapper.insert(orders);
        // 向订单明细表中插入多条数据
        Long id = orders.getId();
        List<OrderDetail> orderDetailList = new ArrayList<>();
        shoppingCartList.forEach(shoppingCart -> {
            OrderDetail orderDetail = new OrderDetail();

            orderDetail.setOrderId(id);
            BeanUtils.copyProperties(shoppingCart, orderDetail);
            orderDetailList.add(orderDetail);
        });
        orderDetailMapper.insertBatch(orderDetailList);
        // 提交后清空购物车
        shoppingCartMapper.deleteAllByUserId(userId);
        // 封装VO,返回结果
        OrderSubmitVO orderSubmitVO = new OrderSubmitVO();
        orderSubmitVO.setId(id);
        orderSubmitVO.setOrderNumber(orders.getNumber());
        orderSubmitVO.setOrderAmount(orders.getAmount());
        orderSubmitVO.setOrderTime(orders.getOrderTime());
        return orderSubmitVO;
    }

    /**
     * 订单支付
     *
     */
    @Transactional
    public OrderPaymentVO payment(OrdersPaymentDTO dto) throws Exception {
        paymentSafety.requireDevelopmentPayment();
        paySuccess(dto.getOrderNumber());
        OrderPaymentVO result = new OrderPaymentVO();
        result.setPaymentMode("mock");
        return result;
    }

    /**
     * 支付成功，修改订单状态
     *
     */
    public void paySuccess(String outTradeNo) {
        paymentSafety.requireDevelopmentPayment();
        Orders ordersDB = ordersMapper.getByNumber(outTradeNo);
        if (
            ordersDB == null ||
            !java.util.Objects.equals(ordersDB.getUserId(), BaseContext.getCurrentId())
        ) throw new OrderBusinessException("订单不存在或不属于当前用户");
        if (
            !Orders.PENDING_PAYMENT.equals(ordersDB.getStatus()) ||
            !Orders.UN_PAID.equals(ordersDB.getPayStatus())
        ) throw new OrderBusinessException("订单状态已变化，请刷新订单");
        int changed = jdbc.update(
            "update orders set status=?, pay_status=?, checkout_time=? where id=? and shop_id=? and user_id=? and status=? and pay_status=?",
            Orders.TO_BE_CONFIRMED,
            Orders.PAID,
            LocalDateTime.now(),
            ordersDB.getId(),
            com.xiaozhi.context.ShopContext.requiredId(),
            BaseContext.getCurrentId(),
            Orders.PENDING_PAYMENT,
            Orders.UN_PAID
        );
        if (changed != 1) throw new OrderBusinessException("订单状态已变化，请刷新订单");

        // 通过websocket给客户端浏览器推送消息 type orderid content
        Map map = new HashMap<>();
        map.put("type", 1); //1:表示来电提醒。2:表示催单
        map.put("orderId", ordersDB.getId());
        map.put("content", "订单号：" + outTradeNo);

        String json = JSONObject.toJSONString(map);
        webSocketServer.sendToAllClient(json);
    }

    /**
     * 用户端订单分页查询
     *
     */
    public PageResult pageQuery4User(int pageNum, int pageSize, Integer status) {
        // 设置分页
        PageHelper.startPage(pageNum, pageSize);

        OrdersPageQueryDTO ordersPageQueryDTO = new OrdersPageQueryDTO();
        ordersPageQueryDTO.setUserId(BaseContext.getCurrentId());
        ordersPageQueryDTO.setStatus(status);

        // 分页条件查询
        Page<Orders> page = ordersMapper.pageQuery(ordersPageQueryDTO);

        List<OrderVO> list = new ArrayList<>();

        // 查询出订单明细，并封装入OrderVO进行响应
        if (page != null && page.getTotal() > 0) {
            for (Orders orders : page) {
                Long orderId = orders.getId(); // 订单id

                // 查询订单明细
                List<OrderDetail> orderDetails = orderDetailMapper.getByOrderId(orderId);

                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(orders, orderVO);
                orderVO.setOrderDetailList(orderDetails);

                list.add(orderVO);
            }
        }
        return new PageResult(page.getTotal(), list);
    }

    /**
     * 查询订单详情
     *
     */
    public OrderVO details(Long id) {
        // 根据id查询订单
        Orders orders = ordersMapper.getById(id);
        if (orders == null) throw new OrderBusinessException("订单不存在或无权访问");

        // 查询该订单对应的菜品/套餐明细
        List<OrderDetail> orderDetailList = orderDetailMapper.getByOrderId(orders.getId());

        // 将该订单及其详情封装到OrderVO并返回
        OrderVO orderVO = new OrderVO();
        BeanUtils.copyProperties(orders, orderVO);
        orderVO.setOrderDetailList(orderDetailList);

        return orderVO;
    }

    /**
     * 用户取消订单
     *
     */
    public void userCancelById(Long id) throws Exception {
        // 根据id查询订单
        Orders ordersDB = ordersMapper.getById(id);
        if (ordersDB == null) throw new OrderBusinessException("订单不存在或无权访问");

        // 校验订单是否存在
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        // 订单状态 1待付款 2待接单 3已接单 4派送中 5已完成 6已取消
        if (ordersDB.getStatus() > 2) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Orders orders = new Orders();
        orders.setId(ordersDB.getId());

        // 订单处于待接单状态下取消，需要进行退款
        if (ordersDB.getStatus().equals(Orders.TO_BE_CONFIRMED)) {
            // 调用微信支付退款接口
            paymentSafety.requireDevelopmentPayment(); // Only reverse a simulated payment; never call real refunds.

            // 支付状态修改为 退款
            orders.setPayStatus(Orders.REFUND);
        }

        // 更新订单状态、取消原因、取消时间
        orders.setStatus(Orders.CANCELLED);
        orders.setCancelReason("用户取消");
        orders.setCancelTime(LocalDateTime.now());
        ordersMapper.update(orders);
    }

    /**
     * 再来一单
     *
     */
    @Transactional
    public void repetition(Long id) {
        shops.requireOpen();
        if (ordersMapper.getById(id) == null) throw new OrderBusinessException(
            "订单不存在或无权访问"
        );
        // 查询当前用户id
        Long userId = BaseContext.getCurrentId();

        // 根据订单id查询当前订单详情
        List<OrderDetail> orderDetailList = orderDetailMapper.getByOrderId(id);

        if (orderDetailList.isEmpty()) throw new OrderBusinessException("订单没有可再次购买的商品");
        // 将订单详情对象转换为购物车对象
        List<ShoppingCart> shoppingCartList = orderDetailList
            .stream()
            .map(x -> {
                ShoppingCart shoppingCart = new ShoppingCart();

                // 将原订单详情里面的菜品信息重新复制到购物车对象中
                BeanUtils.copyProperties(x, shoppingCart, "id");
                shoppingCart.setUserId(userId);
                shoppingCart.setCreateTime(LocalDateTime.now());

                return shoppingCart;
            })
            .collect(Collectors.toList());

        // 将购物车对象批量添加到数据库
        shoppingCartMapper.insertBatch(shoppingCartList);
    }

    /**
     * 订单搜索
     *
     */
    public PageResult conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO) {
        PageHelper.startPage(ordersPageQueryDTO.getPage(), ordersPageQueryDTO.getPageSize());

        Page<Orders> page = ordersMapper.pageQuery(ordersPageQueryDTO);

        // 部分订单状态，需要额外返回订单菜品信息，将Orders转化为OrderVO
        List<OrderVO> orderVOList = getOrderVOList(page);

        return new PageResult(page.getTotal(), orderVOList);
    }

    private List<OrderVO> getOrderVOList(Page<Orders> page) {
        // 需要返回订单菜品信息，自定义OrderVO响应结果
        List<OrderVO> orderVOList = new ArrayList<>();

        List<Orders> ordersList = page.getResult();
        if (!CollectionUtils.isEmpty(ordersList)) {
            for (Orders orders : ordersList) {
                // 将共同字段复制到OrderVO
                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(orders, orderVO);
                String orderDishes = getOrderDishesStr(orders);

                // 将订单菜品信息封装到orderVO中，并添加到orderVOList
                orderVO.setOrderDishes(orderDishes);
                orderVOList.add(orderVO);
            }
        }
        return orderVOList;
    }

    /**
     * 根据订单id获取菜品信息字符串
     *
     */
    private String getOrderDishesStr(Orders orders) {
        // 查询订单菜品详情信息（订单中的菜品和数量）
        List<OrderDetail> orderDetailList = orderDetailMapper.getByOrderId(orders.getId());

        // 将每一条订单菜品信息拼接为字符串（格式：宫保鸡丁*3；）
        List<String> orderDishList = orderDetailList
            .stream()
            .map(x -> {
                String orderDish = x.getName() + "*" + x.getNumber() + ";";
                return orderDish;
            })
            .collect(Collectors.toList());

        // 将该订单对应的所有菜品信息拼接在一起
        return String.join("", orderDishList);
    }

    /**
     * 各个状态的订单数量统计
     *
     */
    public OrderStatisticsVO statistics() {
        // 根据状态，分别查询出待接单、待派送、派送中的订单数量
        Integer toBeConfirmed = ordersMapper.countStatus(Orders.TO_BE_CONFIRMED);
        Integer confirmed = ordersMapper.countStatus(Orders.CONFIRMED);
        Integer deliveryInProgress = ordersMapper.countStatus(Orders.DELIVERY_IN_PROGRESS);

        // 将查询出的数据封装到orderStatisticsVO中响应
        OrderStatisticsVO orderStatisticsVO = new OrderStatisticsVO();
        orderStatisticsVO.setToBeConfirmed(toBeConfirmed);
        orderStatisticsVO.setConfirmed(confirmed);
        orderStatisticsVO.setDeliveryInProgress(deliveryInProgress);
        return orderStatisticsVO;
    }

    /**
     * 接单
     *
     */
    public void confirm(OrdersConfirmDTO ordersConfirmDTO) {
        Orders orders = Orders.builder()
            .id(ordersConfirmDTO.getId())
            .status(Orders.CONFIRMED)
            .build();

        ordersMapper.update(orders);
    }

    /**
     * 拒单
     *
     */
    public void rejection(OrdersRejectionDTO ordersRejectionDTO) throws Exception {
        // 根据id查询订单
        Orders ordersDB = ordersMapper.getById(ordersRejectionDTO.getId());
        if (ordersDB == null) throw new OrderBusinessException("订单不存在或无权访问");

        // 订单只有存在且状态为2（待接单）才可以拒单
        if (ordersDB == null || !ordersDB.getStatus().equals(Orders.TO_BE_CONFIRMED)) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        // 支付状态
        Integer payStatus = ordersDB.getPayStatus();
        if (payStatus == Orders.PAID) {
            // 用户已支付，需要退款
            paymentSafety.requireDevelopmentPayment(); // Real merchant refund integration is not enabled.
        }

        // 拒单需要退款，根据订单id更新订单状态、拒单原因、取消时间
        Orders orders = new Orders();
        orders.setId(ordersDB.getId());
        orders.setStatus(Orders.CANCELLED);
        if (Orders.PAID.equals(payStatus)) orders.setPayStatus(Orders.REFUND);
        orders.setRejectionReason(ordersRejectionDTO.getRejectionReason());
        orders.setCancelTime(LocalDateTime.now());

        ordersMapper.update(orders);
    }

    /**
     * 取消订单
     *
     */
    public void cancel(OrdersCancelDTO ordersCancelDTO) throws Exception {
        // 根据id查询订单
        Orders ordersDB = ordersMapper.getById(ordersCancelDTO.getId());
        if (ordersDB == null) throw new OrderBusinessException("订单不存在或无权访问");

        // 支付状态
        Integer payStatus = ordersDB.getPayStatus();
        if (payStatus == 1) {
            // 用户已支付，需要退款
            paymentSafety.requireDevelopmentPayment(); // Real merchant refund integration is not enabled.
        }

        // 管理端取消订单需要退款，根据订单id更新订单状态、取消原因、取消时间
        Orders orders = new Orders();
        orders.setId(ordersCancelDTO.getId());
        if (Orders.PAID.equals(payStatus)) orders.setPayStatus(Orders.REFUND);
        orders.setStatus(Orders.CANCELLED);
        orders.setCancelReason(ordersCancelDTO.getCancelReason());
        orders.setCancelTime(LocalDateTime.now());
        ordersMapper.update(orders);
    }

    /**
     * 派送订单
     *
     */
    public void delivery(Long id) {
        // 根据id查询订单
        Orders ordersDB = ordersMapper.getById(id);
        if (ordersDB == null) throw new OrderBusinessException("订单不存在或无权访问");

        // 校验订单是否存在，并且状态为3
        if (ordersDB == null || !ordersDB.getStatus().equals(Orders.CONFIRMED)) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Orders orders = new Orders();
        orders.setId(ordersDB.getId());
        // 更新订单状态,状态转为派送中
        orders.setStatus(Orders.DELIVERY_IN_PROGRESS);

        ordersMapper.update(orders);
    }

    /**
     * 完成订单
     *
     */
    public void complete(Long id) {
        // 根据id查询订单
        Orders ordersDB = ordersMapper.getById(id);
        if (ordersDB == null) throw new OrderBusinessException("订单不存在或无权访问");

        // 校验订单是否存在，并且状态为4
        if (ordersDB == null || !ordersDB.getStatus().equals(Orders.DELIVERY_IN_PROGRESS)) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Orders orders = new Orders();
        orders.setId(ordersDB.getId());
        // 更新订单状态,状态转为完成
        orders.setStatus(Orders.COMPLETED);
        orders.setDeliveryTime(LocalDateTime.now());

        ordersMapper.update(orders);
    }

    /**
     * 用户催单
     *
     */
    public void reminder(Long id) {
        // 根据id查询订单
        Orders ordersDB = ordersMapper.getById(id);
        if (ordersDB == null) throw new OrderBusinessException("订单不存在或无权访问");

        // 校验订单是否存在
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        // 通过websocket给客户端浏览器推送消息 type orderid content
        Map map = new HashMap<>();
        map.put("type", 2); //1:表示来电提醒。2:表示催单
        map.put("orderId", id);
        map.put("content", "订单号：" + ordersDB.getNumber());
        // 调用websocket服务发送消息
        String json = JSONObject.toJSONString(map);
        webSocketServer.sendToAllClient(json);
    }
}
