package com.indoornav.backend.controller;

import com.indoornav.backend.dto.MlTrainRequest;
import com.indoornav.backend.service.MlIntegrationService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ml")
public class MlController {

    private final MlIntegrationService mlIntegrationService;

    public MlController(MlIntegrationService mlIntegrationService) {
        this.mlIntegrationService = mlIntegrationService;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getModelStatus(@RequestParam(required = false) Long floorId) {
        return ResponseEntity.ok(mlIntegrationService.getModelStatus(floorId));
    }

    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> exportModel(@RequestParam long buildingId, @RequestParam long floorId,
                                                           @RequestParam(required = false) Boolean demo) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(mlIntegrationService.exportModel(buildingId, floorId, demo));
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> getModelMetrics(@RequestParam Long floorId) {
        return ResponseEntity.ok(mlIntegrationService.getModelMetrics(floorId));
    }

    @GetMapping("/versions")
    public ResponseEntity<List<MlIntegrationService.ModelVersionSummary>> versions(@RequestParam Long floorId) {
        return ResponseEntity.ok(mlIntegrationService.listVersions(floorId));
    }

    @PutMapping("/active/{version}")
    public ResponseEntity<Map<String, Object>> activateModel(@RequestParam Long floorId, @PathVariable String version) {
        return ResponseEntity.ok(mlIntegrationService.activateModel(floorId, version));
    }

    @PostMapping("/train")
    public ResponseEntity<Map<String, Object>> trainModel(@RequestBody(required = false) MlTrainRequest request) {
        if (request == null) {
            request = new MlTrainRequest();
        }
        return ResponseEntity.ok(mlIntegrationService.trainModel(request));
    }
}
