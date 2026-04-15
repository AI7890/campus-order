package com.xiaozhi.mapper;

import com.xiaozhi.entity.DishFlavor;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DishFlavorMapper {
    void insertBatch(List<DishFlavor> flavors);
    // 批量删除菜品口味
    void deleteFlavorByDishIds(List<Long> dishIds);

    // 根据菜品id查询菜品关联的口味数据
    List<DishFlavor> selectByDishId(Long dishId);

    // 根据菜品id删除菜品关联的口味数据
    @Delete(
        "delete from dish_flavor where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  dish_id = #{id}"
    )
    void deleteFlavorByDishId(Long id);
}
