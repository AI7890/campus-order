package com.xiaozhi.mapper;

import com.xiaozhi.entity.SetmealDish;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SetmealDishMapper {
    List<Long> getSetmealIdsByDishIds(List<Long> dishIds);

    /**
     * 批量保存套餐和菜品的关联关系
     */
    void insertBatch(List<SetmealDish> setmealDishes);

    /**
     * 根据套餐id删除套餐和菜品的关联关系
     */
    @Delete(
        "delete from setmeal_dish where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  setmeal_id = #{setmealId}"
    )
    void deleteBySetmealId(Long setmealId);

    /**
     * 根据套餐id查询套餐和菜品的关联关系
     */
    @Select(
        "select * from setmeal_dish where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  setmeal_id = #{id}"
    )
    List<SetmealDish> getBySetmealId(Long id);
}
