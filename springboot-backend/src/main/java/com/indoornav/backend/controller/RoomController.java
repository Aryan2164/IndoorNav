package com.indoornav.backend.controller;

import com.indoornav.backend.dto.RoomDto;
import com.indoornav.backend.service.BuildingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final BuildingService buildingService;

    public RoomController(BuildingService buildingService) {
        this.buildingService = buildingService;
    }

    @GetMapping("/floor/{floorId}")
    public ResponseEntity<List<RoomDto>> getRoomsByFloor(
            @PathVariable Long floorId,
            @RequestParam(value = "isDemo", required = false) Boolean isDemo) {
        return ResponseEntity.ok(buildingService.getRoomsByFloor(floorId, isDemo));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RoomDto> getRoomById(@PathVariable Long id) {
        return ResponseEntity.ok(buildingService.getRoomById(id));
    }

    @GetMapping("/search")
    public ResponseEntity<List<RoomDto>> searchRooms(
            @RequestParam("query") String query,
            @RequestParam(value = "floorId", required = false) Long floorId,
            @RequestParam(value = "buildingId", required = false) Long buildingId) {
        return ResponseEntity.ok(buildingService.searchRooms(query, floorId, buildingId));
    }

    @PostMapping
    public ResponseEntity<RoomDto> createRoom(@Valid @RequestBody RoomDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buildingService.createRoom(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RoomDto> updateRoom(@PathVariable Long id, @Valid @RequestBody RoomDto dto) {
        return ResponseEntity.ok(buildingService.updateRoom(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRoom(@PathVariable Long id) {
        buildingService.deleteRoom(id);
        return ResponseEntity.noContent().build();
    }
}
