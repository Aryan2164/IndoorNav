package com.indoornav.backend.controller;

import com.indoornav.backend.dto.ReferencePointDto;
import com.indoornav.backend.service.BuildingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reference-points")
public class ReferencePointController {

    private final BuildingService buildingService;

    public ReferencePointController(BuildingService buildingService) {
        this.buildingService = buildingService;
    }

    @GetMapping("/floor/{floorId}")
    public ResponseEntity<List<ReferencePointDto>> getByFloor(
            @PathVariable Long floorId,
            @RequestParam(value = "isDemo", required = false) Boolean isDemo,
            @RequestParam(value = "includeInactive", defaultValue = "false") boolean includeInactive) {
        return ResponseEntity.ok(buildingService.getReferencePoints(floorId, isDemo, includeInactive));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReferencePointDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(buildingService.getReferencePointById(id));
    }

    @PostMapping
    public ResponseEntity<ReferencePointDto> create(@Valid @RequestBody ReferencePointDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buildingService.createReferencePoint(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReferencePointDto> update(@PathVariable Long id, @Valid @RequestBody ReferencePointDto dto) {
        return ResponseEntity.ok(buildingService.updateReferencePoint(id, dto));
    }

    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<ReferencePointDto> toggleActive(@PathVariable Long id) {
        return ResponseEntity.ok(buildingService.toggleReferencePointActive(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        buildingService.deleteReferencePoint(id);
        return ResponseEntity.noContent().build();
    }
}
