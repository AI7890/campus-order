package com.xiaozhi.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.context.ShopContext;
import com.xiaozhi.entity.Orders;
import com.xiaozhi.mapper.OrdersMapper;
import com.xiaozhi.service.impl.OrdersServiceImpl;
import com.xiaozhi.websocket.WebSocketServer;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

class PaymentOwnershipTest {

    OrdersServiceImpl service;
    OrdersMapper mapper;
    JdbcTemplate jdbc;

    @BeforeEach
    void setup() {
        service = new OrdersServiceImpl();
        mapper = mock(OrdersMapper.class);
        jdbc = mock(JdbcTemplate.class);
        ReflectionTestUtils.setField(service, "ordersMapper", mapper);
        ReflectionTestUtils.setField(service, "jdbc", jdbc);
        ReflectionTestUtils.setField(service, "paymentSafety", mock(PaymentSafety.class));
        ReflectionTestUtils.setField(service, "webSocketServer", mock(WebSocketServer.class));
        BaseContext.setCurrentId(10L);
        ShopContext.setCurrentId(1L);
    }

    @AfterEach
    void clear() {
        BaseContext.removeCurrentId();
        ShopContext.clear();
    }

    @Test
    void anotherUsersOrderCannotBePaid() {
        when(mapper.getByNumber("test")).thenReturn(
            Orders.builder().id(1L).userId(11L).status(1).payStatus(0).build()
        );
        assertThrows(RuntimeException.class, () -> service.paySuccess("test"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void alreadyPaidOrCancelledOrdersCannotBePaidAgain() {
        for (int status : new int[] { 2, 3, 4, 5, 6 }) {
            when(mapper.getByNumber("test")).thenReturn(
                Orders.builder().id(1L).userId(10L).status(status).payStatus(1).build()
            );
            assertThrows(RuntimeException.class, () -> service.paySuccess("test"));
        }
        verifyNoInteractions(jdbc);
    }
}
