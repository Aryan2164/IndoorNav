package com.indoornav.backend.controller;

import com.indoornav.backend.dto.NavigationGraphDto;
import com.indoornav.backend.dto.RouteRequest;
import com.indoornav.backend.dto.RouteResponse;
import com.indoornav.backend.service.NavigationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/navigation")
public class NavigationController {

    private final NavigationService navigationService;

    public NavigationController(NavigationService navigationService) {
        this.navigationService = navigationService;
    }

    @GetMapping("/graph/{floorId}")
    public ResponseEntity<NavigationGraphDto> getNavigationGraph(@PathVariable Long floorId) {
        return ResponseEntity.ok(navigationService.getNavigationGraph(floorId));
    }

    @PostMapping("/route")
    public ResponseEntity<RouteResponse> calculateRoute(@Valid @RequestBody RouteRequest request) {
        return ResponseEntity.ok(navigationService.calculateRoute(request));
    }
}
