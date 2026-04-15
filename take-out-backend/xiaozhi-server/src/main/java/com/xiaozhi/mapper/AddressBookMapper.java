package com.xiaozhi.mapper;

import com.xiaozhi.entity.AddressBook;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface AddressBookMapper {
    /**
     * 条件查询
     */
    List<AddressBook> list(AddressBook addressBook);

    /**
     * 新增
     */
    @Insert(
        "insert into address_book" +
            "        (user_id, consignee, phone, sex, province_code, province_name, city_code, city_name, district_code," +
            "         district_name, detail, label, is_default)" +
            "        values (#{userId}, #{consignee}, #{phone}, #{sex}, #{provinceCode}, #{provinceName}, #{cityCode}, #{cityName}," +
            "                #{districtCode}, #{districtName}, #{detail}, #{label}, #{isDefault})"
    )
    void insert(AddressBook addressBook);

    /**
     * 根据id查询
     */
    @Select(
        "select * from address_book where user_id = ${@com.xiaozhi.context.BaseContext@getCurrentId()} and id = #{id}"
    )
    AddressBook getById(Long id);

    /**
     * 根据id修改
     */
    void update(AddressBook addressBook);

    /**
     * 根据 用户id修改 是否默认地址
     */
    @Update("update address_book set is_default = #{isDefault} where user_id = #{userId}")
    void updateIsDefaultByUserId(AddressBook addressBook);

    /**
     * 根据id删除地址
     */
    @Delete(
        "delete from address_book where user_id = ${@com.xiaozhi.context.BaseContext@getCurrentId()} and id = #{id}"
    )
    void deleteById(Long id);
}
