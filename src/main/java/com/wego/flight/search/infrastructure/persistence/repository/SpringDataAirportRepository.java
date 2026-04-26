package com.wego.flight.search.infrastructure.persistence.repository;

import com.wego.flight.search.infrastructure.persistence.entity.AirportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SpringDataAirportRepository extends JpaRepository<AirportEntity, String> {
}
