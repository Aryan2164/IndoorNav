package com.indoornav.model;

import java.io.Serializable;

public class Building implements Serializable {
    private Long id;
    private String name;
    private String description;
    private String address;
    private int totalFloors;

    public Building() {}

    public Building(Long id, String name, String description, String address, int totalFloors) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.address = address;
        this.totalFloors = totalFloors;
    }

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

    @Override
    public String toString() {
        return name;
    }
}
