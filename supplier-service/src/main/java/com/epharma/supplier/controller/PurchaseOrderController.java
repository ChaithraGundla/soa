package com.epharma.supplier.controller;

import com.epharma.supplier.dto.SupplierDtos.CreatePurchaseOrder;
import com.epharma.supplier.dto.SupplierDtos.ReceiveGoods;
import com.epharma.supplier.model.PurchaseOrder;
import com.epharma.supplier.repository.PurchaseOrderRepository;
import com.epharma.supplier.service.ProcurementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/purchase-orders")
public class PurchaseOrderController {

    private final ProcurementService service;
    private final PurchaseOrderRepository repository;

    public PurchaseOrderController(ProcurementService service, PurchaseOrderRepository repository) {
        this.service = service;
        this.repository = repository;
    }

    @GetMapping
    public List<PurchaseOrder> list() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public PurchaseOrder get(@PathVariable Long id) {
        return service.purchaseOrder(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseOrder create(@Valid @RequestBody CreatePurchaseOrder request) {
        return service.create(request);
    }

    /** Goods receipt - adds the delivered batch to inventory. */
    @PostMapping("/{id}/receive")
    public PurchaseOrder receive(@PathVariable Long id, @Valid @RequestBody ReceiveGoods goods) {
        return service.receive(id, goods);
    }

    @PostMapping("/{id}/cancel")
    public PurchaseOrder cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}
