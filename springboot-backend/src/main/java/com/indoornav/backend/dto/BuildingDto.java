package com.indoornav.backend.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public class BuildingDto {
    private Long id;
    @NotBlank(message = "Building name is required")
    private String name;
    private String description;
    private String address;
    private int totalFloors = 1;
    private boolean demo = false;
    private List<FloorDto> floors;

    public BuildingDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public int getTotalFloors() { return totalFloors; }
    public void setTotalFloors(int totalFloors) { this.totalFloors = totalFloors; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public List<FloorDto> getFloors() { return floors; }
    public void setFloors(List<FloorDto> floors) { this.floors = floors; }
}
