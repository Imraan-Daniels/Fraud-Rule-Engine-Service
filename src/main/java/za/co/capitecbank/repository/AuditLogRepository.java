package za.co.capitecbank.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import za.co.capitecbank.entity.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
