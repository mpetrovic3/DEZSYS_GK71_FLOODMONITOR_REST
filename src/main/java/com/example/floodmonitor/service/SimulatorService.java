package com.example.floodmonitor.service;

import com.example.floodmonitor.model.Measurement;
import com.example.floodmonitor.model.Station;
import com.example.floodmonitor.model.StationStatus;
import com.example.floodmonitor.repository.StationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Random;

@Service
@ConditionalOnProperty(name = "simulation.enabled", havingValue = "true", matchIfMissing = true)
public class SimulatorService {

    private static final Logger log = LoggerFactory.getLogger(SimulatorService.class);

    private final StationRepository repository;
    private final WarningLevelCalculator calculator;
    private final Random random = new Random();

    public SimulatorService(StationRepository repository, WarningLevelCalculator calculator) {
        this.repository = repository;
        this.calculator = calculator;
    }

    @Scheduled(fixedRateString = "${simulation.interval:10000}")
    public void simulate() {
        for (Station station : repository.findAllStations()) {
            if (!station.isActive()) {
                continue;
            }
            Measurement previous = repository.findLatestMeasurement(station.getId()).orElse(null);
            Measurement next = nextMeasurement(station, previous);
            repository.addMeasurement(next);
            log.info("{}: {} cm, {} mm/h, {}", station.getId(), next.waterLevel(),
                    next.rainfall(), next.warningLevel());
        }
    }

    private Measurement nextMeasurement(Station station, Measurement prev) {
        double prevLevel = prev == null ? station.getNormalWaterLevel() : prev.waterLevel();
        double prevRain = prev == null ? 0 : prev.rainfall();
        double prevTemp = prev == null ? 12 : prev.temperature();
        int prevBattery = prev == null ? 100 : prev.batteryLevel();
        StationStatus prevStatus = prev == null ? StationStatus.ONLINE : prev.status();

        double rain = prevRain + random.nextGaussian() * 0.8 + (2 - prevRain) * 0.05;
        if (random.nextDouble() < 0.02) {
            rain += 8;
        }
        rain = clamp(rain, 0, 25);

        double level = prevLevel
                + rain * 1.5
                + (station.getNormalWaterLevel() - prevLevel) * 0.03
                + random.nextGaussian() * 2;
        level = clamp(level, 0, station.getCriticalWaterLevel() * 1.3);

        double flow = clamp(level * 2.1 + random.nextGaussian() * 5, 0, 5000);
        double temp = clamp(prevTemp + random.nextGaussian() * 0.1, 2, 25);

        int battery = prevBattery;
        StationStatus status;
        if (prevStatus == StationStatus.MAINTENANCE) {
            if (random.nextDouble() < 0.2) {
                battery = 100;
                status = StationStatus.ONLINE;
            } else {
                status = StationStatus.MAINTENANCE;
            }
        } else {
            if (random.nextDouble() < 0.1) {
                battery = Math.max(0, battery - 1);
            }
            status = battery <= 5 ? StationStatus.MAINTENANCE : StationStatus.ONLINE;
        }

        return new Measurement(
                station.getId(),
                Instant.now(),
                round(level),
                round(flow),
                round(rain),
                round(temp),
                battery,
                status,
                calculator.calculate(station, level));
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}