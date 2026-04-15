package com.xiaozhi.multishop;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.xiaozhi.context.BaseContext;
import java.util.Collections;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class ShopManagementControllerTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final ShopManagementController controller = new ShopManagementController(jdbc);

    @AfterEach
    void clear() {
        BaseContext.removeCurrentId();
    }

    private void developer() {
        BaseContext.setCurrentId(1L);
        when(
            jdbc.queryForList("select role from employee where id=? and status=1", String.class, 1L)
        ).thenReturn(Collections.singletonList("DEVELOPER"));
    }

    @Test
    void anonymousCannotReadShops() {
        assertEquals(
            401,
            assertThrows(ResponseStatusException.class, controller::list).getRawStatusCode()
        );
        verifyNoInteractions(jdbc);
    }

    @Test
    void merchantCannotDeleteShopEvenHisOwn() {
        BaseContext.setCurrentId(2L);
        when(
            jdbc.queryForList("select role from employee where id=? and status=1", String.class, 2L)
        ).thenReturn(Collections.singletonList("MERCHANT"));
        assertEquals(
            403,
            assertThrows(ResponseStatusException.class, () ->
                controller.delete(2L)
            ).getRawStatusCode()
        );
        verify(jdbc, never()).update(anyString(), anyLong());
    }

    @Test
    void disabledDeveloperIsRejected() {
        BaseContext.setCurrentId(1L);
        when(
            jdbc.queryForList("select role from employee where id=? and status=1", String.class, 1L)
        ).thenReturn(Collections.emptyList());
        assertEquals(
            403,
            assertThrows(ResponseStatusException.class, controller::list).getRawStatusCode()
        );
    }

    @Test
    void activeOrdersPreventDeletion() {
        developer();
        when(
            jdbc.queryForList(
                "select id from shop where id=? and deleted=0 for update",
                Long.class,
                3L
            )
        ).thenReturn(Collections.singletonList(3L));
        when(
            jdbc.queryForObject(
                "select count(*) from orders where shop_id=? and status in (1,2,3,4)",
                Integer.class,
                3L
            )
        ).thenReturn(1);
        assertEquals(0, controller.delete(3L).getCode());
        verify(jdbc, never()).update("update shop set deleted=1,status=0 where id=?", 3L);
    }
}
