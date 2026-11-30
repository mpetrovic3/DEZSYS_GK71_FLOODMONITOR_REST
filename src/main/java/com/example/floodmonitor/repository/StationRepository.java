package com.example.floodmonitor.repository;

import com.example.floodmonitor.model.Location;
import com.example.floodmonitor.model.Measurement;
import com.example.floodmonitor.model.Station;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Repository
public class StationRepository {

    private static final int MAX_MEASUREMENTS_PER_STATION = 2000;

    private final Map<String, Station> stations = new ConcurrentSkipListMap<>();
    private final Map<String, List<Measurement>> measurements = new ConcurrentHashMap<>();

    public StationRepository() {
        save(new Station("ST-001", "Donaubruecke Linz", "Donau",
                new Location(48.3069, 14.2858), 200, 350, 500, true));
        save(new Station("ST-002", "Wien Nussdorf", "Donau",
                new Location(48.2606, 16.3706), 180, 330, 480, true));
        save(new Station("ST-003", "Salzburg Hallein", "Salzach",
                new Location(47.6836, 13.0956), 150, 300, 450, true));
    }

    public List<Station> findAllStations() {
        return new ArrayList<>(stations.values());
    }

    public Optional<Station> findStationById(String id) {
        return Optional.ofNullable(stations.get(id));
    }

    public Station save(Station station) {
        stations.put(station.getId(), station);
        measurements.putIfAbsent(station.getId(), new CopyOnWriteArrayList<>());
        return station;
    }

    public boolean deleteStation(String id) {
        measurements.remove(id);
        return stations.remove(id) != null;
    }

    public void addMeasurement(Measurement measurement) {
        List<Measurement> list = measurements.computeIfAbsent(
                measurement.stationId(), k -> new CopyOnWriteArrayList<>());
        list.add(measurement);
        while (list.size() > MAX_MEASUREMENTS_PER_STATION) {
            list.remove(0);
        }
    }

    public List<Measurement> findMeasurements(String stationId) {
        return new ArrayList<>(measurements.getOrDefault(stationId, List.of()));
    }

    public Optional<Measurement> findLatestMeasurement(String stationId) {
        List<Measurement> list = measurements.getOrDefault(stationId, List.of());
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(list.size() - 1));
    }
}