package com.xiaozhi.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/** 店铺资料。删除保留记录，供历史订单追溯。 */
@Data
public class Shop {

    private Long id;
    private String name;
    private String image;
    private String description;
    private String phone;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private Integer status;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
