package com.indoornav.backend.controller;

import com.indoornav.backend.dto.FloorDto;
import com.indoornav.backend.service.BuildingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class FloorController {

    private final BuildingService buildingService;

    public FloorController(BuildingService buildingService) {
        this.buildingService = buildingService;
    }

    @GetMapping("/buildings/{buildingId}/floors")
    public ResponseEntity<List<FloorDto>> getFloorsByBuilding(
            @PathVariable Long buildingId,
            @RequestParam(value = "isDemo", required = false) Boolean isDemo) {
        return ResponseEntity.ok(buildingService.getFloorsByBuilding(buildingId, isDemo));
    }

    @GetMapping("/floors/{floorId}")
    public ResponseEntity<FloorDto> getFloorById(@PathVariable Long floorId) {
        return ResponseEntity.ok(buildingService.getFloorById(floorId));
    }

    @PostMapping("/floors")
    public ResponseEntity<FloorDto> createFloor(@Valid @RequestBody FloorDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buildingService.createFloor(dto));
    }

    @PutMapping("/floors/{id}")
    public ResponseEntity<FloorDto> updateFloor(@PathVariable Long id, @Valid @RequestBody FloorDto dto) {
        return ResponseEntity.ok(buildingService.updateFloor(id, dto));
    }

    @DeleteMapping("/floors/{id}")
    public ResponseEntity<Void> deleteFloor(@PathVariable Long id) {
        buildingService.deleteFloor(id);
        return ResponseEntity.noContent().build();
    }
}
