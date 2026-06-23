package za.co.capitecbank.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import za.co.capitecbank.entity.CategoryRule;

import java.util.Optional;

public interface CategoryRuleRepository extends JpaRepository<CategoryRule, Integer> {

    Optional<CategoryRule> findByCategory_CategoryId(Integer categoryId);

    Optional<CategoryRule> findByCategory_CategoryCode(String categoryCode);
}
