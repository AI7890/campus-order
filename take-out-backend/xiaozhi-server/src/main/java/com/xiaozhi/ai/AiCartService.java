package com.xiaozhi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xiaozhi.dto.ShoppingCartDTO;
import com.xiaozhi.entity.Dish;
import com.xiaozhi.entity.DishFlavor;
import com.xiaozhi.exception.BaseException;
import com.xiaozhi.mapper.DishFlavorMapper;
import com.xiaozhi.mapper.DishMapper;
import com.xiaozhi.service.ShoppingCartService;
import java.util.*;
import lombok.Data;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiCartService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.xiaozhi.multishop.ShopRegistry shops;

    private final DishMapper dishes;
    private final DishFlavorMapper flavors;
    private final ShoppingCartService cart;
    private final RedisTemplate redis;

    public AiCartService(
        DishMapper dishes,
        DishFlavorMapper flavors,
        ShoppingCartService cart,
        @Qualifier("redisTemplate") RedisTemplate redis
    ) {
        this.dishes = dishes;
        this.flavors = flavors;
        this.cart = cart;
        this.redis = redis;
    }

    @Data
    public static class Selection {

        private Long dishId;
        private Map<String, String> flavors = new LinkedHashMap<>();
    }

    @Transactional
    public void add(Selection selection) {
        if (selection == null || selection.getDishId() == null || selection.getFlavors() == null) {
            throw new BaseException("请选择菜品和口味");
        }
        if (!Integer.valueOf(1).equals(shops.current().getStatus())) throw new BaseException(
            "店铺休息中，暂时不能加购"
        );
        Dish dish = dishes.selectById(selection.getDishId());
        if (dish == null || !Integer.valueOf(1).equals(dish.getStatus())) throw new BaseException(
            "该菜品已停售，请重新选择"
        );
        List<DishFlavor> options = flavors.selectByDishId(dish.getId());
        if (selection.getFlavors().size() != options.size()) throw new BaseException(
            "请为每一项选择口味"
        );
        List<String> chosen = new ArrayList<>();
        for (DishFlavor option : options) {
            String value = selection.getFlavors().get(option.getId().toString());
            boolean valid = false;
            try {
                JsonNode values = new ObjectMapper().readTree(option.getValue());
                if (values.isArray()) for (JsonNode candidate : values) {
                    if (candidate.isTextual() && candidate.asText().equals(value)) valid = true;
                }
            } catch (Exception ignored) {
                /* Malformed merchant configuration must fail closed. */
            }
            if (!valid) throw new BaseException("口味已更新，请重新获取推荐并选择");
            chosen.add(value);
        }
        ShoppingCartDTO item = new ShoppingCartDTO();
        item.setDishId(dish.getId());
        item.setDishFlavor(String.join(",", chosen));
        cart.addShoppingCart(item);
    }
}
