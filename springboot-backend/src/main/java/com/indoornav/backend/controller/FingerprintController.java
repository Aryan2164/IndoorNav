package com.indoornav.backend.controller;

import com.indoornav.backend.dto.FingerprintUploadRequest;
import com.indoornav.backend.dto.ReferencePointDto;
import com.indoornav.backend.dto.FingerprintSessionDto;
import com.indoornav.backend.service.BuildingService;
import com.indoornav.backend.service.FingerprintService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fingerprints")
public class FingerprintController {

    private final FingerprintService fingerprintService;
    private final BuildingService buildingService;

    public FingerprintController(FingerprintService fingerprintService, BuildingService buildingService) {
        this.fingerprintService = fingerprintService;
        this.buildingService = buildingService;
    }

    @PostMapping
    public ResponseEntity<FingerprintSessionDto> uploadFingerprints(@Valid @RequestBody FingerprintUploadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(FingerprintSessionDto.from(fingerprintService.uploadFingerprints(request)));
    }

    @GetMapping("/reference-points/{floorId}")
    public ResponseEntity<List<ReferencePointDto>> getReferencePoints(
            @PathVariable Long floorId,
            @RequestParam(value = "isDemo", required = false) Boolean isDemo,
            @RequestParam(value = "includeInactive", defaultValue = "false") boolean includeInactive) {
        return ResponseEntity.ok(buildingService.getReferencePoints(floorId, isDemo, includeInactive));
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<FingerprintSessionDto>> getSessions(
            @RequestParam("floorId") Long floorId,
            @RequestParam(value = "isDemo", required = false) Boolean isDemo) {
        return ResponseEntity.ok(fingerprintService.getSessions(floorId, isDemo).stream().map(FingerprintSessionDto::from).toList());
    }

    @GetMapping("/stats")
    public ResponseEntity<java.util.Map<String, Object>> getStats(
            @RequestParam("floorId") Long floorId,
            @RequestParam(value = "isDemo", required = false) Boolean isDemo) {
        return ResponseEntity.ok(fingerprintService.getStats(floorId, isDemo));
    }

    @PostMapping("/sessions/{id}/verify")
    public ResponseEntity<FingerprintSessionDto> verifySession(@PathVariable Long id) {
        return ResponseEntity.ok(FingerprintSessionDto.from(fingerprintService.verifySession(id)));
    }

    @PostMapping("/sessions/{id}/reject")
    public ResponseEntity<FingerprintSessionDto> rejectSession(@PathVariable Long id) {
        return ResponseEntity.ok(FingerprintSessionDto.from(fingerprintService.rejectSession(id)));
    }

    @GetMapping("/export")
    public ResponseEntity<String> exportFingerprintsCsv(
            @RequestParam(required = false) Long buildingId,
            @RequestParam(value = "floorId", required = false) Long floorId,
            @RequestParam(value = "isDemo", required = false) Boolean isDemo,
            @RequestParam(value = "verifiedOnly", defaultValue = "false") boolean verifiedOnly) {
        String csv = fingerprintService.exportFingerprintsCsv(buildingId, floorId, isDemo, verifiedOnly);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv"));
        headers.setContentDispositionFormData("attachment", "wifi_fingerprints.csv");
        return new ResponseEntity<>(csv, headers, HttpStatus.OK);
    }
}
