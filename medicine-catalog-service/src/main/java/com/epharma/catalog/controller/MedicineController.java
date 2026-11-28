package com.epharma.catalog.controller;

import com.epharma.catalog.exception.NotFoundException;
import com.epharma.catalog.model.Medicine;
import com.epharma.catalog.repository.MedicineRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/medicines")
public class MedicineController {

    private final MedicineRepository repository;

    public MedicineController(MedicineRepository repository) {
        this.repository = repository;
    }

    /** GET /api/medicines?name=para  or  ?category=ANTIBIOTIC */
    @GetMapping
    public List<Medicine> list(@RequestParam(required = false) String name,
                               @RequestParam(required = false) String category) {
        if (name != null && !name.isBlank()) {
            return repository.findByNameContainingIgnoreCaseOrGenericNameContainingIgnoreCase(name, name);
        }
        if (category != null && !category.isBlank()) {
            return repository.findByCategoryIgnoreCase(category);
        }
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Medicine get(@PathVariable Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Medicine " + id + " not found"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Medicine create(@Valid @RequestBody Medicine medicine) {
        medicine.setId(null);
        return repository.save(medicine);
    }

    @PutMapping("/{id}")
    public Medicine update(@PathVariable Long id, @Valid @RequestBody Medicine medicine) {
        get(id);
        medicine.setId(id);
        return repository.save(medicine);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        repository.delete(get(id));
    }
}
