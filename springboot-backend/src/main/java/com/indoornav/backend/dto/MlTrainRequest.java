package com.indoornav.backend.dto;

public class MlTrainRequest {
    private Long floorId;
    private Boolean demo;
    private int kNeighbors = 3;
    private double testSize = 0.2;
    private boolean useDefaultDataset = false;

    public MlTrainRequest() {}

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }
    public Boolean getDemo() { return demo; }
    public void setDemo(Boolean demo) { this.demo = demo; }
    public int getkNeighbors() { return kNeighbors; }
    public void setkNeighbors(int kNeighbors) { this.kNeighbors = kNeighbors; }

    public double getTestSize() { return testSize; }
    public void setTestSize(double testSize) { this.testSize = testSize; }

    public boolean isUseDefaultDataset() { return useDefaultDataset; }
    public void setUseDefaultDataset(boolean useDefaultDataset) { this.useDefaultDataset = useDefaultDataset; }
}
