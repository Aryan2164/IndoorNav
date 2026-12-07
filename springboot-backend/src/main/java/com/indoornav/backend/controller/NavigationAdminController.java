package com.indoornav.backend.controller;

import com.indoornav.backend.dto.NavigationEdgeDto;
import com.indoornav.backend.dto.NavigationNodeDto;
import com.indoornav.backend.service.NavigationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/navigation")
public class NavigationAdminController {

    private final NavigationService navigationService;

    public NavigationAdminController(NavigationService navigationService) {
        this.navigationService = navigationService;
    }

    @PostMapping("/nodes")
    public ResponseEntity<NavigationNodeDto> createNode(@Valid @RequestBody NavigationNodeDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(navigationService.createNode(dto));
    }

    @PutMapping("/nodes/{id}")
    public ResponseEntity<NavigationNodeDto> updateNode(@PathVariable Long id, @Valid @RequestBody NavigationNodeDto dto) {
        return ResponseEntity.ok(navigationService.updateNode(id, dto));
    }

    @DeleteMapping("/nodes/{id}")
    public ResponseEntity<Void> deleteNode(@PathVariable Long id) {
        navigationService.deleteNode(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/edges")
    public ResponseEntity<NavigationEdgeDto> createEdge(@Valid @RequestBody NavigationEdgeDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(navigationService.createEdge(dto));
    }

    @PutMapping("/edges/{id}")
    public ResponseEntity<NavigationEdgeDto> updateEdge(@PathVariable Long id, @Valid @RequestBody NavigationEdgeDto dto) {
        return ResponseEntity.ok(navigationService.updateEdge(id, dto));
    }

    @DeleteMapping("/edges/{id}")
    public ResponseEntity<Void> deleteEdge(@PathVariable Long id) {
        navigationService.deleteEdge(id);
        return ResponseEntity.noContent().build();
    }
}
