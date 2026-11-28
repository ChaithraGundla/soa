package com.epharma.supplier.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "purchase_order")
public class PurchaseOrder {

    public enum Status { CREATED, RECEIVED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String poNumber;

    private Long supplierId;
    private String supplierName;
    private Long medicineId;
    private String medicineName;
    private Integer quantity;
    private BigDecimal unitCost;
    private BigDecimal totalCost;
    private LocalDate expectedDeliveryDate;

    @Enumerated(EnumType.STRING)
    private Status status = Status.CREATED;

    /** Filled on goods receipt. */
    private String receivedBatchNumber;
    private LocalDate receivedExpiryDate;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime receivedAt;

    public Long getId() { return id; }
    public String getPoNumber() { return poNumber; }
    public void setPoNumber(String poNumber) { this.poNumber = poNumber; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public Long getMedicineId() { return medicineId; }
    public void setMedicineId(Long medicineId) { this.medicineId = medicineId; }
    public String getMedicineName() { return medicineName; }
    public void setMedicineName(String medicineName) { this.medicineName = medicineName; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = totalCost; }
    public LocalDate getExpectedDeliveryDate() { return expectedDeliveryDate; }
    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) { this.expectedDeliveryDate = expectedDeliveryDate; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getReceivedBatchNumber() { return receivedBatchNumber; }
    public void setReceivedBatchNumber(String receivedBatchNumber) { this.receivedBatchNumber = receivedBatchNumber; }
    public LocalDate getReceivedExpiryDate() { return receivedExpiryDate; }
    public void setReceivedExpiryDate(LocalDate receivedExpiryDate) { this.receivedExpiryDate = receivedExpiryDate; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }
}
