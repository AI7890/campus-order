package com.xiaozhi.controller.admin;

import com.xiaozhi.dto.DishDTO;
import com.xiaozhi.dto.DishPageQueryDTO;
import com.xiaozhi.entity.Dish;
import com.xiaozhi.result.PageResult;
import com.xiaozhi.result.Result;
import com.xiaozhi.service.DishService;
import com.xiaozhi.vo.DishVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/dish")
@Api(tags = "菜品接口")
@Slf4j
public class DishController {

    @Autowired
    private DishService dishService;

    @Autowired
    private RedisTemplate redisTemplate;

    @PostMapping
    @ApiOperation("新增菜品")
    public Result<Dish> save(@RequestBody DishDTO dishDTO) {
        log.info("新增菜品，{}", dishDTO);
        dishService.saveWithFlavor(dishDTO);
        clearCache("xiaozhi:dish:" + com.xiaozhi.context.ShopContext.requiredId() + ":*");
        return Result.success();
    }

    @GetMapping("/page")
    @ApiOperation("分页查询菜品")
    public Result<PageResult> page(DishPageQueryDTO dishPageQueryDTO) {
        log.info("分页查询菜品，{}", dishPageQueryDTO);
        PageResult pageResult = dishService.pageQuery(dishPageQueryDTO);
        return Result.success(pageResult);
    }

    @DeleteMapping
    @ApiOperation("删除菜品")
    public Result delete(@RequestParam List<Long> ids) {
        log.info("删除菜品，{}", ids);
        dishService.delete(ids);
        clearCache("xiaozhi:dish:" + com.xiaozhi.context.ShopContext.requiredId() + ":*");
        return Result.success();
    }

    @GetMapping("/{id}")
    @ApiOperation("根据菜品id查询菜品详情")
    public Result<DishVO> getById(@PathVariable Long id) {
        DishVO dishVO = dishService.getByIdWithFlavor(id);
        return Result.success(dishVO);
    }

    @PutMapping
    @ApiOperation("更新菜品")
    public Result update(@RequestBody DishDTO dishDTO) {
        log.info("更新菜品，{}", dishDTO);
        dishService.updateWithFlavor(dishDTO);
        clearCache("xiaozhi:dish:" + com.xiaozhi.context.ShopContext.requiredId() + ":*");
        return Result.success();
    }

    @PostMapping("/status/{status}")
    @ApiOperation("菜品起售停售")
    public Result<String> startOrStop(@PathVariable Integer status, Long id) {
        dishService.startOrStop(status, id);
        clearCache("xiaozhi:dish:" + com.xiaozhi.context.ShopContext.requiredId() + ":*");
        return Result.success();
    }

    private void clearCache(String pattern) {
        Set keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
}
