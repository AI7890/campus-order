package com.xiaozhi.controller.user;

import com.xiaozhi.constant.StatusConstant;
import com.xiaozhi.entity.Dish;
import com.xiaozhi.result.Result;
import com.xiaozhi.service.DishService;
import com.xiaozhi.vo.DishVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController("userDishController")
@RequestMapping("/user/dish")
@Slf4j
@Api(tags = "C端-菜品浏览接口")
public class DishController {

    @Autowired
    private DishService dishService;

    @Autowired
    private RedisTemplate redisTemplate;

    /**
     * 根据分类id查询菜品
     *
     * @param categoryId
     * @return
     */
    @GetMapping("/list")
    @ApiOperation("根据分类id查询菜品")
    public Result<List<DishVO>> list(Long categoryId) {
        // 按店铺和分类隔离缓存。
        String key =
            "xiaozhi:dish:" + com.xiaozhi.context.ShopContext.requiredId() + ":" + categoryId;
        //从缓存中查询
        List<DishVO> list = (List<DishVO>) redisTemplate.opsForValue().get(key);
        //如果redis存在，直接返回数据无需访问数据库
        if (list != null) {
            return Result.success(list);
        }
        //如果redis内不存在该类别，就现在数据库中查找，再将其存入redis
        Dish dish = new Dish();
        dish.setCategoryId(categoryId);
        dish.setStatus(StatusConstant.ENABLE); //查询起售中的菜品

        list = dishService.listWithFlavor(dish);
        // 不设置过期时间；菜品新增、修改、删除及上下架时主动清理。
        redisTemplate.opsForValue().set(key, list);

        return Result.success(list);
    }
}
