package za.co.capitecbank.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import za.co.capitecbank.entity.UserProfile;

import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

    Optional<UserProfile> findByCustomer_CustomerIdAndCategory_CategoryId(
            Long customerId, Integer categoryId);
}
