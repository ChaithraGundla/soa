package com.epharma.catalog.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Entity
@Table(name = "medicine")
public class Medicine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    private String genericName;

    @NotBlank
    private String manufacturer;

    /** e.g. ANALGESIC, ANTIBIOTIC, ANTIDIABETIC, CARDIAC, VITAMIN */
    @NotBlank
    private String category;

    /** e.g. TABLET, CAPSULE, SYRUP, INJECTION */
    private String dosageForm;

    /** e.g. 500mg */
    private String strength;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal unitPrice;

    /** true = Schedule-H / Rx drug: an order must carry a prescription reference. */
    private boolean prescriptionRequired;

    private boolean active = true;

    public Medicine() {
    }

    public Medicine(String name, String genericName, String manufacturer, String category,
                    String dosageForm, String strength, BigDecimal unitPrice, boolean prescriptionRequired) {
        this.name = name;
        this.genericName = genericName;
        this.manufacturer = manufacturer;
        this.category = category;
        this.dosageForm = dosageForm;
        this.strength = strength;
        this.unitPrice = unitPrice;
        this.prescriptionRequired = prescriptionRequired;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGenericName() { return genericName; }
    public void setGenericName(String genericName) { this.genericName = genericName; }
    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDosageForm() { return dosageForm; }
    public void setDosageForm(String dosageForm) { this.dosageForm = dosageForm; }
    public String getStrength() { return strength; }
    public void setStrength(String strength) { this.strength = strength; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public boolean isPrescriptionRequired() { return prescriptionRequired; }
    public void setPrescriptionRequired(boolean prescriptionRequired) { this.prescriptionRequired = prescriptionRequired; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
