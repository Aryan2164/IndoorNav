package com.indoornav.backend.controller;

import com.indoornav.backend.dto.FeedbackRequest;
import com.indoornav.backend.dto.PredictPositionRequest;
import com.indoornav.backend.dto.PredictPositionResponse;
import com.indoornav.backend.entity.LocationFeedback;
import com.indoornav.backend.service.PositioningService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/position")
public class PositioningController {

    private final PositioningService positioningService;

    public PositioningController(PositioningService positioningService) {
        this.positioningService = positioningService;
    }

    @PostMapping("/predict")
    public ResponseEntity<PredictPositionResponse> predictPosition(@Valid @RequestBody PredictPositionRequest request) {
        return ResponseEntity.ok(positioningService.predictPosition(request));
    }

    @PostMapping("/feedback")
    public ResponseEntity<LocationFeedback> submitFeedback(@Valid @RequestBody FeedbackRequest request) {
        return ResponseEntity.ok(positioningService.recordFeedback(request));
    }

    @GetMapping("/feedback/pending")
    public ResponseEntity<java.util.List<LocationFeedback>> getPendingFeedback(@RequestParam(required = false) Long floorId) {
        return ResponseEntity.ok(positioningService.getPendingFeedback(floorId));
    }

    @PostMapping("/feedback/{id}/approve")
    public ResponseEntity<LocationFeedback> approveFeedback(@PathVariable Long id) {
        return ResponseEntity.ok(positioningService.approveFeedback(id));
    }

    @PostMapping("/feedback/{id}/reject")
    public ResponseEntity<LocationFeedback> rejectFeedback(@PathVariable Long id) {
        return ResponseEntity.ok(positioningService.rejectFeedback(id));
    }
}
