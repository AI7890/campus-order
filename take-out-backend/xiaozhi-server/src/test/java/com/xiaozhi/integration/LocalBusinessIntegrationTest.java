package com.xiaozhi.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import com.fasterxml.jackson.databind.*;
import com.xiaozhi.XiaozhiApplication;
import com.xiaozhi.properties.JwtProperties;
import com.xiaozhi.task.OrderTask;
import com.xiaozhi.task.WebSocketTask;
import com.xiaozhi.utils.JwtUtil;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

/** Explicit opt-in: uses real local MySQL/Redis. All SQL fixtures are rolled back. */
@SpringBootTest(
    classes = XiaozhiApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "logging.level.root=ERROR",
        "logging.level.com.xiaozhi=OFF",
        "logging.level.org.springframework.test=ERROR",
    }
)
@AutoConfigureMockMvc(
    print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE
)
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUS_INTEGRATION_TESTS", matches = "true")
public class LocalBusinessIntegrationTest {

    @MockBean
    OrderTask orderTask;

    @MockBean
    WebSocketTask webSocketTask;

    @org.springframework.boot.test.web.server.LocalServerPort
    int port;

    @Autowired
    JdbcTemplate db;

    @Autowired
    StringRedisTemplate redis;

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtProperties jwt;

    ObjectMapper json = new ObjectMapper();
    String userToken, adminToken, fixtureTag;
    long userId;
    List<String> failures = new ArrayList<>();

    @BeforeEach
    void fixtures() {
        String tag = "codex_test_" + UUID.randomUUID().toString().substring(0, 8);
        fixtureTag = tag;
        db.update(
            "insert into user(openid,name,create_time) values(?,?,now())",
            tag,
            "集成测试（回滚）"
        );
        userId = db.queryForObject("select id from user where openid=?", Long.class, tag);
        userToken = JwtUtil.createJWT(
            jwt.getUserSecretKey(),
            600000,
            new HashMap<>(Collections.singletonMap("userId", userId))
        );
        db.update(
            "insert into employee(username,name,password,phone,sex,id_number,status,create_time,update_time,create_user,update_user) values(?,?,?,?,?,?,1,now(),now(),1,1)",
            tag,
            "集成测试",
            DigestUtils.md5DigestAsHex("LocalTest123!".getBytes()),
            "13800000000",
            "1",
            "110101199001010000"
        );
        long employeeId = db.queryForObject(
            "select id from employee where username=?",
            Long.class,
            tag
        );
        adminToken = JwtUtil.createJWT(
            jwt.getAdminSecretKey(),
            600000,
            new HashMap<>(Collections.singletonMap("empId", employeeId))
        );
        JsonNode login = call(
            "管理员登录",
            post("/admin/employee/login").content(
                "{\"username\":\"" + tag + "\",\"password\":\"LocalTest123!\"}"
            ),
            null,
            true
        );
        if (login != null && login.path("code").asInt() == 1) adminToken = login
            .path("data")
            .path("token")
            .asText();
    }

    @org.springframework.test.context.transaction.AfterTransaction
    void verifyRollback() {
        assertEquals(
            0,
            db.queryForObject(
                "select count(*) from user where openid in (?,?)",
                Integer.class,
                fixtureTag,
                "codex_other_" + userId
            )
        );
        assertEquals(
            0,
            db.queryForObject(
                "select count(*) from employee where username=?",
                Integer.class,
                fixtureTag
            )
        );
        for (String table : Arrays.asList("address_book", "shopping_cart", "orders"))
            assertEquals(
                0,
                db.queryForObject(
                    "select count(*) from " + table + " where user_id=?",
                    Integer.class,
                    userId
                )
            );
        System.out.println("BUSINESS_CHECK PASS 测试用户员工地址购物车订单已回滚");
    }

    void check(String label, boolean ok) {
        System.out.println("BUSINESS_CHECK " + (ok ? "PASS " : "FAIL ") + label);
        if (!ok) failures.add(label);
    }

