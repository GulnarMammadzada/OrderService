package com.example.orderservice.client;

import com.example.orderservice.dto.MenuItemDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "menu-service")
public interface MenuServiceClient {

    @GetMapping("/api/menu-items/{id}")
    MenuItemDto getMenuItem(@PathVariable("id") Long id);
}