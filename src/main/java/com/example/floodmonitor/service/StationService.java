package com.example.floodmonitor.service;

import com.example.floodmonitor.exception.BadRequestException;
import com.example.floodmonitor.exception.NotFoundException;
import com.example.floodmonitor.model.Alert;
import com.example.floodmonitor.model.Measurement;
import com.example.floodmonitor.model.MeasurementStatistics;
import com.example.floodmonitor.model.Station;
import com.example.floodmonitor.model.WarningLevel;
import com.example.floodmonitor.repository.StationRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.List;

@Service
public class StationService {

    public static final int DEFAULT_LIMIT = 100;
    public static final int MAX_LIMIT = 1000;

    private final StationRepository repository;

    public StationService(StationRepository repository) {
        this.repository = repository;
    }

    public List<Station> getStations(String river, Boolean isActive, WarningLevel warningLevel) {
        return repository.findAllStations().stream()
                .filter(s -> river == null || s.getRiver().equalsIgnoreCase(river))
                .filter(s -> isActive == null || s.isActive() == isActive)
                .filter(s -> warningLevel == null || currentWarningLevel(s) == warningLevel)
                .toList();
    }

    public Station getStation(String id) {
        return repository.findStationById(id)
                .orElseThrow(() -> new NotFoundException("Station " + id + " wurde nicht gefunden"));
    }

    public Measurement getLatestMeasurement(String id) {
        getStation(id);
        return repository.findLatestMeasurement(id)
                .orElseThrow(() -> new NotFoundException(
                        "Für Station " + id + " liegt noch keine Messung vor"));
    }

    public List<Measurement> getMeasurements(String id, Instant from, Instant to,
                                             Integer limit, WarningLevel warningLevel) {
        getStation(id);
        validatePeriod(from, to);
        int max = limit == null ? DEFAULT_LIMIT : limit;
        if (max < 1 || max > MAX_LIMIT) {
            throw new BadRequestException("limit muss zwischen 1 und " + MAX_LIMIT + " liegen");
        }
        return filterByPeriod(id, from, to).stream()
                .filter(m -> warningLevel == null || m.warningLevel() == warningLevel)
                .sorted(Comparator.comparing(Measurement::timestamp).reversed())
                .limit(max)
                .toList();
    }

    public List<Alert> getAlerts(WarningLevel warningLevel, String river) {
        List<Alert> alerts = new ArrayList<>();
        for (Station station : repository.findAllStations()) {
            if (!station.isActive()) {
                continue;
            }
            if (river != null && !station.getRiver().equalsIgnoreCase(river)) {
                continue;
            }
            repository.findLatestMeasurement(station.getId())
                    .filter(m -> m.warningLevel() == WarningLevel.WARNING
                            || m.warningLevel() == WarningLevel.CRITICAL)
                    .filter(m -> warningLevel == null || m.warningLevel() == warningLevel)
                    .ifPresent(m -> alerts.add(new Alert(
                            station.getId(), station.getName(), station.getRiver(),
                            m.warningLevel(), m.waterLevel(), m.timestamp())));
        }
        return alerts;
    }

    public MeasurementStatistics getStatistics(String id, Instant from, Instant to) {
        getStation(id);
        validatePeriod(from, to);
        List<Measurement> list = filterByPeriod(id, from, to);
        if (list.isEmpty()) {
            return new MeasurementStatistics(id, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        DoubleSummaryStatistics level = list.stream()
                .mapToDouble(Measurement::waterLevel).summaryStatistics();
        double avgFlow = list.stream().mapToDouble(Measurement::flowRate).average().orElse(0);
        double rain = list.stream().mapToDouble(Measurement::rainfall).sum();
        int critical = (int) list.stream()
                .filter(m -> m.warningLevel() == WarningLevel.CRITICAL).count();
        int warning = (int) list.stream()
                .filter(m -> m.warningLevel() == WarningLevel.WARNING).count() + critical;

        return new MeasurementStatistics(id, round(level.getMin()), round(level.getMax()),
                round(level.getAverage()), round(avgFlow), round(rain),
                list.size(), warning, critical);
    }

    private WarningLevel currentWarningLevel(Station station) {
        return repository.findLatestMeasurement(station.getId())
                .map(Measurement::warningLevel)
                .orElse(WarningLevel.UNKNOWN);
    }

    private List<Measurement> filterByPeriod(String id, Instant from, Instant to) {
        return repository.findMeasurements(id).stream()
                .filter(m -> from == null || !m.timestamp().isBefore(from))
                .filter(m -> to == null || !m.timestamp().isAfter(to))
                .toList();
    }

    private void validatePeriod(Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("Ungültiger Zeitraum: 'from' liegt nach 'to'");
        }
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}