package com.epharma.supplier.config;

import com.epharma.supplier.model.Supplier;
import com.epharma.supplier.repository.SupplierRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DataSeeder implements CommandLineRunner {

    private final SupplierRepository repository;

    public DataSeeder(SupplierRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) return;
        repository.saveAll(List.of(
                new Supplier("MedPlus Distributors", "DL-KA-2021-0451", "orders@medplus-dist.example", "080-4000-1111", "Bengaluru", 5),
                new Supplier("Sun Pharma Wholesale", "DL-MH-2019-1188", "supply@sunwholesale.example", "022-6100-2222", "Mumbai", 4),
                new Supplier("Apollo Supply Chain", "DL-TN-2020-0773", "procure@apollo-sc.example", "044-2800-3333", "Chennai", 4)
        ));
    }
}
