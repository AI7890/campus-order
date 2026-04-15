package com.xiaozhi.mapper;

import com.github.pagehelper.Page;
import com.xiaozhi.annotation.AutoFill;
import com.xiaozhi.dto.DishPageQueryDTO;
import com.xiaozhi.entity.Dish;
import com.xiaozhi.enumeration.OperationType;
import com.xiaozhi.vo.DishVO;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DishMapper {
    /**
     * 根据分类id查询菜品数量
     */
    @Select(
        "select count(id) from dish where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  category_id = #{categoryId}"
    )
    Integer countByCategoryId(Long categoryId);

    // 插入菜品
    @AutoFill(value = OperationType.INSERT)
    void insert(Dish dish);

    // 菜品分页查询
    Page<DishVO> selectList(DishPageQueryDTO dishPageQueryDTO);

    // 批量删除菜品
    void deleteDishByDishIds(List<Long> dishIds);

    @Select(
        "select * from dish where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  id = #{dishId}"
    )
    Dish selectById(Long dishId);

    // 更新菜品
    @AutoFill(value = OperationType.UPDATE)
    void update(Dish dish);

    // 根据分类id和status查询起售中的菜品
    List<Dish> list(Dish dish);

    /**
     * 根据setmealid查询菜品
     */
    @Select(
        "select a.* from dish a left join setmeal_dish b on a.id = b.dish_id where a.shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  b.setmeal_id = #{setmealId}"
    )
    List<Dish> getBySetmealId(Long setmealId);

    /**
     * 根据条件统计菜品数量
     */
    Integer countByMap(Map map);
}
