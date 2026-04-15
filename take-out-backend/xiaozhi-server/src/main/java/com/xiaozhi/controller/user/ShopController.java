package com.xiaozhi.controller.user;

import com.xiaozhi.result.Result;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController("userShopController")
@RequestMapping("/user/shop")
@Api(tags = "店铺管理")
@Slf4j
public class ShopController {

    public static final String KEY = "SHOP_STATUS";

    @Autowired
    private com.xiaozhi.multishop.ShopRegistry shops;

    @GetMapping("/status")
    @ApiOperation("获取店铺状态")
    public Result<Integer> getStatus() {
        Integer status = shops.current().getStatus();
        log.info("获取店铺状态：{}", Integer.valueOf(1).equals(status) ? "营业中" : "休息中");

        return Result.success(status == null ? 0 : status);
    }
}
