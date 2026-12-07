package com.indoornav.backend.service;

import com.indoornav.backend.dto.FingerprintUploadRequest;
import com.indoornav.backend.dto.WifiScanReadingDto;
import com.indoornav.backend.entity.*;
import com.indoornav.backend.exception.ResourceNotFoundException;
import com.indoornav.backend.exception.ValidationException;
import com.indoornav.backend.exception.ConflictException;
import com.indoornav.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Service
@Transactional
public class FingerprintService {

    private final FingerprintSessionRepository sessionRepository;
    private final FingerprintReadingRepository readingRepository;
    private final ReferencePointRepository referencePointRepository;
    private final WifiAccessPointRepository wapRepository;
    private final CollectedScanRepository scanRepository;

    public FingerprintService(
            FingerprintSessionRepository sessionRepository,
            FingerprintReadingRepository readingRepository,
            ReferencePointRepository referencePointRepository,
            WifiAccessPointRepository wapRepository,
            CollectedScanRepository scanRepository
    ) {
        this.sessionRepository = sessionRepository;
        this.readingRepository = readingRepository;
        this.referencePointRepository = referencePointRepository;
        this.wapRepository = wapRepository;
        this.scanRepository = scanRepository;
    }

    public FingerprintSession uploadFingerprints(FingerprintUploadRequest request) {
        ReferencePoint refPoint = referencePointRepository.findForUpload(request.getReferencePointId())
                .orElseThrow(() -> new ResourceNotFoundException("Reference point not found: " + request.getReferencePointId()));
        Optional<FingerprintSession> existing = sessionRepository.findByClientUploadId(request.getClientUploadId());
        if (existing.isPresent()) {
            FingerprintSession session = existing.get();
            if (!session.getFloorId().equals(request.getFloorId()) || !session.getBuildingId().equals(request.getBuildingId())
                    || !session.getReferencePoint().getId().equals(request.getReferencePointId())
                    || session.isDemo() != request.isDemo()) {
                throw new ConflictException("Upload ID is already associated with a different collection scope.");
            }
            return session;
        }
        if (!refPoint.isActive()) throw new ValidationException("Reference point is inactive.");

        Floor floor = refPoint.getFloor();
        if (!floor.getId().equals(request.getFloorId())) {
            throw new ValidationException("Reference point " + refPoint.getId() + " does not belong to floor " + request.getFloorId());
        }
        if (!floor.getBuilding().getId().equals(request.getBuildingId())) {
            throw new ValidationException("Floor " + floor.getId() + " does not belong to building " + request.getBuildingId());
        }
        if (request.isDemo() != refPoint.isDemo() || request.isDemo() != floor.isDemo()
                || request.isDemo() != floor.getBuilding().isDemo()) {
            throw new ValidationException("Mode mismatch: cannot mix demo and real fingerprint data.");
        }

        Map<String, Long> timestamps = new LinkedHashMap<>();
        Map<String, Set<String>> accessPoints = new HashMap<>();
        long now = System.currentTimeMillis();
        for (WifiScanReadingDto reading : request.getReadings()) {
            String scanId = reading.getScanUuid();
            long timestamp = reading.getTimestampMillis();
            if (scanId == null || !scanId.matches("[A-Za-z0-9_-]{1,64}") || timestamp <= 0 || timestamp > now + 300_000) {
                throw new ValidationException("Every observation requires a valid scan ID and scan timestamp.");
            }
            Long prior = timestamps.putIfAbsent(scanId, timestamp);
            if (prior != null && prior != timestamp) {
                throw new ValidationException("A scan must have one shared timestamp.");
            }
            if (reading.getObservedAtMillis() != null && (reading.getObservedAtMillis() <= 0
                    || reading.getObservedAtMillis() > timestamp)) {
                throw new ValidationException("AP observation time must be at or before scan time.");
            }
            if (!accessPoints.computeIfAbsent(scanId, key -> new HashSet<>()).add(normalizedBssid(reading))) {
                throw new ValidationException("Duplicate access point in scan " + scanId);
            }
        }
        if (!scanRepository.findAllById(timestamps.keySet()).isEmpty()) {
            throw new ConflictException("One or more scan IDs have already been uploaded.");
        }

        FingerprintSession session = new FingerprintSession();
        session.setSessionUuid(UUID.randomUUID().toString());
        if (request.getClientUploadId() != null && !request.getClientUploadId().isBlank()) {
            session.setClientUploadId(request.getClientUploadId());
        }
        session.setBuildingId(request.getBuildingId());
        session.setFloorId(request.getFloorId());
        session.setReferencePoint(refPoint);
        session.setCollectorName(request.getCollectorName() != null ? request.getCollectorName() : "Surveyor");
        session.setDeviceModel(request.getDeviceModel() != null ? request.getDeviceModel() : "Android Device");
        session.setNotes(request.getNotes());
        session.setSampleCount(timestamps.size());
        session.setStatus("COMPLETED");
        session.setDemo(request.isDemo());

        session = sessionRepository.save(session);

        List<CollectedScan> scans = new ArrayList<>();
        for (var entry : timestamps.entrySet()) {
            scans.add(new CollectedScan(entry.getKey(), session, entry.getValue()));
        }
        // Persist rather than merge: a concurrent upload of the same scan must fail the primary key.
        scanRepository.saveAllAndFlush(scans);
        List<FingerprintReading> readingEntities = new ArrayList<>();
        for (WifiScanReadingDto scan : request.getReadings()) {
            String normalizedBssid = normalizedBssid(scan);
            long ts = scan.getTimestampMillis();

            FingerprintReading r = new FingerprintReading();
            r.setSession(session);
            r.setReferencePoint(refPoint);
            r.setBssid(normalizedBssid);
            r.setRssi(scan.getRssi());
            r.setFrequencyMhz(scan.getFrequencyMhz());
            r.setTimestampMillis(ts);
            r.setScanUuid(scan.getScanUuid());
            r.setSsid(scan.getSsid());
            r.setObservedAtMillis(scan.getObservedAtMillis());
            r.setMeasuredAt(LocalDateTime.ofInstant(Instant.ofEpochMilli(ts), ZoneId.systemDefault()));
            r.setUploadedAt(LocalDateTime.now());
            // Never auto-verify untrusted uploads
            r.setVerified(false);
            r.setDemo(request.isDemo());
            readingEntities.add(r);

            // Catalog new AP if not seen before
            Optional<WifiAccessPoint> existingWap = wapRepository.findByBssidIgnoreCaseAndDemo(normalizedBssid, request.isDemo());
            if (existingWap.isEmpty()) {
                WifiAccessPoint wap = new WifiAccessPoint();
                wap.setBssid(normalizedBssid);
                wap.setSsid(scan.getSsid());
                wap.setFrequencyMhz(scan.getFrequencyMhz());
                wap.setBuildingId(request.getBuildingId());
                wap.setFloorId(request.getFloorId());
                wap.setDemo(request.isDemo());
                wap.setLastSeenAt(LocalDateTime.now());
                wapRepository.save(wap);
            }
        }

        readingRepository.saveAll(readingEntities);
        return session;
    }

