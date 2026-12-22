package com.project.currency_tracker_api.repo;

import com.project.currency_tracker_api.entity.ConversionHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConversionHistoryRepository extends JpaRepository<ConversionHistory, Long> {

    // Automatically generates: SELECT * FROM conversion_history ORDER BY created_at DESC
    List<ConversionHistory> findAllByOrderByCreatedAtDesc();
}