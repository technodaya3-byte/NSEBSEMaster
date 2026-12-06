package com.stockpulse.admin.repository;

import com.stockpulse.admin.domain.IngestionLog;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngestionLogRepository extends JpaRepository<IngestionLog, UUID> {
}
