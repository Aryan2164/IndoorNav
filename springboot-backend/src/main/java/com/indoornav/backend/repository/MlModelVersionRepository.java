package com.indoornav.backend.repository;

import com.indoornav.backend.entity.MlModelVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MlModelVersionRepository extends JpaRepository<MlModelVersion, Long> {
    List<MlModelVersion> findByFloorIdAndDatasetModeAndActiveTrue(Long floorId, String datasetMode);
    List<MlModelVersion> findByFloorIdAndDatasetModeOrderByCreatedAtDescIdDesc(Long floorId, String datasetMode);
    Optional<MlModelVersion> findByVersionTag(String versionTag);
}
