package com.xiaozhi.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.xiaozhi.XiaozhiApplication;
import com.xiaozhi.task.OrderTask;
import com.xiaozhi.task.WebSocketTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(
    classes = XiaozhiApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = { "logging.level.root=ERROR", "logging.level.com.xiaozhi=OFF" }
)
@EnabledIfEnvironmentVariable(named = "XIAOZHI_MIGRATION_TEST", matches = "true")
class BrandMigrationTest {

    @MockBean
    OrderTask orderTask;

    @MockBean
    WebSocketTask webSocketTask;

    @Autowired
    JdbcTemplate db;

    @Test
    void renamedApplicationConnectsToMigratedDatabase() {
        assertEquals("xiaozhi_take_out", db.queryForObject("select database()", String.class));
        assertTrue(db.queryForObject("select count(*) from dish", Integer.class) > 0);
    }
}
