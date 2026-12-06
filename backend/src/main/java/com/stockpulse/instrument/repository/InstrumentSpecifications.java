package com.stockpulse.instrument.repository;

import com.stockpulse.instrument.domain.Instrument;
import com.stockpulse.instrument.domain.InstrumentType;
import com.stockpulse.instrument.domain.ListingStatus;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class InstrumentSpecifications {

    private InstrumentSpecifications() {
    }

    public static Specification<Instrument> withFilters(
            String q, String exchange, InstrumentType type, String sector) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ListingStatus.ACTIVE));
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase() + "%";
                List<Predicate> textMatches = new ArrayList<>();
                textMatches.add(cb.like(cb.lower(root.get("name")), pattern));
                textMatches.add(cb.like(cb.lower(root.get("company").get("name")), pattern));
                textMatches.add(cb.like(cb.lower(root.get("company").get("isin")), pattern));
                predicates.add(cb.or(textMatches.toArray(Predicate[]::new)));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("instrumentType"), type));
            }
            if (sector != null && !sector.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("company").get("sector")),
                        sector.trim().toLowerCase()));
            }
            if (exchange != null && !exchange.isBlank()) {
                var listings = root.get("listings");
                query.distinct(true);
                predicates.add(cb.equal(listings.get("exchange").get("code"),
                        exchange.trim().toUpperCase()));
                predicates.add(cb.equal(listings.get("status"), ListingStatus.ACTIVE));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
