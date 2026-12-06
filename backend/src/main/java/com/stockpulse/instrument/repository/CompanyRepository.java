package com.stockpulse.instrument.repository;

import com.stockpulse.instrument.domain.Company;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, UUID> {

    Optional<Company> findByIsin(String isin);
}
