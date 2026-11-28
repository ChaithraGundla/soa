package com.epharma.order.controller;

import com.epharma.order.dto.OrderDtos.CreateOrderRequest;
import com.epharma.order.model.OrderStatus;
import com.epharma.order.model.PharmaOrder;
import com.epharma.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PharmaOrder place(@Valid @RequestBody CreateOrderRequest request) {
        return service.place(request);
    }

    /** GET /api/orders  |  ?status=CONFIRMED  |  ?customer=Ravi */
    @GetMapping
    public List<PharmaOrder> list(@RequestParam(required = false) OrderStatus status,
                                  @RequestParam(required = false) String customer) {
        return service.list(status, customer);
    }

    @GetMapping("/{orderNumber}")
    public PharmaOrder get(@PathVariable String orderNumber) {
        return service.get(orderNumber);
    }

    /** PATCH /api/orders/ORD-1234/status?value=PACKED */
    @PatchMapping("/{orderNumber}/status")
    public PharmaOrder updateStatus(@PathVariable String orderNumber, @RequestParam("value") OrderStatus status) {
        return service.updateStatus(orderNumber, status);
    }

    @PostMapping("/{orderNumber}/cancel")
    public PharmaOrder cancel(@PathVariable String orderNumber) {
        return service.cancel(orderNumber);
    }
}
