package za.co.capitecbank.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import za.co.capitecbank.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Integer> {
}
