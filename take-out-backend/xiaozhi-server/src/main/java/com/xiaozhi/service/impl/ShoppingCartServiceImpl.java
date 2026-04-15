package com.xiaozhi.service.impl;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.dto.ShoppingCartDTO;
import com.xiaozhi.entity.Dish;
import com.xiaozhi.entity.Setmeal;
import com.xiaozhi.entity.ShoppingCart;
import com.xiaozhi.mapper.DishMapper;
import com.xiaozhi.mapper.SetmealMapper;
import com.xiaozhi.mapper.ShoppingCartMapper;
import com.xiaozhi.service.ShoppingCartService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class ShoppingCartServiceImpl implements ShoppingCartService {

    @Autowired
    private com.xiaozhi.multishop.ShopRegistry shops;

    @Autowired
    private ShoppingCartMapper shoppingCartMapper;

    @Autowired
    private DishMapper dishMapper;

    @Autowired
    private SetmealMapper setmealMapper;

    @Override
    public void addShoppingCart(ShoppingCartDTO shoppingDTO) {
        shops.requireOpen();
        if (
            (shoppingDTO.getDishId() == null) == (shoppingDTO.getSetmealId() == null)
        ) throw new com.xiaozhi.exception.BaseException("请选择一种菜品或套餐");
        if (shoppingDTO.getDishId() != null) {
            Dish d = dishMapper.selectById(shoppingDTO.getDishId());
            if (
                d == null || !Integer.valueOf(1).equals(d.getStatus())
            ) throw new com.xiaozhi.exception.BaseException("菜品不存在或已停售");
        } else {
            Setmeal s = setmealMapper.getById(shoppingDTO.getSetmealId());
            if (
                s == null || !Integer.valueOf(1).equals(s.getStatus())
            ) throw new com.xiaozhi.exception.BaseException("套餐不存在或已停售");
        }
        // 判断当前加入到购物车的商品是否已经存在
        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingDTO, shoppingCart);
        // 设置用户id
        Long id = BaseContext.getCurrentId();
        shoppingCart.setUserId(id);
        List<ShoppingCart> list = shoppingCartMapper.list(shoppingCart);
        if (list.isEmpty()) {
            // 如果不存在,补全shoppingCart,然后插入数据库
            Long dishId = shoppingDTO.getDishId();
            Long setmealId = shoppingDTO.getSetmealId();
            if (dishId != null) {
                // 如果是菜品
                // 根据菜品ID，查询菜品信息
                Dish dish = dishMapper.selectById(dishId);
                shoppingCart.setName(dish.getName());
                shoppingCart.setAmount(dish.getPrice());
                shoppingCart.setImage(dish.getImage());
            } else {
                // 根据套餐ID，查询套餐信息
                Setmeal setmeal = setmealMapper.getById(setmealId);
                shoppingCart.setName(setmeal.getName());
                shoppingCart.setAmount(setmeal.getPrice());
                shoppingCart.setImage(setmeal.getImage());
            }
            shoppingCart.setNumber(1);
            shoppingCart.setCreateTime(LocalDateTime.now());
            // 插入数据库
            shoppingCartMapper.insert(shoppingCart);
        } else {
            // 如果存在，更新数量
            int number = list.get(0).getNumber() + 1;
            list.get(0).setNumber(number);
            shoppingCartMapper.updateNumberById(list.get(0));
        }
    }

    @Override
    public List<ShoppingCart> list() {
        Long userId = BaseContext.getCurrentId();
        List<ShoppingCart> shoppingCartList = shoppingCartMapper.getShoppingCartList(userId);
        return shoppingCartList;
    }

    @Override
    public void clean() {
        Long userId = BaseContext.getCurrentId();
        shoppingCartMapper.deleteAllByUserId(userId);
    }

    @Override
    public void sub(ShoppingCartDTO shoppingDTO) {
        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingDTO, shoppingCart);
        shoppingCart.setUserId(BaseContext.getCurrentId());
        // 1、查询购物车该商品数量
        Integer number = shoppingCartMapper.getGoodNumber(shoppingCart);
        if (number == null || number <= 0) {
            log.error("购物车该商品数量不存在");
            return;
            // 如果数量等于1，直接删除
        } else if (number == 1) {
            shoppingCartMapper.delete(shoppingCart);
            // 如果数量大于1，更新数量
        } else {
            int number1 = number - 1;
            shoppingCart.setNumber(number1);
            shoppingCartMapper.updateNumber(shoppingCart);
        }
    }
}
