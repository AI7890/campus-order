package com.xiaozhi.multishop;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import com.fasterxml.jackson.databind.*;
import com.xiaozhi.XiaozhiApplication;
import com.xiaozhi.properties.JwtProperties;
import com.xiaozhi.task.OrderTask;
import com.xiaozhi.task.WebSocketTask;
import com.xiaozhi.utils.JwtUtil;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;

@SpringBootTest(
    classes = XiaozhiApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = { "logging.level.root=ERROR", "logging.level.com.xiaozhi=OFF" }
)
@AutoConfigureMockMvc(
    print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE
)
@Transactional
@EnabledIfEnvironmentVariable(named = "MULTISHOP_TESTS", matches = "true")
class MultiShopIntegrationTest {

    @MockBean
    OrderTask orderTask;

    @MockBean
    WebSocketTask websocketTask;

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("redisTemplate")
    org.springframework.data.redis.core.RedisTemplate redis;

    @AfterEach
    void removeTestCaches() {
        for (long shop : new long[] { a, b }) {
            java.util.Set keys = redis.keys("xiaozhi:dish:" + shop + ":*");
            if (keys != null && !keys.isEmpty()) redis.delete(keys);
        }
    }

    @Autowired
    JdbcTemplate db;

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtProperties jwt;

    ObjectMapper json = new ObjectMapper();
    long a, b, ca, cb, da, dbDish, user, address, merchantA;
    String developer, ma, mb, ut, tag;

