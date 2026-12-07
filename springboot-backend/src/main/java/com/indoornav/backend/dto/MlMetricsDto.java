package com.indoornav.backend.dto;

import java.util.Map;

public class MlMetricsDto {
    private double accuracy;
    private double meanErrorMeters;
    private double medianErrorMeters;
    private double p90ErrorMeters;
    private int totalSamples;
    private int trainSamples;
    private int testSamples;
    private int kNeighbors;
    private int featureCount;

    public MlMetricsDto() {}

    public double getAccuracy() { return accuracy; }
    public void setAccuracy(double accuracy) { this.accuracy = accuracy; }

    public double getMeanErrorMeters() { return meanErrorMeters; }
    public void setMeanErrorMeters(double meanErrorMeters) { this.meanErrorMeters = meanErrorMeters; }

    public double getMedianErrorMeters() { return medianErrorMeters; }
    public void setMedianErrorMeters(double medianErrorMeters) { this.medianErrorMeters = medianErrorMeters; }

    public double getP90ErrorMeters() { return p90ErrorMeters; }
    public void setP90ErrorMeters(double p90ErrorMeters) { this.p90ErrorMeters = p90ErrorMeters; }

    public int getTotalSamples() { return totalSamples; }
    public void setTotalSamples(int totalSamples) { this.totalSamples = totalSamples; }

    public int getTrainSamples() { return trainSamples; }
    public void setTrainSamples(int trainSamples) { this.trainSamples = trainSamples; }

    public int getTestSamples() { return testSamples; }
    public void setTestSamples(int testSamples) { this.testSamples = testSamples; }

    public int getkNeighbors() { return kNeighbors; }
    public void setkNeighbors(int kNeighbors) { this.kNeighbors = kNeighbors; }

    public int getFeatureCount() { return featureCount; }
    public void setFeatureCount(int featureCount) { this.featureCount = featureCount; }
}
