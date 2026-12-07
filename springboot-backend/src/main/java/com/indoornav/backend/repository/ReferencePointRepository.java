package com.indoornav.backend.repository;

import com.indoornav.backend.entity.ReferencePoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferencePointRepository extends JpaRepository<ReferencePoint, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ReferencePoint p where p.id = :id")
    Optional<ReferencePoint> findForUpload(Long id);

    List<ReferencePoint> findByFloorId(Long floorId);
    List<ReferencePoint> findByFloorIdAndActiveTrue(Long floorId);
    List<ReferencePoint> findByFloorIdAndDemo(Long floorId, boolean demo);
    List<ReferencePoint> findByFloorIdAndDemoAndActiveTrue(Long floorId, boolean demo);
    Optional<ReferencePoint> findByFloorIdAndPointCode(Long floorId, String pointCode);
    long countByFloorId(Long floorId);
}
