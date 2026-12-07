package com.indoornav.backend.service;

import com.indoornav.backend.entity.Floor;
import com.indoornav.backend.exception.ResourceNotFoundException;
import com.indoornav.backend.exception.ValidationException;
import com.indoornav.backend.repository.FloorRepository;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Map;

record ModelScope(long buildingId, long floorId, String mode) {
    static ModelScope forFloor(FloorRepository repository, Long floorId, Boolean demo) {
        if (floorId == null || floorId <= 0) {
            throw new ValidationException("Select a valid floor.");
        }
        Floor floor = repository.findById(floorId)
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found: " + floorId));
        if (floor.isDemo() != floor.getBuilding().isDemo()
                || (demo != null && demo != floor.isDemo())) {
            throw new ValidationException("The floor does not belong to the requested mode.");
        }
        return new ModelScope(floor.getBuilding().getId(), floorId, floor.isDemo() ? "demo" : "real");
    }

    Map<String, Object> fields() {
        return Map.of("building_id", buildingId, "floor_id", floorId, "mode", mode);
    }

    URI url(String endpoint) {
        return UriComponentsBuilder.fromUriString(endpoint)
                .queryParam("building_id", buildingId)
                .queryParam("floor_id", floorId)
                .queryParam("mode", mode)
                .build().toUri();
    }
}
