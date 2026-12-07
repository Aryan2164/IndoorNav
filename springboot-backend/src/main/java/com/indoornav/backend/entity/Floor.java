package com.indoornav.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "floors", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"building_id", "floor_number"})
})
public class Floor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "building_id", nullable = false)
    @JsonIgnore
    private Building building;

    @Column(name = "floor_number", nullable = false)
    private int floorNumber;

    @Column(name = "floor_name", nullable = false, length = 100)
    private String floorName;

    @Column(name = "width_meters", nullable = false)
    private double widthMeters = 60.0;

    @Column(name = "height_meters", nullable = false)
    private double heightMeters = 40.0;

    @Column(name = "map_image_url")
    private String mapImageUrl;

    @Column(name = "grid_scale_pixels_per_meter", nullable = false)
    private double gridScalePixelsPerMeter = 20.0;

    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Floor() {}

    public Floor(Building building, int floorNumber, String floorName, double widthMeters, double heightMeters) {
        this.building = building;
        this.floorNumber = floorNumber;
        this.floorName = floorName;
        this.widthMeters = widthMeters;
        this.heightMeters = heightMeters;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Building getBuilding() { return building; }
    public void setBuilding(Building building) { this.building = building; }

    public int getFloorNumber() { return floorNumber; }
    public void setFloorNumber(int floorNumber) { this.floorNumber = floorNumber; }

    public String getFloorName() { return floorName; }
    public void setFloorName(String floorName) { this.floorName = floorName; }

    public double getWidthMeters() { return widthMeters; }
    public void setWidthMeters(double widthMeters) { this.widthMeters = widthMeters; }

    public double getHeightMeters() { return heightMeters; }
    public void setHeightMeters(double heightMeters) { this.heightMeters = heightMeters; }

    public String getMapImageUrl() { return mapImageUrl; }
    public void setMapImageUrl(String mapImageUrl) { this.mapImageUrl = mapImageUrl; }

    public double getGridScalePixelsPerMeter() { return gridScalePixelsPerMeter; }
    public void setGridScalePixelsPerMeter(double gridScalePixelsPerMeter) { this.gridScalePixelsPerMeter = gridScalePixelsPerMeter; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
