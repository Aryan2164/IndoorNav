package com.indoornav.backend.repository;

import com.indoornav.backend.entity.Floor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface FloorRepository extends JpaRepository<Floor, Long> {
    List<Floor> findByBuildingIdOrderByFloorNumberAsc(Long buildingId);
    List<Floor> findByBuildingIdAndDemoOrderByFloorNumberAsc(Long buildingId, boolean demo);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select floor from Floor floor where floor.id = :id")
    Optional<Floor> lockForModelManagement(Long id);

    Optional<Floor> findByBuildingIdAndFloorNumber(Long buildingId, int floorNumber);
}
