package com.indoornav.backend.repository;

import com.indoornav.backend.entity.LocationFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LocationFeedbackRepository extends JpaRepository<LocationFeedback, Long> {
    List<LocationFeedback> findByFloorIdOrderByCreatedAtDesc(Long floorId);
    List<LocationFeedback> findByStatus(String status);
    List<LocationFeedback> findByFloorIdAndStatus(Long floorId, String status);
}
