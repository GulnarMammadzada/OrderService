package com.example.orderservice.service;

import com.example.orderservice.client.MenuServiceClient;
import com.example.orderservice.dto.*;
import com.example.orderservice.entity.Order;
import com.example.orderservice.entity.OrderItem;
import com.example.orderservice.entity.OrderStatus;
import com.example.orderservice.repository.OrderItemRepository;
import com.example.orderservice.repository.OrderRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final MenuServiceClient menuServiceClient;
    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;
    private static final String ORDER_TOPIC = "order-events";

    public Order createOrder(CreateOrderRequest request) {
        Order order = new Order();
        order.setCustomerName(request.getCustomerName());
        order.setCustomerPhone(request.getCustomerPhone());
        order.setCustomerEmail(request.getCustomerEmail());
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(BigDecimal.ZERO);

        Order savedOrder = orderRepository.save(order);

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderItemRequest itemRequest : request.getItems()) {
            MenuItemDto menuItem = getMenuItemWithCircuitBreaker(itemRequest.getMenuItemId());

            if (menuItem != null && menuItem.getAvailable()) {
                OrderItem orderItem = new OrderItem();
                orderItem.setOrder(savedOrder);
                orderItem.setMenuItemId(menuItem.getId());
                orderItem.setMenuItemName(menuItem.getName());
                orderItem.setUnitPrice(menuItem.getPrice());
                orderItem.setQuantity(itemRequest.getQuantity());
                orderItem.setSubtotal(menuItem.getPrice().multiply(BigDecimal.valueOf(itemRequest.getQuantity())));

                orderItemRepository.save(orderItem);
                totalAmount = totalAmount.add(orderItem.getSubtotal());
            }
        }

        savedOrder.setTotalAmount(totalAmount);
        savedOrder = orderRepository.save(savedOrder);

        OrderEvent event = new OrderEvent(
                "ORDER_CREATED",
                savedOrder.getId(),
                savedOrder.getCustomerName(),
                savedOrder.getTotalAmount(),
                savedOrder.getStatus()
        );
        kafkaTemplate.send(ORDER_TOPIC, event);

        return savedOrder;
    }

    public List<OrderResponseDto> getAllOrdersDto() {
        List<Order> orders = orderRepository.findAll();
        return orders.stream()
                .map(this::convertToOrderResponseDto)
                .collect(Collectors.toList());
    }

    public Optional<OrderDetailResponseDto> getOrderWithDetailsDto(Long id) {
        return orderRepository.findById(id)
                .map(this::convertToOrderDetailResponseDto);
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    public Optional<Order> getOrderById(Long id) {
        return orderRepository.findById(id);
    }

    public List<OrderResponseDto> getOrdersByStatusDto(OrderStatus status) {
        List<Order> orders = orderRepository.findByStatus(status);
        return orders.stream()
                .map(this::convertToOrderResponseDto)
                .collect(Collectors.toList());
    }

    public List<Order> getOrdersByStatus(OrderStatus status) {
        return orderRepository.findByStatus(status);
    }

    public Order updateOrderStatus(Long id, OrderStatus status) {
        return orderRepository.findById(id)
                .map(order -> {
                    order.setStatus(status);
                    Order updated = orderRepository.save(order);

                    OrderEvent event = new OrderEvent(
                            "ORDER_UPDATED",
                            updated.getId(),
                            updated.getCustomerName(),
                            updated.getTotalAmount(),
                            updated.getStatus()
                    );
                    kafkaTemplate.send(ORDER_TOPIC, event);

                    return updated;
                })
                .orElseThrow(() -> new RuntimeException("Order not found with id: " + id));
    }

    @CircuitBreaker(name = "menu-service", fallbackMethod = "getMenuItemFallback")
    public MenuItemDto getMenuItemWithCircuitBreaker(Long menuItemId) {
        return menuServiceClient.getMenuItem(menuItemId);
    }

    public MenuItemDto getMenuItemFallback(Long menuItemId, Exception ex) {
        log.warn("Menu service is not available. Using fallback for menuItemId: {}", menuItemId);
        MenuItemDto fallbackItem = new MenuItemDto();
        fallbackItem.setId(menuItemId);
        fallbackItem.setName("Menu item not available");
        fallbackItem.setPrice(BigDecimal.ZERO);
        fallbackItem.setAvailable(false);
        return fallbackItem;
    }

    private OrderResponseDto convertToOrderResponseDto(Order order) {
        return new OrderResponseDto(
                order.getId(),
                order.getCustomerName(),
                order.getCustomerPhone(),
                order.getCustomerEmail(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    private OrderDetailResponseDto convertToOrderDetailResponseDto(Order order) {
        List<OrderItem> orderItems = orderItemRepository.findByOrderId(order.getId());
        List<OrderItemResponseDto> orderItemDtos = orderItems.stream()
                .map(this::convertToOrderItemResponseDto)
                .collect(Collectors.toList());

        return new OrderDetailResponseDto(
                order.getId(),
                order.getCustomerName(),
                order.getCustomerPhone(),
                order.getCustomerEmail(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                orderItemDtos
        );
    }

    private OrderItemResponseDto convertToOrderItemResponseDto(OrderItem orderItem) {
        return new OrderItemResponseDto(
                orderItem.getId(),
                orderItem.getMenuItemId(),
                orderItem.getMenuItemName(),
                orderItem.getUnitPrice(),
                orderItem.getQuantity(),
                orderItem.getSubtotal()
        );
    }

    public OrderResponseDto updateOrderStatusDto(Long id, OrderStatus status) {
        return orderRepository.findById(id)
                .map(order -> {
                    order.setStatus(status);
                    Order updated = orderRepository.save(order);

                    OrderEvent event = new OrderEvent(
                            "ORDER_UPDATED",
                            updated.getId(),
                            updated.getCustomerName(),
                            updated.getTotalAmount(),
                            updated.getStatus()
                    );
                    kafkaTemplate.send(ORDER_TOPIC, event);

                    return convertToOrderResponseDto(updated);
                })
                .orElseThrow(() -> new RuntimeException("Order not found with id: " + id));
    }
}