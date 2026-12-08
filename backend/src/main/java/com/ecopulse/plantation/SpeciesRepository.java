package com.ecopulse.plantation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SpeciesRepository extends JpaRepository<Species, Long> {

    @Query("""
            select s from Species s join s.suitability u
            where u.region = :region and u.season = :season
            order by s.commonName""")
    List<Species> findSuitable(@Param("region") Region region, @Param("season") Season season);
}
