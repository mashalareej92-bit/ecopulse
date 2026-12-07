package com.ecopulse.rainwater;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RainwaterCalculationRepository extends JpaRepository<RainwaterCalculation, Long> {

    long countByUserId(Long userId);
}
