package com.xiaozhi.service;

import com.xiaozhi.dto.ShoppingCartDTO;
import com.xiaozhi.entity.ShoppingCart;
import java.util.List;

public interface ShoppingCartService {
    /**
     * 添加购物车
     */
    void addShoppingCart(ShoppingCartDTO shoppingDTO);

    /**
     * 查询购物车
     */
    List<ShoppingCart> list();

    /**
     * 清空购物车
     */
    void clean();

    /**
     * 删除购物车中的一个商品
     */
    void sub(ShoppingCartDTO shoppingDTO);
}
