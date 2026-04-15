package com.xiaozhi.service;

import com.xiaozhi.dto.DishDTO;
import com.xiaozhi.dto.DishPageQueryDTO;
import com.xiaozhi.entity.Dish;
import com.xiaozhi.result.PageResult;
import com.xiaozhi.vo.DishVO;
import java.util.List;

public interface DishService {
    // 新增菜品
    void saveWithFlavor(DishDTO dishDTO);

    // 分页查询菜品
    PageResult pageQuery(DishPageQueryDTO dishPageQueryDTO);

    // 删除菜品
    void delete(List<Long> ids);

    // 根据菜品id查询菜品详情
    DishVO getByIdWithFlavor(Long id);

    // 更新菜品
    void updateWithFlavor(DishDTO dishDTO);

    /**
     * 条件查询菜品和口味
     */
    List<DishVO> listWithFlavor(Dish dish);

    // 菜品起售停售
    void startOrStop(Integer status, Long id);
}
