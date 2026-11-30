package com.example.floodmonitor.model;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "statistics")
public record MeasurementStatistics(
        String stationId,
        double minWaterLevel,
        double maxWaterLevel,
        double avgWaterLevel,
        double avgFlowRate,
        double totalRainfall,
        int measurementCount,
        int warningCount,
        int criticalCount) {}