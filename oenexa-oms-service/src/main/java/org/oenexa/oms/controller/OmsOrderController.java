package org.oenexa.oms.controller;

import jakarta.validation.Valid;
import org.oenexa.oms.dto.CancelOrderResponse;
import org.oenexa.oms.dto.CreateOrderRequest;
import org.oenexa.oms.dto.OrderResponseDto;
import org.oenexa.oms.entity.OmsOrderStatus;
import org.oenexa.oms.service.OmsOrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OmsOrderController {

    private final OmsOrderService omsService;

    public OmsOrderController(OmsOrderService omsService) {
        this.omsService = omsService;
    }

    @PostMapping
    public ResponseEntity<OrderResponseDto> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        OrderResponseDto response = omsService.createOrder(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponseDto> getOrder(@PathVariable String orderId) {
        return ResponseEntity.ok(omsService.getOrder(orderId));
    }

    @GetMapping("/client/{clientOrderId}")
    public ResponseEntity<OrderResponseDto> getOrderByClientOrderId(@PathVariable String clientOrderId) {
        return ResponseEntity.ok(omsService.getOrderByClientOrderId(clientOrderId));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<OrderResponseDto>> getOrdersByUser(
            @PathVariable String userId,
            @RequestParam(required = false) OmsOrderStatus status) {
        return ResponseEntity.ok(omsService.getOrdersByUser(userId, status));
    }

    @DeleteMapping("/{orderId}")
    public ResponseEntity<CancelOrderResponse> cancelOrder(
            @PathVariable String orderId,
            @RequestParam String userId) {
        return ResponseEntity.ok(omsService.cancelOrder(orderId, userId));
    }
}
