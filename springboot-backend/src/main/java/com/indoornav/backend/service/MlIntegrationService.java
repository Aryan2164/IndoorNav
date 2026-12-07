package com.indoornav.backend.service;

import com.indoornav.backend.dto.MlTrainRequest;
import com.indoornav.backend.entity.FingerprintReading;
import com.indoornav.backend.entity.MlModelVersion;
import com.indoornav.backend.entity.ReferencePoint;
import com.indoornav.backend.exception.ConflictException;
import com.indoornav.backend.exception.MlServiceException;
import com.indoornav.backend.exception.ResourceNotFoundException;
import com.indoornav.backend.exception.ValidationException;
import com.indoornav.backend.repository.FingerprintReadingRepository;
import com.indoornav.backend.repository.FloorRepository;
import com.indoornav.backend.repository.MlModelVersionRepository;
import com.indoornav.backend.repository.ReferencePointRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class MlIntegrationService {
    private static final ParameterizedTypeReference<Map<String, Object>> RESPONSE = new ParameterizedTypeReference<>() {};

    private final RestTemplate client;
    private final FingerprintReadingRepository readings;
    private final MlModelVersionRepository versions;
    private final FloorRepository floors;
    private final ReferencePointRepository points;

    @Value("${ml.service.url:http://127.0.0.1:8000}")
    private String url;

    @Value("${ml.service.internal-token:}")
    private String token;

    public MlIntegrationService(RestTemplate client, FingerprintReadingRepository readings,
                                MlModelVersionRepository versions, FloorRepository floors,
                                ReferencePointRepository points) {
        this.client = client;
        this.readings = readings;
        this.versions = versions;
        this.floors = floors;
        this.points = points;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getModelStatus(Long floorId) {
        if (floorId == null) {
            return exchange(URI.create(url + "/health"), HttpMethod.GET, HttpEntity.EMPTY);
        }
        return exchange(ModelScope.forFloor(floors, floorId, null).url(url + "/model/status"),
                HttpMethod.GET, HttpEntity.EMPTY);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> exportModel(long buildingId, long floorId, Boolean demo) {
        ModelScope scope = ModelScope.forFloor(floors, floorId, demo);
        if (buildingId <= 0 || scope.buildingId() != buildingId) {
            throw new ValidationException("The floor does not belong to the requested building.");
        }
        return exchange(scope.url(url + "/model/export"), HttpMethod.GET, new HttpEntity<>(internalHeaders()));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getModelMetrics(Long floorId) {
        return exchange(ModelScope.forFloor(floors, floorId, null).url(url + "/model/metrics"),
                HttpMethod.GET, HttpEntity.EMPTY);
    }

    @Transactional
    public Map<String, Object> trainModel(MlTrainRequest request) {
        lockScope(request.getFloorId());
        ModelScope scope = ModelScope.forFloor(floors, request.getFloorId(), request.getDemo());
        boolean demo = scope.mode().equals("demo");
        if (request.isUseDefaultDataset() && !demo) {
            throw new ValidationException("The synthetic dataset requires a Demo Mode floor.");
        }
        var payload = new HashMap<>(scope.fields());
        payload.put("k_neighbors", request.getkNeighbors());
        payload.put("test_size", request.getTestSize());
        if (request.isUseDefaultDataset()) {
            payload.put("use_default_dataset", true);
            payload.put("demo_reference_points", points.findByFloorIdAndDemoAndActiveTrue(scope.floorId(), true)
                    .stream().collect(Collectors.toMap(ReferencePoint::getPointCode, ReferencePoint::getId)));
        } else {
            var records = readings.findVerifiedIndependentScans(scope.floorId(), demo).stream()
                    .filter(r -> r.getReferencePoint().isActive() && r.getReferencePoint().isDemo() == demo
                            && r.getSession().isDemo() == demo
                            && r.getScanUuid() != null && !r.getScanUuid().isBlank())
                    .map(this::trainingRecord).toList();
            if (records.isEmpty()) {
                throw new ValidationException("No verified independent scans on the selected floor.");
            }
            payload.put("records", records);
        }
        Map<String, Object> response = exchange(URI.create(url + "/train"), HttpMethod.POST,
                new HttpEntity<>(payload, internalHeaders()));
        if (!(response.get("metrics") instanceof Map<?, ?> metrics)
                || !(response.get("version") instanceof String version)) {
            throw new MlServiceException("ML training returned an invalid response.");
        }
        MlModelVersion entry = new MlModelVersion();
        entry.setVersionTag(version);
        entry.setFloorId(scope.floorId());
        entry.setDatasetMode(scope.mode().toUpperCase(Locale.ROOT));
        entry.setDemo(demo);
        entry.setKNeighbors(request.getkNeighbors());
        entry.setAccuracy(metric(metrics, "accuracy"));
        entry.setMeanErrorMeters(metric(metrics, "mean_error_meters"));
        entry.setMedianErrorMeters(metric(metrics, "median_error_meters"));
        entry.setP90ErrorMeters(metric(metrics, "p90_error_meters"));
        entry.setTotalTrainingSamples(((Number) metrics.get("train_samples")).intValue());
        String artifact = "%s/%d/%d/%s.joblib".formatted(scope.mode(), scope.buildingId(), scope.floorId(), version);
        entry.setModelFilePath(artifact);
        entry.setFeatureMetaPath(artifact);
        markActive(scope, entry);
        return response;
    }

    @Transactional
    public Map<String, Object> activateModel(Long floorId, String version) {
        lockScope(floorId);
        ModelScope scope = ModelScope.forFloor(floors, floorId, null);
        if (!version.matches("[a-f0-9]{32}")) {
            throw new ValidationException("Invalid model version.");
        }
        MlModelVersion entry = versions.findByVersionTag(version)
                .filter(v -> Objects.equals(v.getFloorId(), floorId)
                        && v.getDatasetMode().equalsIgnoreCase(scope.mode()))
                .orElseThrow(() -> new ResourceNotFoundException("Model version not found on the selected floor."));
        var response = exchange(scope.url(url + "/model/active/" + version), HttpMethod.PUT,
                new HttpEntity<>(internalHeaders()));
        markActive(scope, entry);
        return response;
    }

    @Transactional(readOnly = true)
    public List<ModelVersionSummary> listVersions(Long floorId) {
        ModelScope scope = ModelScope.forFloor(floors, floorId, null);
        return versions.findByFloorIdAndDatasetModeOrderByCreatedAtDescIdDesc(floorId, scope.mode().toUpperCase(Locale.ROOT))
                .stream().map(entry -> new ModelVersionSummary(entry.getVersionTag(), entry.isActive(),
                        entry.getCreatedAt(), entry.getKNeighbors())).toList();
    }

    public record ModelVersionSummary(String version, boolean active, java.time.LocalDateTime createdAt, int kNeighbors) {}

    private void lockScope(Long floorId) {
        if (floorId == null || floorId <= 0) throw new ValidationException("Select a valid floor.");
        floors.lockForModelManagement(floorId).orElseThrow(() -> new ResourceNotFoundException("Floor not found."));
    }

    private Map<String, Object> trainingRecord(FingerprintReading reading) {
        ReferencePoint point = reading.getReferencePoint();
        Map<String, Object> record = new HashMap<>();
        record.put("session_id", reading.getSession().getId());
        record.put("scan_id", reading.getScanUuid());
        record.put("reference_point_id", point.getId());
        record.put("point_code", point.getPointCode());
        record.put("x", point.getXCoordinate());
        record.put("y", point.getYCoordinate());
        record.put("bssid", reading.getBssid().replace('-', ':').toLowerCase(Locale.ROOT));
        record.put("rssi", reading.getRssi());
        record.put("frequency_mhz", reading.getFrequencyMhz());
        record.put("timestamp", reading.getTimestampMillis());
        return record;
    }

    private HttpHeaders internalHeaders() {
        if (token.isBlank()) {
            throw new ValidationException("Configure INDOORNAV_ML_TOKEN on both services before managing models.");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Internal-Token", token);
        return headers;
    }

    private Map<String, Object> exchange(URI target, HttpMethod method, HttpEntity<?> entity) {
        try {
            Map<String, Object> body = client.exchange(target, method, entity, RESPONSE).getBody();
            if (body == null) {
                throw new MlServiceException("The ML service returned an empty response.");
            }
            return body;
        } catch (HttpStatusCodeException ex) {
            String detail = "ML service rejected the request: " + ex.getResponseBodyAsString();
            switch (ex.getStatusCode().value()) {
                case 400, 403, 422 -> throw new ValidationException(detail);
                case 404 -> throw new ResourceNotFoundException(detail);
                case 409 -> throw new ConflictException(detail);
                default -> throw new MlServiceException(detail);
            }
        } catch (RestClientException ex) {
            throw new MlServiceException("The ML service is unavailable.");
        }
    }

    private void markActive(ModelScope scope, MlModelVersion entry) {
        versions.findByFloorIdAndDatasetModeAndActiveTrue(scope.floorId(), scope.mode().toUpperCase(Locale.ROOT))
                .forEach(old -> old.setActive(false));
        entry.setActive(true);
        versions.save(entry);
    }

    private Double metric(Map<?, ?> metrics, String name) {
        return metrics.get(name) instanceof Number value ? value.doubleValue() : null;
    }
}
