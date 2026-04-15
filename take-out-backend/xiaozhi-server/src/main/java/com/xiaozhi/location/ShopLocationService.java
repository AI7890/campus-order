package com.xiaozhi.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xiaozhi.exception.BaseException;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/** 用户位置仅用于本次步行算路，不存储、不记录坐标或供应商请求地址。 */
@Service
public class ShopLocationService {

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.xiaozhi.multishop.ShopRegistry shops;

    public static final String ADDRESS = "校园餐厅";
    private final String key, destination;
    private final RestTemplate http;
    private final Double longitude, latitude;

    public ShopLocationService(
        RestTemplateBuilder builder,
        @Value("${AMAP_WEB_KEY:}") String key,
        @Value("${SHOP_LONGITUDE:116.397000}") String longitude,
        @Value("${SHOP_LATITUDE:39.908000}") String latitude
    ) {
        this.key = key;
        Double lng = parse(longitude),
            lat = parse(latitude);
        boolean valid = valid(lng, lat);
        this.longitude = valid ? lng : null;
        this.latitude = valid ? lat : null;
        this.destination = valid ? coordinate(lng, lat) : "";
        this.http = builder
            .setConnectTimeout(Duration.ofSeconds(3))
            .setReadTimeout(Duration.ofSeconds(8))
            .build();
    }

    private static Double parse(String value) {
        try {
            return Double.valueOf(value);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean valid(Double lng, Double lat) {
        return (
            lng != null &&
            lat != null &&
            Double.isFinite(lng) &&
            Double.isFinite(lat) &&
            Math.abs(lng) <= 180 &&
            Math.abs(lat) <= 90
        );
    }

    private static String coordinate(double lng, double lat) {
        return String.format(Locale.ROOT, "%.6f,%.6f", lng, lat);
    }

    public Map<String, Object> info() {
        Map<String, Object> result = new LinkedHashMap<>();
        Double longitude = this.longitude,
            latitude = this.latitude;
        String name = "小智外卖",
            address = ADDRESS;
        if (shops != null) {
            com.xiaozhi.entity.Shop shop = shops.current();
            name = shop.getName();
            address = shop.getAddress();
            longitude = shop.getLongitude() == null ? null : shop.getLongitude().doubleValue();
            latitude = shop.getLatitude() == null ? null : shop.getLatitude().doubleValue();
        }
        String destination = valid(longitude, latitude) ? coordinate(longitude, latitude) : "";
        result.put("name", name);
        result.put("address", address);
        result.put("longitude", longitude);
        result.put("latitude", latitude);
        result.put("locationReady", !destination.isEmpty());
        result.put("walkingReady", !destination.isEmpty() && !key.trim().isEmpty());
        return result;
    }

    public Map<String, Object> walking(Double lng, Double lat) {
        if (!valid(lng, lat)) throw new BaseException("定位坐标无效，请重新定位");
        Map<String, Object> target = info();
        String destination = Boolean.TRUE.equals(target.get("locationReady"))
            ? coordinate(
                  ((Number) target.get("longitude")).doubleValue(),
                  ((Number) target.get("latitude")).doubleValue()
              )
            : "";
        if (destination.isEmpty()) throw new BaseException("店铺位置尚未配置，请稍后再试");
        if (key.trim().isEmpty()) throw new BaseException("步行距离服务尚未启用，请稍后再试");
        try {
            java.net.URI uri = UriComponentsBuilder.fromHttpUrl(
                "https://restapi.amap.com/v5/direction/walking"
            )
                .queryParam("key", key)
                .queryParam("origin", coordinate(lng, lat))
                .queryParam("destination", destination)
                .build()
                .encode()
                .toUri();
            JsonNode response = new ObjectMapper().readTree(http.getForObject(uri, String.class));
            if (!"1".equals(response.path("status").asText())) {
                String code = response.path("infocode").asText();
                switch (code) {
                    case "20011":
                        throw new BaseException(
                            "当前位置超出地图服务范围，请检查开发者工具模拟定位或使用真机定位"
                        );
                    case "10001":
                    case "10009":
                        throw new BaseException(
                            "地图 Key 无效或类型不匹配，请检查后端 Web 服务 Key 配置"
                        );
                    case "10002":
                    case "10041":
                        throw new BaseException("地图步行接口权限未开通或已过期，请检查高德控制台");
                    case "10003":
                    case "10004":
                    case "10044":
                        throw new BaseException("地图查询额度或频率已达限制，请稍后重试");
                    case "10005":
                        throw new BaseException("地图服务 IP 白名单不匹配，请检查高德控制台");
                    case "10007":
                        throw new BaseException("地图服务要求安全签名，请核对高德 Key 的签名设置");
                    default:
                        if (code.matches("3[0-9]{4}")) throw new BaseException(
                            "当前位置到店铺无法规划步行路线（高德错误码：" +
                                code +
                                "），请核对模拟定位、距离或校园道路通行情况"
                        );
                        throw new BaseException(
                            "步行路线查询失败（" +
                                (code.matches("[0-9]{5}") ? code : "未知错误") +
                                "），请稍后重试"
                        );
                }
            }
            JsonNode paths = response.path("route").path("paths");
            if (!paths.isArray() || paths.isEmpty()) throw new BaseException(
                "暂无可用步行路线，校园通行情况请以现场为准"
            );
            String raw = paths.get(0).path("distance").asText();
            double meters = Double.parseDouble(raw);
            if (!Double.isFinite(meters) || meters < 0) throw new IllegalStateException();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("distanceMeters", meters);
            result.put("mode", "walking");
            result.put("destination", info());
            return result;
        } catch (BaseException ex) {
            throw ex;
        } catch (Exception ex) {
            // 不传播可能包含 Key 或用户坐标的第三方异常。
            throw new BaseException("暂时无法获取步行距离，请稍后重试");
        }
    }
}
