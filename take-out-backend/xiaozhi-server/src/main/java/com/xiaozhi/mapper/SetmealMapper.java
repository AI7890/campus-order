package com.xiaozhi.mapper;

import com.github.pagehelper.Page;
import com.xiaozhi.annotation.AutoFill;
import com.xiaozhi.dto.SetmealPageQueryDTO;
import com.xiaozhi.entity.Setmeal;
import com.xiaozhi.entity.SetmealDish;
import com.xiaozhi.enumeration.OperationType;
import com.xiaozhi.vo.DishItemVO;
import com.xiaozhi.vo.SetmealVO;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SetmealMapper {
    /**
     * 动态条件查询套餐
     */
    List<Setmeal> list(Setmeal setmeal);

    /**
     * 根据套餐id查询菜品选项
     */
    @Select(
        "select sd.name, sd.copies, d.image, d.description from setmeal_dish sd left join dish d on sd.dish_id = d.id where sd.shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  sd.setmeal_id = #{setmealId}"
    )
    List<DishItemVO> getDishItemBySetmealId(Long setmealId);

    /**
     * 新增套餐
     */
    @AutoFill(OperationType.INSERT)
    void insert(Setmeal setmeal);

    /**
     * 分页查询
     */
    Page<SetmealVO> pageQuery(SetmealPageQueryDTO setmealPageQueryDTO);

    /**
     * 根据id查询套餐
     */
    @Select(
        "select * from setmeal where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  id = #{id}"
    )
    Setmeal getById(Long id);

    /**
     * 根据id删除套餐
     */
    @Delete(
        "delete from setmeal where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  id = #{id}"
    )
    void deleteById(Long setmealId);

    /**
     * 根据套餐id查询套餐和菜品的关联关系
     */
    @Select(
        "select * from setmeal_dish where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  setmeal_id = #{setmealId}"
    )
    List<SetmealDish> getBySetmealId(Long setmealId);

    /**
     * 更新套餐
     */
    @AutoFill(OperationType.UPDATE)
    void update(Setmeal setmeal);

    /**
     * 根据分类id查询套餐数量
     */
    @Select(
        "select count(*) from setmeal where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  category_id = #{id}"
    )
    Integer countByCategoryId(Long id);

    /**
     * 根据条件统计套餐数量
     */
    Integer countByMap(Map map);
}
