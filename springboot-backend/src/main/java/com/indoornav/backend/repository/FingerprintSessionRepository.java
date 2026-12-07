package com.indoornav.backend.repository;

import com.indoornav.backend.entity.FingerprintSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FingerprintSessionRepository extends JpaRepository<FingerprintSession, Long> {
    List<FingerprintSession> findByFloorIdOrderByCreatedAtDesc(Long floorId);
    List<FingerprintSession> findByFloorIdAndDemoOrderByCreatedAtDesc(Long floorId, boolean demo);
    Optional<FingerprintSession> findBySessionUuid(String sessionUuid);
    Optional<FingerprintSession> findByClientUploadId(String clientUploadId);
}
