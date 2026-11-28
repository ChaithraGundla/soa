package com.epharma.inventory.model;

import jakarta.persistence.*;

/** Records which batch quantities were taken for an order, so they can be released on cancellation. */
@Entity
@Table(name = "reservation")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String orderRef;
    private Long batchId;
    private Long medicineId;
    private Integer quantity;
    private boolean released;

    public Reservation() {
    }

    public Reservation(String orderRef, Long batchId, Long medicineId, Integer quantity) {
        this.orderRef = orderRef;
        this.batchId = batchId;
        this.medicineId = medicineId;
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public String getOrderRef() { return orderRef; }
    public Long getBatchId() { return batchId; }
    public Long getMedicineId() { return medicineId; }
    public Integer getQuantity() { return quantity; }
    public boolean isReleased() { return released; }
    public void setReleased(boolean released) { this.released = released; }
}
