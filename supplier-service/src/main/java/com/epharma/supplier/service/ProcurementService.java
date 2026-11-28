package com.epharma.supplier.service;

import com.epharma.supplier.dto.SupplierDtos.*;
import com.epharma.supplier.exception.ApiException;
import com.epharma.supplier.model.PurchaseOrder;
import com.epharma.supplier.model.Supplier;
import com.epharma.supplier.repository.PurchaseOrderRepository;
import com.epharma.supplier.repository.SupplierRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Service
public class ProcurementService {

    private static final String CATALOG = "http://MEDICINE-CATALOG-SERVICE/api/medicines/";
    private static final String INVENTORY_BATCHES = "http://INVENTORY-SERVICE/api/inventory/batches";

    private final SupplierRepository suppliers;
    private final PurchaseOrderRepository purchaseOrders;
    private final RestTemplate rest;

    public ProcurementService(SupplierRepository suppliers, PurchaseOrderRepository purchaseOrders, RestTemplate rest) {
        this.suppliers = suppliers;
        this.purchaseOrders = purchaseOrders;
        this.rest = rest;
    }

    public Supplier supplier(Long id) {
        return suppliers.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Supplier " + id + " not found"));
    }

    public PurchaseOrder purchaseOrder(Long id) {
        return purchaseOrders.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Purchase order " + id + " not found"));
    }

    @Transactional
    public PurchaseOrder create(CreatePurchaseOrder request) {
        Supplier supplier = supplier(request.supplierId());
        if (!supplier.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Supplier " + supplier.getName() + " is inactive");
        }
        MedicineInfo medicine = medicine(request.medicineId());

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("PO-" + System.currentTimeMillis());
        po.setSupplierId(supplier.getId());
        po.setSupplierName(supplier.getName());
        po.setMedicineId(medicine.id());
        po.setMedicineName(medicine.name());
        po.setQuantity(request.quantity());
        po.setUnitCost(request.unitCost());
        po.setTotalCost(request.unitCost().multiply(BigDecimal.valueOf(request.quantity())));
        po.setExpectedDeliveryDate(request.expectedDeliveryDate());
        return purchaseOrders.save(po);
    }

    /** Goods receipt: pushes a new batch into inventory-service, then marks the PO RECEIVED. */
    @Transactional
    public PurchaseOrder receive(Long poId, ReceiveGoods goods) {
        PurchaseOrder po = purchaseOrder(poId);
        if (po.getStatus() != PurchaseOrder.Status.CREATED) {
            throw new ApiException(HttpStatus.CONFLICT, "Purchase order is already " + po.getStatus());
        }
        String location = goods.warehouseLocation() == null ? "WH-MAIN" : goods.warehouseLocation();
        try {
            rest.postForObject(INVENTORY_BATCHES,
                    new NewBatch(po.getMedicineId(), goods.batchNumber(), po.getQuantity(), goods.expiryDate(), location),
                    Map.class);
        } catch (RestClientException | IllegalStateException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "inventory-service unavailable: " + e.getMessage());
        }
        po.setStatus(PurchaseOrder.Status.RECEIVED);
        po.setReceivedBatchNumber(goods.batchNumber());
        po.setReceivedExpiryDate(goods.expiryDate());
        po.setReceivedAt(LocalDateTime.now());
        return purchaseOrders.save(po);
    }

    @Transactional
    public PurchaseOrder cancel(Long poId) {
        PurchaseOrder po = purchaseOrder(poId);
        if (po.getStatus() != PurchaseOrder.Status.CREATED) {
            throw new ApiException(HttpStatus.CONFLICT, "Purchase order is already " + po.getStatus());
        }
        po.setStatus(PurchaseOrder.Status.CANCELLED);
        return purchaseOrders.save(po);
    }

    private MedicineInfo medicine(Long id) {
        try {
            return rest.getForObject(CATALOG + id, MedicineInfo.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Medicine " + id + " does not exist in catalog");
        } catch (RestClientException | IllegalStateException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "medicine-catalog-service unavailable: " + e.getMessage());
        }
    }
}