    JsonNode call(String label, MockHttpServletRequestBuilder req, String role, boolean success) {
        try {
            req.contentType("application/json");
            if ("user".equals(role)) req.header(jwt.getUserTokenName(), userToken);
            if ("admin".equals(role)) req.header(jwt.getAdminTokenName(), adminToken);
            MvcResult result = mvc.perform(req).andReturn();
            JsonNode body = json.readTree(
                result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)
            );
            boolean ok =
                result.getResponse().getStatus() == 200 &&
                body != null &&
                body.path("code").asInt() == (success ? 1 : 0);
            System.out.println(
                "BUSINESS_CHECK " +
                    (ok ? "PASS " : "FAIL ") +
                    label +
                    " HTTP=" +
                    result.getResponse().getStatus() +
                    " code=" +
                    (body == null ? "null" : body.path("code"))
            );
            if (!ok) failures.add(label + " 返回异常状态");
            return body;
        } catch (Exception ex) {
            Throwable cause = ex;
            while (cause.getCause() != null) cause = cause.getCause();
            System.out.println(
                "BUSINESS_CHECK FAIL " +
                    label +
                    " " +
                    cause.getClass().getSimpleName() +
                    " " +
                    cause.getMessage()
            );
            failures.add(label + ": " + cause.getClass().getSimpleName());
            return null;
        }
    }

    @Test
    void localBusinessFlows() throws Exception {
        String http = new org.springframework.web.client.RestTemplate().getForObject(
            "http://localhost:" + port + "/user/shop/status",
            String.class
        );
        assertEquals(1, json.readTree(http).path("code").asInt());
        System.out.println("BUSINESS_CHECK PASS 实际HTTP服务启动及店铺接口");
        assertEquals(1, db.queryForObject("select 1", Integer.class));
        assertEquals("PONG", redis.getConnectionFactory().getConnection().ping());
        for (String table : Arrays.asList(
            "category",
            "dish",
            "dish_flavor",
            "setmeal",
            "user",
            "orders"
        ))
            System.out.println(
                "DATA_COUNT " +
                    table +
                    " " +
                    db.queryForObject("select count(*) from " + table, Long.class)
            );
        JsonNode shop = call("店铺状态", get("/user/shop/status"), null, true);
        System.out.println("SHOP_STATUS " + shop.path("data").asInt());
        call("用户分类", get("/user/category/list"), "user", true);
        call("用户在售菜品", get("/user/dish/list"), "user", true);
        call(
            "用户套餐详情",
            get(
                "/user/setmeal/dish/" +
                    db.queryForObject("select id from setmeal limit 1", Long.class)
            ),
            "user",
            true
        );
        call(
            "用户套餐（带分类参数）",
            get(
                "/user/setmeal/list?categoryId=" +
                    db.queryForObject("select category_id from setmeal limit 1", Long.class)
            ),
            "user",
            true
        );
        call("用户历史订单", get("/user/order/historyOrders?page=1&pageSize=10"), "user", true);
        for (String path : Arrays.asList(
            "/admin/employee/page?page=1&pageSize=10",
            "/admin/category/page?page=1&pageSize=10",
            "/admin/dish/page?page=1&pageSize=10",
            "/admin/setmeal/page?page=1&pageSize=10",
            "/admin/order/conditionSearch?page=1&pageSize=10"
        ))
            call(path, get(path), "admin", true);
        for (String route : Arrays.asList(
            "businessData",
            "overviewOrders",
            "overviewDishes",
            "overviewSetmeals"
        ))
            call("工作台 " + route, get("/admin/workspace/" + route), "admin", true);
        String dates = "?begin=" + LocalDate.now().minusDays(7) + "&end=" + LocalDate.now();
        for (String path : Arrays.asList(
            "turnoverStatistics",
            "userStatistics",
            "ordersStatistics",
            "top10"
        ))
            call("报表 " + path, get("/admin/report/" + path + dates), "admin", true);
        call(
            "地址新增",
            post("/user/addressBook").content(
                "{\"consignee\":\"测试用户\",\"phone\":\"13800000000\",\"sex\":\"1\",\"provinceName\":\"测试省\",\"cityName\":\"测试市\",\"districtName\":\"测试区\",\"detail\":\"事务回滚测试地址\",\"label\":\"家\"}"
            ),
            "user",
            true
        );
        JsonNode addresses = call("地址列表", get("/user/addressBook/list"), "user", true);
        long addressId = addresses.path("data").path(0).path("id").asLong();
        call(
            "设置默认地址",
            put("/user/addressBook/default").content("{\"id\":" + addressId + "}"),
            "user",
            true
        );
        call("查询默认地址", get("/user/addressBook/default"), "user", true);
        String originalToken = userToken;
        db.update(
            "insert into user(openid,name,create_time) values(?,?,now())",
            "codex_other_" + userId,
            "隔离测试用户"
        );
        long otherId = db.queryForObject(
            "select id from user where openid=?",
            Long.class,
            "codex_other_" + userId
        );
        String otherToken = JwtUtil.createJWT(
            jwt.getUserSecretKey(),
            600000,
            new HashMap<>(Collections.singletonMap("userId", otherId))
        );
        userToken = otherToken;
        call("禁止读取其他用户地址", get("/user/addressBook/" + addressId), "user", false);
        userToken = originalToken;
        List<Long> dishIds = db.queryForList(
            "select id from dish where status=1 order by id limit 1",
            Long.class
        );
        if (dishIds.isEmpty()) failures.add("没有在售菜品，无法测试购物车和下单");
        else {
            long id = dishIds.get(0);
            String item = "{\"dishId\":" + id + ",\"dishFlavor\":\"\"}";
            call("购物车加菜", post("/user/shoppingCart/add").content(item), "user", true);
            call("购物车重复加菜", post("/user/shoppingCart/add").content(item), "user", true);
            JsonNode cart = call("购物车列表", get("/user/shoppingCart/list"), "user", true);
            if (cart != null && cart.path("data").path(0).path("number").asInt() != 2) failures.add(
                "购物车数量不等于2"
            );
            call("购物车减菜", post("/user/shoppingCart/sub").content(item), "user", true);
            java.math.BigDecimal price = db.queryForObject(
                "select price from dish where id=?",
                java.math.BigDecimal.class,
                id
            );
            String order =
                "{\"addressBookId\":" +
                addressId +
                ",\"payMethod\":1,\"amount\":" +
                price +
                ",\"remark\":\"事务回滚测试\",\"deliveryStatus\":1,\"packAmount\":0,\"tablewareNumber\":1,\"tablewareStatus\":1}";
            JsonNode submitted = call(
                "提交订单（回滚）",
                post("/user/order/submit").content(order),
                "user",
                true
            );
            if (submitted != null && submitted.path("code").asInt() == 1) {
                long orderId = submitted.path("data").path("id").asLong();
                call("订单详情", get("/user/order/orderDetail/" + orderId), "user", true);
                userToken = otherToken;
                call(
                    "禁止读取其他用户订单",
                    get("/user/order/orderDetail/" + orderId),
                    "user",
                    false
                );
                userToken = originalToken;
                call("取消未支付订单", put("/user/order/cancel/" + orderId), "user", true);
                call("再来一单", post("/user/order/repetition/" + orderId), "user", true);
                JsonNode paidOrder = call(
                    "第二次下单（金额校验探测）",
                    post("/user/order/submit").content(
                        order.replace("\"amount\":" + price, "\"amount\":0.01")
                    ),
                    "user",
                    true
                );
                if (paidOrder != null && paidOrder.path("code").asInt() == 1) check(
                    "服务端应校验真实订单金额",
                    paidOrder.path("data").path("orderAmount").decimalValue().compareTo(price) == 0
                );
                if (paidOrder != null && paidOrder.path("code").asInt() == 1) {
                    long paidId = paidOrder.path("data").path("id").asLong();
                    JsonNode payment = call(
                        "教学模拟支付（非真实扣款）",
                        put("/user/order/payment").content(
                            "{\"orderNumber\":\"" +
                                paidOrder.path("data").path("orderNumber").asText() +
                                "\",\"payMethod\":1}"
                        ),
                        "user",
                        true
                    );
                    check(
                        "支付返回字段应满足小程序requestPayment",
                        payment != null &&
                            payment.path("data").path("packageStr").isTextual() &&
                            !payment.path("data").path("packageStr").asText().isEmpty()
                    );
                    call(
                        "商家接单",
                        put("/admin/order/confirm").content("{\"id\":" + paidId + "}"),
                        "admin",
                        true
                    );
                    call("商家派送", put("/admin/order/delivery/" + paidId), "admin", true);
                    call("完成订单", put("/admin/order/complete/" + paidId), "admin", true);
                }
            }
            if (shop.path("data").asInt() == 1) {
                Map<String, Object> aiItem = new LinkedHashMap<>();
                aiItem.put("dishId", id);
                Map<String, String> picked = new LinkedHashMap<>();
                for (Map<String, Object> f : db.queryForList(
                    "select id,value from dish_flavor where dish_id=?",
                    id
                ))
                    picked.put(
                        f.get("id").toString(),
                        json.readTree(f.get("value").toString()).path(0).asText()
                    );
                aiItem.put("flavors", picked);
                call(
                    "AI真实菜品口味加购",
                    post("/user/ai/cart").content(json.writeValueAsString(aiItem)),
                    "user",
                    true
                );
            } else System.out.println(
                "BUSINESS_CHECK BLOCKED AI真实加购：店铺休息，未改变营业状态"
            );
            call("清空测试购物车", delete("/user/shoppingCart/clean"), "user", true);
        }
        call(
            "AI 空输入拒绝",
            post("/user/ai/chat").content("{\"message\":\"\",\"history\":[]}"),
            "user",
            false
        );
        call(
            "AI 未配置密钥提示",
            post("/user/ai/chat").content("{\"message\":\"推荐午餐\",\"history\":[]}"),
            "user",
            false
        );
        call(
            "AI 不存在菜品拒绝",
            post("/user/ai/cart").content("{\"dishId\":-1,\"flavors\":{}}"),
            "user",
            false
        );
        Long category = db.queryForObject(
            "select id from category where type=1 limit 1",
            Long.class
        );
        call(
            "新增菜品（回滚）",
            post("/admin/dish").content(
                "{\"name\":\"测试菜品_" +
                    userId +
                    "\",\"categoryId\":" +
                    category +
                    ",\"price\":10,\"image\":\"test.png\",\"description\":\"回滚测试\",\"status\":0,\"flavors\":[]}"
            ),
            "admin",
            true
        );
        String categoryName = "回滚测试分类_" + userId;
        JsonNode created = call(
            "管理端新增分类",
            post("/admin/category").content(
                "{\"type\":1,\"name\":\"" + categoryName + "\",\"sort\":99}"
            ),
            "admin",
            true
        );
        if (created != null && created.path("code").asInt() == 1) {
            long cid = db.queryForObject(
                "select id from category where name=?",
                Long.class,
                categoryName
            );
            call(
                "管理端修改分类",
                put("/admin/category").content(
                    "{\"id\":" + cid + ",\"type\":1,\"name\":\"" + categoryName + "\",\"sort\":98}"
                ),
                "admin",
                true
            );
            call("管理端启用分类", post("/admin/category/status/1?id=" + cid), "admin", true);
            call("管理端禁用分类", post("/admin/category/status/0?id=" + cid), "admin", true);
            call("管理端删除分类", delete("/admin/category?id=" + cid), "admin", true);
        }
        db.update(
            "insert into dish(name,category_id,price,image,status,create_time,update_time,create_user,update_user) values(?,?,10,'test.png',0,now(),now(),1,1)",
            "回滚菜品_" + userId,
            category
        );
        long testDish = db.queryForObject(
            "select id from dish where name=?",
            Long.class,
            "回滚菜品_" + userId
        );
        call("管理端菜品详情", get("/admin/dish/" + testDish), "admin", true);
        call(
            "管理端修改菜品",
            put("/admin/dish").content(
                "{\"id\":" +
                    testDish +
                    ",\"name\":\"回滚菜品_" +
                    userId +
                    "\",\"categoryId\":" +
                    category +
                    ",\"price\":12,\"image\":\"test.png\",\"status\":0,\"flavors\":[]}"
            ),
            "admin",
            true
        );
        call("管理端删除停售菜品", delete("/admin/dish?ids=" + testDish), "admin", true);
        assertTrue(failures.isEmpty(), String.join("; ", failures));
    }
}
