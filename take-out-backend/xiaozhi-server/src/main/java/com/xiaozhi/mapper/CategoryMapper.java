package com.xiaozhi.mapper;

import com.github.pagehelper.Page;
import com.xiaozhi.annotation.AutoFill;
import com.xiaozhi.dto.CategoryPageQueryDTO;
import com.xiaozhi.entity.Category;
import com.xiaozhi.enumeration.OperationType;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CategoryMapper {
    /**
     * 插入数据
     */
    @Insert(
        "insert into category(shop_id, type, name, sort, status, create_time, update_time, create_user, update_user) VALUES (${@com.xiaozhi.context.ShopContext@requiredId()}, #{type}, #{name}, #{sort}, #{status}, #{createTime}, #{updateTime}, #{createUser}, #{updateUser})"
    )
    @AutoFill(value = OperationType.INSERT)
    void insert(Category category);

    /**
     * 分页查询
     */
    Page<Category> pageQuery(CategoryPageQueryDTO categoryPageQueryDTO);

    /**
     * 根据id删除分类
     */
    @Delete(
        "delete from category where shop_id = ${@com.xiaozhi.context.ShopContext@requiredId()} and  id = #{id}"
    )
    void deleteById(Long id);

    /**
     * 根据id修改分类
     */
    @AutoFill(value = OperationType.UPDATE)
    void update(Category category);

    /**
     * 根据类型查询分类
     */
    List<Category> list(Integer type);
}
