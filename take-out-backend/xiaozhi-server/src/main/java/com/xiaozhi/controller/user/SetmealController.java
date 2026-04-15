package com.xiaozhi.controller.user;

import com.xiaozhi.constant.StatusConstant;
import com.xiaozhi.entity.Setmeal;
import com.xiaozhi.result.Result;
import com.xiaozhi.service.SetmealService;
import com.xiaozhi.vo.DishItemVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import com.xiaozhi.context.ShopContext;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.*;

@RestController("userSetmealController")
@RequestMapping("/user/setmeal")
@Api(tags = "C端-套餐浏览接口")
public class SetmealController {

    @Autowired
    private SetmealService setmealService;

    @Autowired
    private RedisTemplate redisTemplate;

    /**
     * 条件查询
     *
     */
    @GetMapping("/list")
    @ApiOperation("根据分类id查询套餐")
    public Result<List<Setmeal>> list(Long categoryId) {
        String key = "xiaozhi:setmeal:" + ShopContext.requiredId() + ":" + categoryId;
        List<Setmeal> cached = (List<Setmeal>) redisTemplate.opsForValue().get(key);
        if (cached != null) {
            return Result.success(cached);
        }

        Setmeal setmeal = new Setmeal();
        setmeal.setCategoryId(categoryId);
        setmeal.setStatus(StatusConstant.ENABLE);

        List<Setmeal> list = setmealService.list(setmeal);
        // 不设置过期时间，由套餐管理接口在变更成功后主动清理。
        redisTemplate.opsForValue().set(key, list);
        return Result.success(list);
    }

    /**
     * 根据套餐id查询包含的菜品列表
     *
     */
    @GetMapping("/dish/{id}")
    @ApiOperation("根据套餐id查询包含的菜品列表")
    public Result<List<DishItemVO>> dishList(@PathVariable("id") Long id) {
        List<DishItemVO> list = setmealService.getDishItemById(id);
        return Result.success(list);
    }
}
