package com.example.orderservice.serviceTest;

import com.example.orderservice.client.MenuServiceClient;
import com.example.orderservice.dto.CreateOrderRequest;
import com.example.orderservice.dto.MenuItemDto;
import com.example.orderservice.dto.OrderItemRequest;
import com.example.orderservice.entity.Order;
import com.example.orderservice.entity.OrderStatus;
import com.example.orderservice.repository.OrderItemRepository;
import com.example.orderservice.repository.OrderRepository;
import com.example.orderservice.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private MenuServiceClient menuServiceClient;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private OrderService orderService;

    private CreateOrderRequest testOrderRequest;
    private MenuItemDto testMenuItem;
    private Order testOrder;

    @BeforeEach
    void setUp() {
        testMenuItem = new MenuItemDto();
        testMenuItem.setId(1L);
        testMenuItem.setName("Test Pizza");
        testMenuItem.setPrice(BigDecimal.valueOf(15.99));
        testMenuItem.setAvailable(true);

        OrderItemRequest itemRequest = new OrderItemRequest();
        itemRequest.setMenuItemId(1L);
        itemRequest.setQuantity(2);

        testOrderRequest = new CreateOrderRequest();
        testOrderRequest.setCustomerName("John Doe");
        testOrderRequest.setCustomerPhone("+994501234567");
        testOrderRequest.setItems(Arrays.asList(itemRequest));

        testOrder = new Order();
        testOrder.setId(1L);
        testOrder.setCustomerName("John Doe");
        testOrder.setStatus(OrderStatus.PENDING);
        testOrder.setTotalAmount(BigDecimal.valueOf(31.98));
    }

    @Test
    void createOrder_ShouldCreateOrderSuccessfully() {
        // Given
        when(orderRepository.save(any(Order.class))).thenReturn(testOrder);
        when(menuServiceClient.getMenuItem(1L)).thenReturn(testMenuItem);

        // When
        Order result = orderService.createOrder(testOrderRequest);

        // Then
        assertNotNull(result);
        assertEquals("John Doe", result.getCustomerName());
        assertEquals(OrderStatus.PENDING, result.getStatus());
        verify(orderRepository, times(2)).save(any(Order.class));
        verify(kafkaTemplate).send(eq("order-events"), any());
    }

    @Test
    void getOrderById_WhenExists_ShouldReturnOrder() {
        // Given
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));

        // When
        Optional<Order> result = orderService.getOrderById(1L);

        // Then
        assertTrue(result.isPresent());
        assertEquals(testOrder, result.get());
    }

    @Test
    void updateOrderStatus_ShouldUpdateAndSendEvent() {
        // Given
        when(orderRepository.findById(1L)).thenReturn(Optional.of(testOrder));
        when(orderRepository.save(any(Order.class))).thenReturn(testOrder);

        // When
        Order result = orderService.updateOrderStatus(1L, OrderStatus.CONFIRMED);

        // Then
        assertEquals(OrderStatus.CONFIRMED, testOrder.getStatus());
        verify(orderRepository).save(testOrder);
        verify(kafkaTemplate).send(eq("order-events"), any());
    }

    @Test
    void getMenuItemFallback_ShouldReturnFallbackItem() {
        // When
        MenuItemDto fallback = orderService.getMenuItemFallback(1L, new Exception("Service unavailable"));

        // Then
        assertNotNull(fallback);
        assertEquals(1L, fallback.getId());
        assertEquals("Menu item not available", fallback.getName());
        assertEquals(BigDecimal.ZERO, fallback.getPrice());
        assertFalse(fallback.getAvailable());
    }
}