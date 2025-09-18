package com.example.orderservice.service;


import com.example.orderservice.dto.MenuItemEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class MenuEventListener {

    @KafkaListener(topics = "menu-events", groupId = "order-service-group")
    public void handleMenuEvent(MenuItemEvent event) {
        log.info("Received menu event: {}", event);

        switch (event.getEventType()) {
            case "DELETED":
                log.info("Menu item {} has been deleted", event.getMenuItemId());
                break;
            case "UPDATED":
                log.info("Menu item {} has been updated", event.getMenuItemId());
                break;
            case "CREATED":
                log.info("New menu item {} has been created", event.getMenuItemId());
                break;
        }
    }
}