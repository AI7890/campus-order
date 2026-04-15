package com.xiaozhi.mapper;

import com.xiaozhi.entity.ShoppingCart;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ShoppingCartMapper {
    /**
     * 查询购物车列表
     * @param shoppingCart 购物车
     * @return 购物车列表
     */
    List<ShoppingCart> list(ShoppingCart shoppingCart);

    /**
     * 更新购物车数量
     * @param shoppingCart 购物车
     */
    @Update(
        "update shopping_cart set number = #{number} where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and (${@com.xiaozhi.context.ShopContext@userId()} = 0 or user_id = ${@com.xiaozhi.context.ShopContext@userId()}) and  id = #{id}"
    )
    void updateNumberById(ShoppingCart shoppingCart);

    /**
     * 插入购物车
     * @param shoppingCart 购物车
     */
    void insert(ShoppingCart shoppingCart);

    /**
     * 查询购物车列表
     * @return 购物车列表
     */
    @Select(
        "select * from shopping_cart where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and (${@com.xiaozhi.context.ShopContext@userId()} = 0 or user_id = ${@com.xiaozhi.context.ShopContext@userId()}) and  user_id = #{userId}"
    )
    List<ShoppingCart> getShoppingCartList(Long userId);

    /**
     * 删除购物车
     * @param userId 用户id
     */
    @Delete(
        "delete from shopping_cart where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and (${@com.xiaozhi.context.ShopContext@userId()} = 0 or user_id = ${@com.xiaozhi.context.ShopContext@userId()}) and  user_id = #{userId}"
    )
    void deleteAllByUserId(Long userId);

    /**
     * 删除购物车的一个商品
     * @param shoppingCart 购物车
     */
    void delete(ShoppingCart shoppingCart);
    /**
     * 查询购物车该商品数量
     * @return 商品数量
     */
    Integer getGoodNumber(ShoppingCart shoppingCart);

    /**
     * 更新购物该商品数量
     */
    void updateNumber(ShoppingCart shoppingCart);

    /**
     * 批量插入购物车数据
     *
     */
    void insertBatch(List<ShoppingCart> shoppingCartList);
}
