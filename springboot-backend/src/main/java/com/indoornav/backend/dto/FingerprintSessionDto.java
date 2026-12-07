package com.indoornav.backend.dto;

import com.indoornav.backend.entity.FingerprintSession;
import java.time.LocalDateTime;

public record FingerprintSessionDto(
        Long id, String sessionUuid, String clientUploadId, Long buildingId, Long floorId, Long referencePointId,
        String collectorName, String deviceModel, String notes, int sampleCount, String status,
        boolean demo, LocalDateTime createdAt
) {
    public static FingerprintSessionDto from(FingerprintSession session) {
        return new FingerprintSessionDto(session.getId(), session.getSessionUuid(), session.getClientUploadId(),
                session.getBuildingId(), session.getFloorId(), session.getReferencePoint().getId(),
                session.getCollectorName(), session.getDeviceModel(), session.getNotes(), session.getSampleCount(),
                session.getStatus(), session.isDemo(), session.getCreatedAt());
    }
}
