package com.indoornav.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.indoornav.backend.dto.*;
import com.indoornav.backend.entity.LocationFeedback;
import com.indoornav.backend.exception.MlServiceException;
import com.indoornav.backend.exception.ResourceNotFoundException;
import com.indoornav.backend.exception.ValidationException;
import com.indoornav.backend.repository.LocationFeedbackRepository;
import com.indoornav.backend.repository.FloorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class PositioningService {

    private static final Logger log = LoggerFactory.getLogger(PositioningService.class);

    private final RestTemplate restTemplate;
    private final LocationFeedbackRepository feedbackRepository;
    private final ObjectMapper objectMapper;
    private final FloorRepository floorRepository;

    @Value("${ml.service.url:http://localhost:8000}")
    private String mlServiceUrl;

    public PositioningService(
            RestTemplate restTemplate,
            LocationFeedbackRepository feedbackRepository,
            FloorRepository floorRepository,
            ObjectMapper objectMapper
    ) {
        this.restTemplate = restTemplate;
        this.feedbackRepository = feedbackRepository;
        this.objectMapper = objectMapper;
        this.floorRepository = floorRepository;
    }

    @Transactional(readOnly = true)
    public PredictPositionResponse predictPosition(PredictPositionRequest request) {
        String url = mlServiceUrl + "/predict";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ModelScope scope = ModelScope.forFloor(floorRepository, request.getFloorId(), request.getDemo());
        Map<String, Object> payload = new HashMap<>(scope.fields());
        payload.put("readings", request.getReadings().stream().map(reading -> {
            Map<String, Object> observation = new LinkedHashMap<>();
            observation.put("bssid", reading.getBssid().replace('-', ':').toLowerCase(Locale.ROOT));
            observation.put("rssi", reading.getRssi());
            observation.put("frequency_mhz", reading.getFrequencyMhz());
            observation.put("ssid", reading.getSsid());
            return observation;
        }).toList());
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

        try {
            ResponseEntity<PredictPositionResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    PredictPositionResponse.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                return response.getBody();
            } else {
                throw new MlServiceException("ML service returned unexpected status: " + response.getStatusCode());
            }
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode().value() == 400 || ex.getStatusCode().value() == 422) {
                throw new ValidationException("Prediction requires a valid scan with sufficient known access points.");
            }
            throw new MlServiceException("No position is available. Verify the model for the selected floor and mode.");
        } catch (RestClientException ex) {
            log.error("Failed to connect to ML service at {}: {}", url, ex.getMessage());
            throw new MlServiceException("ML positioning service is currently unreachable at " + url +
                    ". Please ensure the Python FastAPI service is started on port 8000.", ex);
        }
    }

    @Transactional
    public LocationFeedback recordFeedback(FeedbackRequest request) {
        ModelScope scope = ModelScope.forFloor(floorRepository, request.getFloorId(), request.getDemo());
        var floor = floorRepository.getReferenceById(scope.floorId());
        double[] coordinates = {request.getPredictedX(), request.getPredictedY(), request.getActualX(), request.getActualY()};
        for (int i = 0; i < coordinates.length; i++) {
            double limit = i % 2 == 0 ? floor.getWidthMeters() : floor.getHeightMeters();
            if (!Double.isFinite(coordinates[i]) || coordinates[i] < 0 || coordinates[i] > limit) {
                throw new ValidationException("Feedback coordinates must be inside the selected floor.");
            }
        }
        LocationFeedback feedback = new LocationFeedback();
        feedback.setFloorId(request.getFloorId());
        feedback.setDemo(scope.mode().equals("demo"));
        feedback.setPredictedX(request.getPredictedX());
        feedback.setPredictedY(request.getPredictedY());
        feedback.setActualX(request.getActualX());
        feedback.setActualY(request.getActualY());
        feedback.setUserComment(request.getUserComment());
        feedback.setStatus("PENDING_VERIFICATION");

        double dx = request.getActualX() - request.getPredictedX();
        double dy = request.getActualY() - request.getPredictedY();
        feedback.setErrorDistanceMeters(Math.sqrt(dx * dx + dy * dy));

        try {
            feedback.setScanDataJson(objectMapper.writeValueAsString(request.getScanData()));
        } catch (Exception e) {
            feedback.setScanDataJson("[]");
        }

        return feedbackRepository.save(feedback);
    }

    public List<LocationFeedback> getPendingFeedback(Long floorId) {
        return floorId == null ? feedbackRepository.findByStatus("PENDING_VERIFICATION") :
                feedbackRepository.findByFloorIdAndStatus(floorId, "PENDING_VERIFICATION");
    }

    @Transactional
    public LocationFeedback approveFeedback(Long id) {
        LocationFeedback fb = feedbackRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback not found with id: " + id));
        fb.setStatus("APPROVED");
        fb.setReviewedAt(LocalDateTime.now());
        return feedbackRepository.save(fb);
    }

    @Transactional
    public LocationFeedback rejectFeedback(Long id) {
        LocationFeedback fb = feedbackRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback not found with id: " + id));
        fb.setStatus("REJECTED");
        fb.setReviewedAt(LocalDateTime.now());
        return feedbackRepository.save(fb);
    }
}
