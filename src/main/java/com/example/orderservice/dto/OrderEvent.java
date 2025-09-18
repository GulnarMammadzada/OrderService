package com.example.orderservice.dto;

import com.example.orderservice.entity.OrderStatus;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderEvent {
    private String eventType; // ORDER_CREATED, ORDER_UPDATED
    private Long orderId;
    private String customerName;
    private BigDecimal totalAmount;
    private OrderStatus status;
}