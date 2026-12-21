package com.microservices.ecomorderservice.services;

import com.microservices.ecomorderservice.client.InventoryClient;
import com.microservices.ecomorderservice.dto.Inventory;
import com.microservices.ecomorderservice.exception.MyCustomException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

@Service
@SuppressWarnings("removal")
public class OrderService {

    private final RestTemplate restTemplate;
    private final RestClient restClient;
    private final InventoryClient inventoryClient;
    private final InventoryService inventoryService;

    public OrderService(RestTemplate restTemplate, RestClient restClient, InventoryClient inventoryClient, InventoryService inventoryService) {
        this.restTemplate = restTemplate;
        this.restClient = restClient;
        this.inventoryClient = inventoryClient;
        this.inventoryService = inventoryService;
    }



    public String placeOrder(Long productId){

        Inventory inventory = inventoryService.getInventory(productId);
        int quantity = inventory.getQuantity();
        updateInventory(inventory);

        return  quantity>0?
                "Order Placed Successfully":
                "Product Out Of Stock";
    }

    private void updateInventory(Inventory inventory){
        inventory.setQuantity(inventory.getQuantity() - 1);
        inventoryClient.updateInventory(inventory);

//        restClient.put()
//                .uri("http://localhost:8082/inventory")
//                .body(inventory)
//                .retrieve()
//                .toBodilessEntity();
    }
}
