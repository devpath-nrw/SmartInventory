package org.example.inventory.product;

import jakarta.persistence.EntityManager;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ProductService {
    private final ProductRepository repository;
    private final EntityManager entityManager;

    public ProductService(ProductRepository repository, EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    public List<ProductResponse> list() {
        return repository.findAll(Sort.by("id")).stream().map(Product::toResponse).toList();
    }

    public ProductResponse get(int id) {
        return find(id).toResponse();
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        Product product = new Product(request.id(), request.name().strip(),
                request.price().setScale(2), request.quantity(), request.category(), request.minimumStock());
        try {
            // Assigned IDs require INSERT semantics. The primary key arbitrates concurrent creates.
            entityManager.persist(product);
            entityManager.flush();
        } catch (ConstraintViolationException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw new DuplicateProductException(request.id(), exception);
            }
            throw exception;
        }
        return product.toResponse();
    }

    @Transactional
    public ProductResponse update(int id, UpdateProductRequest request) {
        Product product = find(id);
        product.update(request.name().strip(), request.price().setScale(2), request.quantity(),
                request.category(), request.minimumStock());
        return product.toResponse();
    }

    @Transactional
    public void delete(int id) {
        repository.delete(find(id));
    }

    private Product find(int id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }
}
