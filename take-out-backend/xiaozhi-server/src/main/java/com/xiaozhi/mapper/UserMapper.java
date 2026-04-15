package com.xiaozhi.mapper;

import com.xiaozhi.entity.User;
import java.time.LocalDateTime;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper {
    @org.apache.ibatis.annotations.Update(
        "update user set name=#{name}, avatar=#{avatar} where id=#{id}"
    )
    int updateProfile(
        @org.apache.ibatis.annotations.Param("id") Long id,
        @org.apache.ibatis.annotations.Param("name") String name,
        @org.apache.ibatis.annotations.Param("avatar") String avatar
    );

    // 根据openid查询用户
    @Select("select * from user where openid = #{openid}")
    User getByOpenid(String openid);

    // 新增用户

    void insert(User user);

    // 根据用户id查询用户
    @Select("select * from user where id = #{userId}")
    User getById(Long userId);

    /**
     * 根据当前时间统计用户总数量
     */
    @Select(
        "select count(*) from user where exists (select 1 from orders o where o.user_id=user.id and o.shop_id=${@com.xiaozhi.context.ShopContext@requiredId()}) and create_time <= #{startTime}"
    )
    Long userCountByTheTime(LocalDateTime startTime);

    /**
     * 根据时间范围统计用户数量
     */
    @Select(
        "select count(*) from user where exists (select 1 from orders o where o.user_id=user.id and o.shop_id=${@com.xiaozhi.context.ShopContext@requiredId()}) and create_time >= #{startTime} and create_time <= #{endTime}"
    )
    Long countByMap(Map map);
}
