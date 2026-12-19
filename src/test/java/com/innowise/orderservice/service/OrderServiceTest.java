package com.innowise.orderservice.service;

import com.innowise.orderservice.client.UserServiceClient;
import com.innowise.orderservice.dto.OrderItemRequestDto;
import com.innowise.orderservice.dto.OrderRequestDto;
import com.innowise.orderservice.dto.OrderResponseDto;
import com.innowise.orderservice.dto.UserDto;
import com.innowise.orderservice.exception.AccessDeniedException;
import com.innowise.orderservice.exception.ResourceNotFoundException;
import com.innowise.orderservice.mapper.OrderMapper;
import com.innowise.orderservice.model.Item;
import com.innowise.orderservice.model.Order;
import com.innowise.orderservice.model.OrderItem;
import com.innowise.orderservice.repository.ItemRepository;
import com.innowise.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ItemRepository itemRepository;

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private UserServiceClient userServiceClient;

    @InjectMocks
    private OrderService orderService;

    private UserDto userDto;
    private Item item;

    @BeforeEach
    void setUp() {
        userDto = new UserDto(1L, "u@example.com", "S", "N", null, true);
        item = Item.builder().id(5L).name("item").price(new BigDecimal("10.00")).build();
    }

    @Test
    void createOrder_shouldCalculateTotalAndSave() {
        OrderRequestDto request = new OrderRequestDto(1L, "NEW", List.of(new OrderItemRequestDto(5L, 2)));
        Order order = Order.builder().userId(1L).status("NEW").orderItems(new ArrayList<>()).build();
        OrderItem orderItem = new OrderItem();
        Order saved = Order.builder().id(100L).userId(1L).status("NEW").totalPrice(new BigDecimal("20.00")).orderItems(new ArrayList<>()).build();
        OrderResponseDto response = new OrderResponseDto(100L, 1L, "NEW", new BigDecimal("20.00"), userDto, List.of());

        when(orderMapper.toEntity(request)).thenReturn(order);
        when(itemRepository.findById(5L)).thenReturn(Optional.of(item));
        when(orderMapper.toEntity(request.orderItems().get(0))).thenReturn(orderItem);
        when(orderRepository.save(order)).thenReturn(saved);
        when(userServiceClient.getUserById(1L)).thenReturn(userDto);
        when(orderMapper.toDto(saved, userDto)).thenReturn(response);

        OrderResponseDto result = orderService.createOrder(request, 1L, "ROLE_USER");

        assertNotNull(result);
        assertEquals(new BigDecimal("20.00"), order.getTotalPrice());
        assertEquals(1, order.getOrderItems().size());
        assertEquals(order, orderItem.getOrder());
        assertEquals(item, orderItem.getItem());
        verify(orderRepository).save(order);
    }

    @Test
    void createOrder_whenOtherUser_shouldThrowAccessDenied() {
        OrderRequestDto request = new OrderRequestDto(2L, "NEW", List.of(new OrderItemRequestDto(5L, 1)));

        assertThrows(AccessDeniedException.class, () -> orderService.createOrder(request, 1L, "ROLE_USER"));
    }

    @Test
    void getOrderById_shouldReturnOrder() {
        Order order = Order.builder().id(10L).userId(1L).status("NEW").totalPrice(new BigDecimal("5.00")).deleted(false).orderItems(new ArrayList<>()).build();
        OrderResponseDto response = new OrderResponseDto(10L, 1L, "NEW", new BigDecimal("5.00"), userDto, List.of());

        when(orderRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(order));
        when(userServiceClient.getUserById(1L)).thenReturn(userDto);
        when(orderMapper.toDto(order, userDto)).thenReturn(response);

        OrderResponseDto result = orderService.getOrderById(10L, 1L, "ROLE_USER");

        assertEquals(10L, result.id());
    }

    @Test
    void getOrderById_whenMissing_shouldThrowNotFound() {
        when(orderRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> orderService.getOrderById(10L, 1L, "ROLE_USER"));
    }

    @Test
    void getOrderById_whenOtherUser_shouldThrowAccessDenied() {
        Order order = Order.builder().id(10L).userId(2L).status("NEW").deleted(false).orderItems(new ArrayList<>()).build();
        when(orderRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(order));

        assertThrows(AccessDeniedException.class, () -> orderService.getOrderById(10L, 1L, "ROLE_USER"));
    }

    @Test
    void getOrders_forUser_shouldForceOwnUserId() {
        Order order = Order.builder().id(10L).userId(1L).status("NEW").totalPrice(new BigDecimal("5.00")).deleted(false).orderItems(new ArrayList<>()).build();
        Page<Order> page = new PageImpl<>(List.of(order));
        OrderResponseDto response = new OrderResponseDto(10L, 1L, "NEW", new BigDecimal("5.00"), userDto, List.of());

        when(orderRepository.findAll(any(Specification.class), any(PageRequest.class))).thenReturn(page);
        when(userServiceClient.getUserById(1L)).thenReturn(userDto);
        when(orderMapper.toDto(order, userDto)).thenReturn(response);

        Page<OrderResponseDto> result = orderService.getOrders(null, List.of("NEW"), null, null, PageRequest.of(0, 10), 1L, "ROLE_USER");

        assertEquals(1, result.getTotalElements());
    }

    @Test
    void getOrders_forUserRequestingOtherUser_shouldThrowAccessDenied() {
        assertThrows(AccessDeniedException.class,
                () -> orderService.getOrders(2L, null, null, null, PageRequest.of(0, 10), 1L, "ROLE_USER"));
    }

    @Test
    void updateOrder_shouldUpdateStatusAndItems() {
        OrderRequestDto request = new OrderRequestDto(1L, "PAID", List.of(new OrderItemRequestDto(5L, 1)));
        Order order = Order.builder().id(10L).userId(1L).status("NEW").totalPrice(new BigDecimal("1.00")).deleted(false).orderItems(new ArrayList<>()).build();
        OrderItem orderItem = new OrderItem();
        OrderResponseDto response = new OrderResponseDto(10L, 1L, "PAID", new BigDecimal("10.00"), userDto, List.of());

        when(orderRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(order));
        when(itemRepository.findById(5L)).thenReturn(Optional.of(item));
        when(orderMapper.toEntity(request.orderItems().get(0))).thenReturn(orderItem);
        when(orderRepository.save(order)).thenReturn(order);
        when(userServiceClient.getUserById(1L)).thenReturn(userDto);
        when(orderMapper.toDto(order, userDto)).thenReturn(response);

        OrderResponseDto result = orderService.updateOrder(10L, request, 1L, "ROLE_USER");

        assertEquals("PAID", order.getStatus());
        assertEquals(new BigDecimal("10.00"), order.getTotalPrice());
        assertEquals("PAID", result.status());
    }

    @Test
    void deleteOrder_shouldMarkDeleted() {
        Order order = Order.builder().id(10L).userId(1L).status("NEW").deleted(false).orderItems(new ArrayList<>()).build();
        when(orderRepository.findByIdAndDeletedFalse(10L)).thenReturn(Optional.of(order));

        orderService.deleteOrder(10L, 1L, "ROLE_USER");

        assertTrue(order.isDeleted());
    }

    @Test
    void createOrder_whenAdminForOtherUser_shouldAllow() {
        OrderRequestDto request = new OrderRequestDto(2L, "NEW", List.of(new OrderItemRequestDto(5L, 1)));
        Order order = Order.builder().userId(2L).status("NEW").orderItems(new ArrayList<>()).build();
        OrderItem orderItem = new OrderItem();
        Order saved = Order.builder().id(100L).userId(2L).status("NEW").totalPrice(new BigDecimal("10.00")).orderItems(new ArrayList<>()).build();
        UserDto otherUser = new UserDto(2L, "o@example.com", "S", "N", null, true);
        OrderResponseDto response = new OrderResponseDto(100L, 2L, "NEW", new BigDecimal("10.00"), otherUser, List.of());

        when(orderMapper.toEntity(request)).thenReturn(order);
        when(itemRepository.findById(5L)).thenReturn(Optional.of(item));
        when(orderMapper.toEntity(request.orderItems().get(0))).thenReturn(orderItem);
        when(orderRepository.save(order)).thenReturn(saved);
        when(userServiceClient.getUserById(2L)).thenReturn(otherUser);
        when(orderMapper.toDto(saved, otherUser)).thenReturn(response);

        OrderResponseDto result = orderService.createOrder(request, 1L, "ROLE_ADMIN");

        assertEquals(2L, result.userId());
    }

    @Test
    void createOrder_whenItemMissing_shouldThrowNotFound() {
        OrderRequestDto request = new OrderRequestDto(1L, "NEW", List.of(new OrderItemRequestDto(99L, 1)));
        Order order = Order.builder().userId(1L).status("NEW").orderItems(new ArrayList<>()).build();
        OrderItem orderItem = new OrderItem();

        when(orderMapper.toEntity(request)).thenReturn(order);
        when(itemRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> orderService.createOrder(request, 1L, "ROLE_USER"));
    }

    @Test
    void getOrders_forAdmin_shouldUseRequestedUserId() {
        UserDto otherUser = new UserDto(2L, "o@example.com", "S", "N", null, true);
        Order order = Order.builder().id(10L).userId(2L).status("NEW").totalPrice(new BigDecimal("5.00")).deleted(false).orderItems(new ArrayList<>()).build();
        Page<Order> page = new PageImpl<>(List.of(order));
        OrderResponseDto response = new OrderResponseDto(10L, 2L, "NEW", new BigDecimal("5.00"), otherUser, List.of());

        when(orderRepository.findAll(any(Specification.class), any(PageRequest.class))).thenReturn(page);
        when(userServiceClient.getUserById(2L)).thenReturn(otherUser);
        when(orderMapper.toDto(order, otherUser)).thenReturn(response);

        Page<OrderResponseDto> result = orderService.getOrders(2L, null, null, null, PageRequest.of(0, 10), 1L, "ROLE_ADMIN");

        assertEquals(1, result.getTotalElements());
        assertEquals(2L, result.getContent().get(0).userId());
    }

    @Test
    void getOrders_whenRolesNull_shouldTreatAsUser() {
        Order order = Order.builder().id(10L).userId(1L).status("NEW").totalPrice(new BigDecimal("5.00")).deleted(false).orderItems(new ArrayList<>()).build();
        Page<Order> page = new PageImpl<>(List.of(order));
        OrderResponseDto response = new OrderResponseDto(10L, 1L, "NEW", new BigDecimal("5.00"), userDto, List.of());

        when(orderRepository.findAll(any(Specification.class), any(PageRequest.class))).thenReturn(page);
        when(userServiceClient.getUserById(1L)).thenReturn(userDto);
        when(orderMapper.toDto(order, userDto)).thenReturn(response);

        Page<OrderResponseDto> result = orderService.getOrders(null, null, null, null, PageRequest.of(0, 10), 1L, null);

        assertEquals(1, result.getTotalElements());
    }
}
