package com.xiaozhi.service;

import com.xiaozhi.dto.SetmealDTO;
import com.xiaozhi.dto.SetmealPageQueryDTO;
import com.xiaozhi.entity.Setmeal;
import com.xiaozhi.result.PageResult;
import com.xiaozhi.vo.DishItemVO;
import com.xiaozhi.vo.SetmealVO;
import java.util.List;

public interface SetmealService {
    /**
     * 条件查询
     */
    List<Setmeal> list(Setmeal setmeal);

    /**
     * 根据id查询菜品选项
     */
    List<DishItemVO> getDishItemById(Long id);

    void saveWithDish(SetmealDTO setmealDTO);

    /**
     * 分页查询
     */
    PageResult pageQuery(SetmealPageQueryDTO setmealPageQueryDTO);
    /**
     * 批量删除套餐
     */
    void deleteBatch(List<Long> ids);

    /**
     * 根据id查询套餐和关联的菜品数据
     */
    SetmealVO getByIdWithDish(Long id);

    /**
     * 修改套餐
     */
    void update(SetmealDTO setmealDTO);
    /**
     * 套餐起售、停售
     */
    void startOrStop(Integer status, Long id);
}
