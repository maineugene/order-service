package com.innowise.orderservice.controller;

import com.innowise.orderservice.dto.OrderRequestDto;
import com.innowise.orderservice.dto.OrderResponseDto;
import com.innowise.orderservice.dto.UserDto;
import com.innowise.orderservice.exception.AccessDeniedException;
import com.innowise.orderservice.exception.GlobalExceptionHandler;
import com.innowise.orderservice.exception.ResourceNotFoundException;
import com.innowise.orderservice.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    private MockMvc mockMvc;

    @Mock
    private OrderService orderService;

    @InjectMocks
    private OrderController orderController;

    private OrderResponseDto response;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(orderController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
        response = new OrderResponseDto(1L, 10L, "NEW", new BigDecimal("20.00"),
                new UserDto(10L, "u@example.com", "N", "S", null, true), List.of());
    }

    @Test
    void createOrder_shouldReturnCreated() throws Exception {
        when(orderService.createOrder(any(OrderRequestDto.class), eq(10L), eq("ROLE_USER"))).thenReturn(response);

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":10,"status":"NEW","orderItems":[{"itemId":1,"quantity":2}]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("NEW"));
    }

    @Test
    void getOrderById_shouldReturnOrder() throws Exception {
        when(orderService.getOrderById(1L, 10L, "ROLE_USER")).thenReturn(response);

        mockMvc.perform(get("/api/orders/1")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("u@example.com"));
    }

    @Test
    void getOrderById_whenForbidden_shouldReturn403() throws Exception {
        when(orderService.getOrderById(1L, 10L, "ROLE_USER")).thenThrow(new AccessDeniedException("denied"));

        mockMvc.perform(get("/api/orders/1")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("denied"));
    }

    @Test
    void getOrders_shouldReturnPage() throws Exception {
        Page<OrderResponseDto> page = new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1);
        when(orderService.getOrders(eq(10L), eq(List.of("NEW")), any(), any(), any(), eq(10L), eq("ROLE_USER")))
                .thenReturn(page);

        mockMvc.perform(get("/api/orders")
                        .param("userId", "10")
                        .param("statuses", "NEW")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1));
    }

    @Test
    void updateOrder_shouldReturnUpdated() throws Exception {
        OrderResponseDto updated = new OrderResponseDto(1L, 10L, "PAID", new BigDecimal("20.00"), response.user(), List.of());
        when(orderService.updateOrder(eq(1L), any(OrderRequestDto.class), eq(10L), eq("ROLE_USER"))).thenReturn(updated);

        mockMvc.perform(put("/api/orders/1")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":10,"status":"PAID","orderItems":[{"itemId":1,"quantity":2}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void deleteOrder_shouldReturnNoContent() throws Exception {
        mockMvc.perform(delete("/api/orders/1")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER"))
                .andExpect(status().isNoContent());
    }

    @Test
    void getOrderById_whenMissing_shouldReturn404() throws Exception {
        when(orderService.getOrderById(99L, 10L, "ROLE_USER")).thenThrow(new ResourceNotFoundException("Order not found"));

        mockMvc.perform(get("/api/orders/99")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order not found"));
    }

    @Test
    void createOrder_whenInvalid_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":10,"status":"","orderItems":[]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteOrder_whenMissing_shouldReturn404() throws Exception {
        doThrow(new ResourceNotFoundException("Order not found")).when(orderService).deleteOrder(99L, 10L, "ROLE_USER");

        mockMvc.perform(delete("/api/orders/99")
                        .header("X-User-Id", "10")
                        .header("X-User-Roles", "ROLE_USER"))
                .andExpect(status().isNotFound());
    }
}
