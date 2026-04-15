package com.xiaozhi.controller.user;

import com.xiaozhi.location.ShopLocationService;
import com.xiaozhi.result.Result;
import java.util.Map;
import lombok.Data;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user/shop")
public class ShopLocationController {

    private final ShopLocationService service;

    public ShopLocationController(ShopLocationService service) {
        this.service = service;
    }

    @GetMapping("/location")
    public Result<Map<String, Object>> location() {
        return Result.success(service.info());
    }

    @Data
    public static class Origin {

        private Double longitude;
        private Double latitude;
    }

    @PostMapping("/walking-distance")
    public Result<Map<String, Object>> walking(@RequestBody Origin origin) {
        return Result.success(service.walking(origin.getLongitude(), origin.getLatitude()));
    }
}