    private String normalizedBssid(WifiScanReadingDto reading) {
        return reading.getBssid().replace('-', ':').toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public List<FingerprintSession> getSessions(Long floorId, Boolean isDemo) {
        if (isDemo != null) {
            return sessionRepository.findByFloorIdAndDemoOrderByCreatedAtDesc(floorId, isDemo);
        }
        return sessionRepository.findByFloorIdOrderByCreatedAtDesc(floorId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStats(Long floorId, Boolean isDemo) {
        List<FingerprintSession> sessions = getSessions(floorId, isDemo);
        boolean demoFlag = isDemo != null && isDemo;
        List<FingerprintReading> readings = (isDemo != null)
                ? readingRepository.findByFloorIdAndDemo(floorId, demoFlag)
                : readingRepository.findByFloorId(floorId);
        long verifiedCount = readings.stream().filter(FingerprintReading::isVerified).count();
        long uniqueScans = readings.stream().map(FingerprintReading::getScanUuid).distinct().count();
        long coveredPoints = readings.stream().map(r -> r.getReferencePoint().getId()).distinct().count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("floorId", floorId);
        stats.put("sessionsCount", sessions.size());
        stats.put("totalReadings", readings.size());
        stats.put("verifiedReadings", verifiedCount);
        stats.put("uniqueScans", uniqueScans);
        stats.put("coveredReferencePoints", coveredPoints);
        return stats;
    }

    public FingerprintSession verifySession(Long sessionId) {
        FingerprintSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Fingerprint session not found: " + sessionId));
        session.setStatus("VERIFIED");
        List<FingerprintReading> readings = readingRepository.findBySessionId(sessionId);
        readings.forEach(r -> r.setVerified(true));
        readingRepository.saveAll(readings);
        return sessionRepository.save(session);
    }

    public FingerprintSession rejectSession(Long sessionId) {
        FingerprintSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Fingerprint session not found: " + sessionId));
        session.setStatus("REJECTED");
        List<FingerprintReading> readings = readingRepository.findBySessionId(sessionId);
        readings.forEach(r -> r.setVerified(false));
        readingRepository.saveAll(readings);
        return sessionRepository.save(session);
    }

    @Transactional(readOnly = true)
    public String exportFingerprintsCsv(Long buildingId, Long floorId, Boolean demo, boolean verifiedOnly) {
        List<FingerprintReading> records = readingRepository.findForExport(buildingId, floorId, demo, verifiedOnly);
        Set<String> independent = new HashSet<>();
        scanRepository.findAllById(records.stream().map(FingerprintReading::getScanUuid).distinct().toList())
                .forEach(scan -> independent.add(scan.getId()));
        StringBuilder csv = new StringBuilder("building_id,floor_id,session_id,scan_uuid,reference_point_id,point_code,"
                + "x,y,bssid,rssi,frequency_mhz,timestamp,observed_at_millis,is_verified,is_demo,independent_scan\n");
        for (FingerprintReading record : records) {
            FingerprintSession session = record.getSession();
            ReferencePoint point = record.getReferencePoint();
            csv.append(session.getBuildingId()).append(',').append(session.getFloorId()).append(',')
                    .append(session.getId()).append(',').append(csvField(record.getScanUuid())).append(',')
                    .append(point.getId()).append(',').append(csvField(point.getPointCode())).append(',')
                    .append(point.getXCoordinate()).append(',').append(point.getYCoordinate()).append(',')
                    .append(csvField(record.getBssid())).append(',').append(record.getRssi()).append(',')
                    .append(Objects.toString(record.getFrequencyMhz(), "")).append(',')
                    .append(record.getTimestampMillis()).append(',')
                    .append(Objects.toString(record.getObservedAtMillis(), "")).append(',')
                    .append(record.isVerified()).append(',').append(record.isDemo()).append(',')
                    .append(independent.contains(record.getScanUuid())).append('\n');
        }
        return csv.toString();
    }

    private static String csvField(String value) {
        String quote = Character.toString('"');
        String escaped = value.replace(quote, quote + quote);
        if (escaped.matches("(?s)^[=+@-].*")) escaped = "'" + escaped;
        return quote + escaped + quote;
    }
}
