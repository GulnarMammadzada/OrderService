package com.example.orderservice.dto;


import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MenuItemEvent {
    private String eventType;
    private Long menuItemId;
    private String name;
    private BigDecimal price;
    private Boolean available;
}