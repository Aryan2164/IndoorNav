package com.indoornav.backend.repository;

import com.indoornav.backend.entity.FingerprintReading;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FingerprintReadingRepository extends JpaRepository<FingerprintReading, Long> {
    List<FingerprintReading> findByReferencePointId(Long referencePointId);
    long countByReferencePointId(Long referencePointId);

    @Query("""
            select r from FingerprintReading r join fetch r.referencePoint p join fetch r.session s
            where p.floor.id = :floorId and r.demo = :demo and r.verified = true
                and s.floorId = :floorId and s.demo = :demo and s.status = 'VERIFIED'
                and exists (select c.id from CollectedScan c where c.id = r.scanUuid and c.session = s)
            """)
    List<FingerprintReading> findVerifiedIndependentScans(Long floorId, boolean demo);
    List<FingerprintReading> findBySessionId(Long sessionId);

    @Query("""
            select r from FingerprintReading r join fetch r.session s join fetch r.referencePoint p
            where (:buildingId is null or s.buildingId = :buildingId)
                and (:floorId is null or s.floorId = :floorId)
                and (:demo is null or r.demo = :demo)
                and (:verifiedOnly = false or (r.verified = true and s.status = 'VERIFIED'))
            order by s.id, r.timestampMillis, r.id
            """)
    List<FingerprintReading> findForExport(Long buildingId, Long floorId, Boolean demo, boolean verifiedOnly);

    @Query("SELECT r FROM FingerprintReading r JOIN r.referencePoint p WHERE p.floor.id = :floorId")
    List<FingerprintReading> findByFloorId(@Param("floorId") Long floorId);

    @Query("SELECT r FROM FingerprintReading r JOIN r.referencePoint p WHERE p.floor.id = :floorId AND r.demo = :demo")
    List<FingerprintReading> findByFloorIdAndDemo(@Param("floorId") Long floorId, @Param("demo") boolean demo);

    @Query("SELECT r FROM FingerprintReading r JOIN r.referencePoint p WHERE p.floor.id = :floorId AND r.demo = :demo AND r.verified = true")
    List<FingerprintReading> findByFloorIdAndDemoAndVerifiedTrue(@Param("floorId") Long floorId, @Param("demo") boolean demo);
}
