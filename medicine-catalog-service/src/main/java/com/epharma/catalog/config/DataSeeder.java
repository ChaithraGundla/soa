package com.epharma.catalog.config;

import com.epharma.catalog.model.Medicine;
import com.epharma.catalog.repository.MedicineRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Seeds sample medicines (ids 1..6) so the platform can be demoed immediately. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final MedicineRepository repository;

    public DataSeeder(MedicineRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) return;
        repository.saveAll(List.of(
                new Medicine("Dolo 650", "Paracetamol", "Micro Labs", "ANALGESIC", "TABLET", "650mg", new BigDecimal("2.10"), false),
                new Medicine("Augmentin 625", "Amoxicillin + Clavulanic Acid", "GSK", "ANTIBIOTIC", "TABLET", "625mg", new BigDecimal("22.50"), true),
                new Medicine("Glycomet 500", "Metformin", "USV", "ANTIDIABETIC", "TABLET", "500mg", new BigDecimal("1.80"), true),
                new Medicine("Cetzine", "Cetirizine", "Dr. Reddy's", "ANTIHISTAMINE", "TABLET", "10mg", new BigDecimal("1.50"), false),
                new Medicine("Becosules", "Vitamin B-Complex", "Pfizer", "VITAMIN", "CAPSULE", "-", new BigDecimal("2.40"), false),
                new Medicine("Atorva 10", "Atorvastatin", "Zydus", "CARDIAC", "TABLET", "10mg", new BigDecimal("6.75"), true)
        ));
    }
}
