package com.example.floodmonitor.controller;

import com.example.floodmonitor.model.Measurement;
import com.example.floodmonitor.model.MeasurementStatistics;
import com.example.floodmonitor.model.Station;
import com.example.floodmonitor.model.WarningLevel;
import com.example.floodmonitor.service.StationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class StationController {

    private final StationService stationService;

    public StationController(StationService stationService) {
        this.stationService = stationService;
    }

    @GetMapping("/stations")
    public List<Station> getStations(
            @RequestParam(name = "river", required = false) String river,
            @RequestParam(name = "isActive", required = false) Boolean isActive,
            @RequestParam(name = "warningLevel", required = false) WarningLevel warningLevel) {
        return stationService.getStations(river, isActive, warningLevel);
    }

    @GetMapping("/stations/{stationId}")
    public Station getStation(@PathVariable("stationId") String stationId) {
        return stationService.getStation(stationId);
    }

    @GetMapping("/stations/{stationId}/measurements/latest")
    public Measurement getLatest(@PathVariable("stationId") String stationId) {
        return stationService.getLatestMeasurement(stationId);
    }

    @GetMapping("/stations/{stationId}/measurements")
    public List<Measurement> getMeasurements(
            @PathVariable("stationId") String stationId,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "warningLevel", required = false) WarningLevel warningLevel) {
        return stationService.getMeasurements(stationId, from, to, limit, warningLevel);
    }

    @GetMapping("/stations/{stationId}/statistics")
    public MeasurementStatistics getStatistics(
            @PathVariable("stationId") String stationId,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return stationService.getStatistics(stationId, from, to);
    }
}