package com.example.floodmonitor.model;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import java.time.Instant;

@JacksonXmlRootElement(localName = "alert")
public record Alert(
        String stationId,
        String stationName,
        String river,
        WarningLevel warningLevel,
        double waterLevel,
        Instant timestamp) {}