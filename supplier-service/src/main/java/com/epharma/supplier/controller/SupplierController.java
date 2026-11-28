package com.epharma.supplier.controller;

import com.epharma.supplier.model.PurchaseOrder;
import com.epharma.supplier.model.Supplier;
import com.epharma.supplier.repository.PurchaseOrderRepository;
import com.epharma.supplier.repository.SupplierRepository;
import com.epharma.supplier.service.ProcurementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final SupplierRepository suppliers;
    private final PurchaseOrderRepository purchaseOrders;
    private final ProcurementService service;

    public SupplierController(SupplierRepository suppliers, PurchaseOrderRepository purchaseOrders, ProcurementService service) {
        this.suppliers = suppliers;
        this.purchaseOrders = purchaseOrders;
        this.service = service;
    }

    @GetMapping
    public List<Supplier> list() {
        return suppliers.findAll();
    }

    @GetMapping("/{id}")
    public Supplier get(@PathVariable Long id) {
        return service.supplier(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Supplier create(@Valid @RequestBody Supplier supplier) {
        supplier.setId(null);
        return suppliers.save(supplier);
    }

    @PutMapping("/{id}")
    public Supplier update(@PathVariable Long id, @Valid @RequestBody Supplier supplier) {
        service.supplier(id);
        supplier.setId(id);
        return suppliers.save(supplier);
    }

    @GetMapping("/{id}/purchase-orders")
    public List<PurchaseOrder> purchaseOrdersOf(@PathVariable Long id) {
        service.supplier(id);
        return purchaseOrders.findBySupplierId(id);
    }
}
