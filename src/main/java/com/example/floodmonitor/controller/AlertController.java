package com.example.floodmonitor.controller;

import com.example.floodmonitor.model.Alert;
import com.example.floodmonitor.model.WarningLevel;
import com.example.floodmonitor.service.StationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class AlertController {

    private final StationService stationService;

    public AlertController(StationService stationService) {
        this.stationService = stationService;
    }

    @GetMapping("/alerts")
    public List<Alert> getAlerts(
            @RequestParam(name = "warningLevel", required = false) WarningLevel warningLevel,
            @RequestParam(name = "river", required = false) String river) {
        return stationService.getAlerts(warningLevel, river);
    }
}