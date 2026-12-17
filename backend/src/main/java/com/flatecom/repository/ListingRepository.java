package com.flatecom.repository;

import com.flatecom.model.Listing;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ListingRepository extends JpaRepository<Listing, Long>, JpaSpecificationExecutor<Listing> {

    Page<Listing> findBySoldFalse(Pageable pageable);

    List<Listing> findByBrokerIdAndSoldFalse(Long brokerId);

    List<Listing> findTop12BySoldFalseOrderByCreatedAtDesc();

    @Modifying
    @Query("update Listing l set l.views = l.views + 1 where l.id = :id")
    void incrementViews(@Param("id") Long id);

    @Query("select count(l) from Listing l where l.brokerId = :brokerId and l.sold = true")
    long countSoldByBroker(@Param("brokerId") Long brokerId);

    @Query("select count(l) from Listing l where l.brokerId = :brokerId")
    long countTotalByBroker(@Param("brokerId") Long brokerId);

    @Query("select distinct l.location from Listing l where l.sold = false")
    List<String> findDistinctLocations();
}
