package com.indoornav.backend.repository;

import com.indoornav.backend.entity.WifiAccessPoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WifiAccessPointRepository extends JpaRepository<WifiAccessPoint, Long> {
    Optional<WifiAccessPoint> findByBssidIgnoreCaseAndDemo(String bssid, boolean demo);
    List<WifiAccessPoint> findByFloorId(Long floorId);
}