    String token(boolean admin, long id) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(admin ? "empId" : "userId", id);
        if (admin) claims.put(
            "pwdv",
            com.xiaozhi.security.PasswordHash.stamp(
                db.queryForObject("select password from employee where id=?", String.class, id)
            )
        );
        return JwtUtil.createJWT(
            admin ? jwt.getAdminSecretKey() : jwt.getUserSecretKey(),
            600000,
            claims
        );
    }

    long id(String table, String field, String value) {
        return db.queryForObject(
            "select id from " + table + " where " + field + "=?",
            Long.class,
            value
        );
    }

    @BeforeEach
    void setup() {
        tag = "mt_" + UUID.randomUUID().toString().substring(0, 8);
        for (String suffix : Arrays.asList("a", "b"))
            db.update(
                "insert into shop(name,address,longitude,latitude,status) values(?,?,116.397000,39.908000,1)",
                tag + suffix,
                "测试地址"
            );
        a = id("shop", "name", tag + "a");
        b = id("shop", "name", tag + "b");
        for (long shop : new long[] { a, b }) {
            db.update(
                "insert into employee(username,name,password,phone,sex,id_number,status,role,shop_id) values(?,?,?,'','','',1,'MERCHANT',?)",
                tag + shop,
                "测试商户",
                DigestUtils.md5DigestAsHex("TestLocal123!".getBytes()),
                shop
            );
            db.update(
                "insert into category(shop_id,type,name,sort,status) values(?,1,?,0,1)",
                shop,
                tag
            );
        }
        merchantA = id("employee", "username", tag + a);
        ma = token(true, merchantA);
        mb = token(true, id("employee", "username", tag + b));
        developer = token(
            true,
            db.queryForObject(
                "select id from employee where role='DEVELOPER' and status=1 limit 1",
                Long.class
            )
        );
        ca = db.queryForObject(
            "select id from category where shop_id=? and name=?",
            Long.class,
            a,
            tag
        );
        cb = db.queryForObject(
            "select id from category where shop_id=? and name=?",
            Long.class,
            b,
            tag
        );
        db.update(
            "insert into dish(shop_id,category_id,name,price,status) values(?,?,?,11,1)",
            a,
            ca,
            tag
        );
        db.update(
            "insert into dish(shop_id,category_id,name,price,status) values(?,?,?,22,1)",
            b,
            cb,
            tag
        );
        da = db.queryForObject(
            "select id from dish where shop_id=? and name=?",
            Long.class,
            a,
            tag
        );
        dbDish = db.queryForObject(
            "select id from dish where shop_id=? and name=?",
            Long.class,
            b,
            tag
        );
        db.update("insert into user(openid,name,create_time) values(?,?,now())", tag, "测试用户");
        user = id("user", "openid", tag);
        ut = token(false, user);
        db.update(
            "insert into address_book(user_id,consignee,phone,sex,detail,is_default) values(?,'测试','13800000000','1','测试地址',1)",
            user
        );
        address = db.queryForObject(
            "select id from address_book where user_id=? limit 1",
            Long.class,
            user
        );
    }

    JsonNode call(
        MockHttpServletRequestBuilder req,
        String token,
        Long shop,
        boolean admin,
        int http
    ) throws Exception {
        if (token != null) req.header(admin ? "token" : "authentication", token);
        if (shop != null) req.header("X-Shop-Id", shop);
        MvcResult r = mvc.perform(req.contentType("application/json")).andReturn();
        assertEquals(http, r.getResponse().getStatus(), r.getResponse().getContentAsString());
        String body = r.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return body.isEmpty() ? json.createObjectNode() : json.readTree(body);
    }

    JsonNode ok(MockHttpServletRequestBuilder r, String t, Long shop, boolean admin)
        throws Exception {
        JsonNode n = call(r, t, shop, admin, 200);
        assertEquals(1, n.path("code").asInt(), n.toString());
        return n.path("data");
    }

    @org.springframework.test.context.transaction.AfterTransaction
    void verifyRollback() {
        assertEquals(
            0,
            db.queryForObject(
                "select count(*) from shop where name like ?",
                Integer.class,
                tag + "%"
            )
        );
        assertEquals(
            0,
            db.queryForObject(
                "select count(*) from employee where username like ?",
                Integer.class,
                tag + "%"
            )
        );
    }

    @Test
    void passwordUpgradeAndRevocation() throws Exception {
        JsonNode login = ok(
            post("/admin/employee/login").content(
                "{\"username\":\"" + tag + a + "\",\"password\":\"TestLocal123!\"}"
            ),
            null,
            null,
            true
        );
        String t = login.path("token").asText();
        assertTrue(
            db
                .queryForObject("select password from employee where id=?", String.class, merchantA)
                .startsWith("pbkdf2$")
        );
        ok(get("/admin/session"), t, null, true);
        ok(post("/admin/employee/logout"), t, null, true);
        call(get("/admin/session"), t, null, true, 401);
        String fresh = token(true, merchantA);
        ok(
            put("/admin/session/password").content(
                "{\"oldPassword\":\"TestLocal123!\",\"newPassword\":\"Changed123!\"}"
            ),
            fresh,
            null,
            true
        );
        call(get("/admin/session"), fresh, null, true, 401);
        ok(post("/user/user/logout"), ut, null, false);
        call(get("/user/shops"), ut, null, false, 401);
    }

    @Test
    void allOrdersOnlyReturnsCurrentUsersOrdersAcrossShops() throws Exception {
        call(get("/user/all-orders"), null, null, false, 401);
        for (long shop : new long[] { a, b }) {
            ok(
                post("/user/shoppingCart/add").content(
                    "{\"dishId\":" + (shop == a ? da : dbDish) + "}"
                ),
                ut,
                shop,
                false
            );
            ok(
                post("/user/order/submit").content(
                    "{\"addressBookId\":" +
                        address +
                        ",\"amount\":1,\"packAmount\":0,\"payMethod\":1}"
                ),
                ut,
                shop,
                false
            );
        }
        JsonNode data = ok(get("/user/all-orders"), ut, null, false);
        assertEquals(2, data.path("total").asInt());
        assertEquals(2, data.path("records").size());
        assertFalse(data.path("records").get(0).path("items").isEmpty());
        db.update("update shop set deleted=1 where id=?", b);
        assertEquals(2, ok(get("/user/all-orders"), ut, null, false).path("total").asInt());
        db.update(
            "insert into user(openid,name,create_time) values(?, '另一用户',now())",
            tag + "other"
        );
        String other = token(false, id("user", "openid", tag + "other"));
        assertEquals(
            0,
            ok(get("/user/all-orders?userId=" + user), other, null, false)
                .path("total")
                .asInt()
        );
        call(get("/user/all-orders?page=0"), ut, null, false, 400);
    }

    @Test
    void bannerUsesCurrentShopPhotoWhenImageOmitted() throws Exception {
        db.update("update shop set image=? where id=?", "https://example.com/shop.jpg", a);
        String body =
            "{\"title\":\"默认图片测试\",\"shopId\":" + a + ",\"enabled\":1,\"sortOrder\":0}";
        ok(post("/admin/shops/banners").content(body), developer, null, true);
        long bid = db.queryForObject("select id from shop_banner where shop_id=?", Long.class, a);
        assertEquals(
            "",
            db.queryForObject("select image from shop_banner where id=?", String.class, bid)
        );
        JsonNode found = null;
        for (JsonNode n : ok(get("/user/banners"), ut, null, false))
            if (n.path("id").asLong() == bid) found = n;
        assertNotNull(found);
        assertEquals("https://example.com/shop.jpg", found.path("image").asText());
        db.update("update shop set image=? where id=?", "https://example.com/new-shop.jpg", a);
        for (JsonNode n : ok(get("/user/banners"), ut, null, false))
            if (n.path("id").asLong() == bid) assertEquals(
                "https://example.com/new-shop.jpg",
                n.path("image").asText()
            );
        String custom = body.replace(
            "{",
            "{\"id\":" + bid + ",\"image\":\"https://example.com/custom.jpg\","
        );
        ok(post("/admin/shops/banners").content(custom), developer, null, true);
        for (JsonNode n : ok(get("/user/banners"), ut, null, false))
            if (n.path("id").asLong() == bid) assertEquals(
                "https://example.com/custom.jpg",
                n.path("image").asText()
            );
    }

    @Test
    void promotionPermissionsOrderingAndDeletedTargets() throws Exception {
        call(get("/user/banners"), null, null, false, 401);
        call(get("/admin/shops/banners"), ma, a, true, 403);
        call(put("/admin/shops/display-order").content("[]"), ma, a, true, 403);
        String banner =
            "{\"title\":\"测试广告\",\"image\":\"https://example.com/banner.png\",\"shopId\":" +
            a +
            ",\"enabled\":1,\"sortOrder\":0}";
        call(post("/admin/shops/banners").content(banner), ma, a, true, 403);
        ok(post("/admin/shops/banners").content(banner), developer, null, true);
        long bid = db.queryForObject("select id from shop_banner where shop_id=?", Long.class, a);
        call(delete("/admin/shops/banners/" + bid), ma, a, true, 403);
        JsonNode publicList = ok(get("/user/banners"), ut, null, false);
        assertTrue(publicList.toString().contains("测试广告"));
        db.update("update shop_banner set enabled=0 where id=?", bid);
        assertFalse(ok(get("/user/banners"), ut, null, false).toString().contains("测试广告"));
        db.update("update shop_banner set enabled=1 where id=?", bid);
        db.update("update shop set deleted=1 where id=?", a);
        assertFalse(ok(get("/user/banners"), ut, null, false).toString().contains("测试广告"));
        call(post("/admin/shops/banners").content(banner), developer, null, true, 400);
        db.update("update shop set deleted=0 where id=?", a);
        List<Long> ids = db.queryForList(
            "select id from shop where deleted=0 order by id",
            Long.class
        );
        ids.remove(b);
        ids.add(0, b);
        ok(
            put("/admin/shops/display-order").content(json.writeValueAsString(ids)),
            developer,
            null,
            true
        );
        assertEquals(b, ok(get("/user/shops"), ut, null, false).get(0).path("id").asLong());
        call(
            put("/admin/shops/display-order").content("[" + a + "," + a + "]"),
            developer,
            null,
            true,
            409
        );
        ok(delete("/admin/shops/banners/" + bid), developer, null, true);
    }

    @Test
    void loginDirectoryAndHeaderForgery() throws Exception {
        call(get("/user/shops"), null, null, false, 401);
        assertTrue(ok(get("/user/shops"), ut, null, false).isArray());
        JsonNode login = ok(
            post("/admin/employee/login").content(
                "{\"username\":\"" + tag + a + "\",\"password\":\"TestLocal123!\"}"
            ),
            null,
            null,
            true
        );
        ma = token(true, merchantA);
        assertEquals("MERCHANT", login.path("role").asText());
        assertEquals(a, login.path("shopId").asLong());
        assertEquals(1, ok(get("/admin/session"), ma, null, true).path("shops").size());
        call(get("/admin/dish/page?page=1&pageSize=10"), ma, b, true, 403);
        call(get("/admin/shops"), ma, a, true, 403);
        call(post("/admin/employee").content("{}"), ma, a, true, 403);
        JsonNode menu = ok(get("/admin/dish/page?page=1&pageSize=10"), ma, null, true);
        assertEquals(1, menu.path("total").asInt());
        assertEquals(da, menu.path("records").get(0).path("id").asLong());
        db.update("update employee set status=0 where id=?", merchantA);
        call(get("/admin/session"), ma, null, true, 401);
    }

    @Test
    void merchantCatalogWriteAndForeignAssociations() throws Exception {
        String dish =
            "{\"name\":\"新增菜\",\"categoryId\":" +
            ca +
            ",\"price\":9,\"status\":1,\"flavors\":[]}";
        ok(post("/admin/dish").content(dish), ma, a, true);
        JsonNode foreign = call(
            post("/admin/dish").content(dish.replace(String.valueOf(ca), String.valueOf(cb))),
            ma,
            a,
            true,
            200
        );
        assertEquals(0, foreign.path("code").asInt());
        foreign = call(
            put("/admin/dish").content(
                "{\"id\":" + dbDish + ",\"name\":\"篡改\",\"price\":1,\"flavors\":[]}"
            ),
            ma,
            a,
            true,
            200
        );
        assertEquals(0, foreign.path("code").asInt());
        assertEquals(
            tag,
            db.queryForObject("select name from dish where id=?", String.class, dbDish)
        );
        ok(
            post("/admin/category?name=新增分类&type=1&sort=1").content(
                "{\"name\":\"新增分类\",\"type\":1,\"sort\":1}"
            ),
            ma,
            a,
            true
        );
        assertEquals(0, ok(get("/user/dish/list?categoryId=" + cb), ut, a, false).size());
    }

    @Test
    void cartsOrdersAndUserOwnership() throws Exception {
        ok(post("/user/shoppingCart/add").content("{\"dishId\":" + da + "}"), ut, a, false);
        ok(post("/user/shoppingCart/add").content("{\"dishId\":" + dbDish + "}"), ut, b, false);
        assertEquals(1, ok(get("/user/shoppingCart/list"), ut, a, false).size());
        assertEquals(1, ok(get("/user/shoppingCart/list"), ut, b, false).size());
        assertEquals(
            0,
            call(
                post("/user/shoppingCart/add").content("{\"dishId\":" + dbDish + "}"),
                ut,
                a,
                false,
                200
            )
                .path("code")
                .asInt()
        );
        JsonNode order = ok(
            post("/user/order/submit").content(
                "{\"addressBookId\":" +
                    address +
                    ",\"amount\":0.01,\"packAmount\":0,\"payMethod\":1}"
            ),
            ut,
            a,
            false
        );
        long oid = order.path("id").asLong();
        assertEquals(12, order.path("orderAmount").asDouble());
        assertEquals(
            a,
            db.queryForObject("select shop_id from orders where id=?", Long.class, oid)
        );
        db.update("insert into user(openid,name) values(?,?)", tag + "other", "另一用户");
        String other = token(false, id("user", "openid", tag + "other"));
        assertEquals(
            0,
            call(get("/user/order/orderDetail/" + oid), other, a, false, 200)
                .path("code")
                .asInt()
        );
        assertEquals(
            0,
            call(post("/user/order/repetition/" + oid), other, a, false, 200)
                .path("code")
                .asInt()
        );
        assertEquals(0, ok(get("/user/shoppingCart/list"), ut, a, false).size());
        assertEquals(1, ok(get("/user/shoppingCart/list"), ut, b, false).size());
        assertEquals(
            0,
            ok(get("/admin/order/conditionSearch?page=1&pageSize=10"), mb, b, true)
                .path("total")
                .asInt()
        );
        assertEquals(
            0,
            call(delete("/admin/shops/" + a), developer, null, true, 200)
                .path("code")
                .asInt()
        );
        db.update("update orders set status=6 where id=?", oid);
        ok(delete("/admin/shops/" + a), developer, null, true);
        call(get("/admin/session"), ma, null, true, 401);
        assertEquals(
            1,
            db.queryForObject("select count(*) from orders where id=?", Integer.class, oid)
        );
    }

    @Test
    void developerCreateShopMerchantAndLocation() throws Exception {
        String name = tag + "new";
        ok(
            post("/admin/shops").content(
                "{\"name\":\"" +
                    name +
                    "\",\"address\":\"新店地址\",\"longitude\":118.55,\"latitude\":31.67,\"status\":1}"
            ),
            developer,
            null,
            true
        );
        long shop = id("shop", "name", name);
        ok(
            post("/admin/shops/" + shop + "/merchants").content(
                "{\"username\":\"" + name + "\",\"name\":\"商户\",\"password\":\"TestLocal123!\"}"
            ),
            developer,
            null,
            true
        );
        assertEquals(
            shop,
            db.queryForObject("select shop_id from employee where username=?", Long.class, name)
        );
        JsonNode info = ok(get("/user/shop/location"), ut, shop, false);
        assertEquals("新店地址", info.path("address").asText());
        assertEquals(0, ok(get("/user/dish/list"), ut, shop, false).size());
        ok(delete("/admin/shops/" + shop), developer, null, true);
    }

    @Test
    void setmealRelationsAreIsolated() throws Exception {
        String valid =
            "{\"categoryId\":" +
            ca +
            ",\"name\":\"测试套餐\",\"price\":20,\"status\":1,\"setmealDishes\":[{\"dishId\":" +
            da +
            ",\"name\":\"测试菜\",\"price\":11,\"copies\":1}]}";
        ok(post("/admin/setmeal").content(valid), ma, a, true);
        long meal = db.queryForObject(
            "select id from setmeal where shop_id=? and name='测试套餐'",
            Long.class,
            a
        );
        assertEquals(1, ok(get("/user/setmeal/dish/" + meal), ut, a, false).size());
        assertEquals(0, ok(get("/user/setmeal/dish/" + meal), ut, b, false).size());
        String invalid = valid
            .replace("测试套餐", "跨店套餐")
            .replace("\"dishId\":" + da, "\"dishId\":" + dbDish);
        assertEquals(
            0,
            call(post("/admin/setmeal").content(invalid), ma, a, true, 200).path("code").asInt()
        );
        assertEquals(
            0,
            db.queryForObject(
                "select count(*) from setmeal where shop_id=? and name='跨店套餐'",
                Integer.class,
                a
            )
        );
    }

    @Test
    void statisticsScoped() throws Exception {
        for (String endpoint : Arrays.asList(
            "businessData",
            "overviewOrders",
            "overviewDishes",
            "overviewSetmeals"
        ))
            ok(get("/admin/workspace/" + endpoint), ma, a, true);
        for (String endpoint : Arrays.asList(
            "turnoverStatistics",
            "userStatistics",
            "ordersStatistics",
            "top10"
        ))
            ok(get("/admin/report/" + endpoint + "?begin=2026-10-01&end=2026-10-06"), ma, a, true);
    }
}
