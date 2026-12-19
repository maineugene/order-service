package com.innowise.orderservice.service;

import com.innowise.orderservice.client.UserServiceClient;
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
import com.innowise.orderservice.repository.specification.OrderSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ItemRepository itemRepository;
    private final OrderMapper orderMapper;
    private final UserServiceClient userServiceClient;

    @Transactional
    public OrderResponseDto createOrder(OrderRequestDto dto, Long currentUserId, String roles) {
        if (!isAdmin(roles) && !dto.userId().equals(currentUserId)) {
            throw new AccessDeniedException("You don't have permission to create order for this user");
        }

        Order order = orderMapper.toEntity(dto);
        order.setUserId(dto.userId());
        order.setStatus(dto.status());
        order.setDeleted(false);
        order.setOrderItems(new ArrayList<>());
        applyItems(order, dto);
        Order saved = orderRepository.save(order);
        return enrichWithUser(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponseDto getOrderById(Long id, Long currentUserId, String roles) {
        Order order = orderRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        checkAccess(order.getUserId(), currentUserId, roles);
        return enrichWithUser(order);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponseDto> getOrders(Long userId, List<String> statuses, Instant from, Instant to,
                                            Pageable pageable, Long currentUserId, String roles) {
        Long effectiveUserId = isAdmin(roles) ? userId : currentUserId;
        if (!isAdmin(roles) && userId != null && !userId.equals(currentUserId)) {
            throw new AccessDeniedException("You don't have permission to view orders for user ID: " + userId);
        }

        Specification<Order> spec = Specification.where(OrderSpecification.notDeleted())
                .and(OrderSpecification.hasUserId(effectiveUserId))
                .and(OrderSpecification.hasStatuses(statuses))
                .and(OrderSpecification.createdBetween(from, to));

        return orderRepository.findAll(spec, pageable).map(this::enrichWithUser);
    }

    @Transactional
    public OrderResponseDto updateOrder(Long id, OrderRequestDto dto, Long currentUserId, String roles) {
        Order order = orderRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        checkAccess(order.getUserId(), currentUserId, roles);

        if (!isAdmin(roles) && !dto.userId().equals(order.getUserId())) {
            throw new AccessDeniedException("You don't have permission to change order owner");
        }

        order.setStatus(dto.status());
        if (order.getOrderItems() == null) {
            order.setOrderItems(new ArrayList<>());
        } else {
            order.getOrderItems().clear();
        }
        applyItems(order, dto);
        Order saved = orderRepository.save(order);
        return enrichWithUser(saved);
    }

    @Transactional
    public void deleteOrder(Long id, Long currentUserId, String roles) {
        Order order = orderRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        checkAccess(order.getUserId(), currentUserId, roles);
        order.setDeleted(true);
    }

    private void applyItems(Order order, OrderRequestDto dto) {
        BigDecimal total = BigDecimal.ZERO;
        for (var itemDto : dto.orderItems()) {
            Item item = itemRepository.findById(itemDto.itemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Item not found: " + itemDto.itemId()));
            OrderItem orderItem = orderMapper.toEntity(itemDto);
            orderItem.setOrder(order);
            orderItem.setItem(item);
            orderItem.setQuantity(itemDto.quantity());
            order.getOrderItems().add(orderItem);
            total = total.add(item.getPrice().multiply(BigDecimal.valueOf(itemDto.quantity())));
        }
        order.setTotalPrice(total);
    }

    private OrderResponseDto enrichWithUser(Order order) {
        UserDto user = userServiceClient.getUserById(order.getUserId());
        return orderMapper.toDto(order, user);
    }

    private void checkAccess(Long ownerId, Long currentUserId, String roles) {
        if (!isAdmin(roles) && !ownerId.equals(currentUserId)) {
            throw new AccessDeniedException("You don't have permission to access this order");
        }
    }

    private boolean isAdmin(String roles) {
        if (roles == null || roles.isBlank()) {
            return false;
        }
        return Arrays.stream(roles.split(","))
                .map(String::trim)
                .anyMatch(role -> role.equalsIgnoreCase("ADMIN") || role.equalsIgnoreCase("ROLE_ADMIN"));
    }
}
