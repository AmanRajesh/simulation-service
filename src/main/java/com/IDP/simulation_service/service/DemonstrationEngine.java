package com.IDP.simulation_service.service;

import com.IDP.simulation_service.dto.LocationPing;
import com.IDP.simulation_service.dto.RoutePoint;
import com.IDP.simulation_service.model.GhostVehicle;
import com.IDP.simulation_service.util.GeoUtils;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class DemonstrationEngine {

    // 🔙 Back to the proper Object template!
    private final ReactiveRedisTemplate<String, Object> redisTemplate;
    private final Random random = new Random();
    private final Map<String, Disposable> activeSimulations = new ConcurrentHashMap<>();
    private final Map<String, List<String>> ghostKeysTracker = new ConcurrentHashMap<>();

    public DemonstrationEngine(ReactiveRedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void startFleetSimulation(String mainSessionId, String vehicleType, List<RoutePoint> route) {
        stopSimulation(mainSessionId);
        System.out.println("🚀 Initializing Dynamic Ghost Fleet for: " + mainSessionId);

        AtomicReference<RoutePoint> lastMainPoint = new AtomicReference<>(route.get(0));
        AtomicReference<Double> distanceSinceLastSpawn = new AtomicReference<>(0.0);
        AtomicReference<Double> nextSpawnTarget = new AtomicReference<>(getRandomSpawnDistance());

        List<GhostVehicle> activeGhosts = new CopyOnWriteArrayList<>();
        ghostKeysTracker.put(mainSessionId, new CopyOnWriteArrayList<>());

        Disposable simulationTask = Flux.fromIterable(route)
                .delayElements(Duration.ofSeconds(2))
                .flatMap(currentMainPoint -> {
                    RoutePoint previousPoint = lastMainPoint.getAndSet(currentMainPoint);
                    double distMoved = GeoUtils.calculateDistance(previousPoint, currentMainPoint);
                    double mainBearing = GeoUtils.calculateBearing(previousPoint, currentMainPoint);

                    distanceSinceLastSpawn.updateAndGet(v -> v + distMoved);
                    if (distanceSinceLastSpawn.get() >= nextSpawnTarget.get()) {
                        spawnGhostWave(mainSessionId, currentMainPoint, mainBearing, activeGhosts);
                        distanceSinceLastSpawn.set(0.0);
                        nextSpawnTarget.set(getRandomSpawnDistance());
                    }

                    List<Mono<Boolean>> redisTasks = new ArrayList<>();
                    LocationPing mainPing = new LocationPing(mainSessionId, vehicleType, currentMainPoint.latitude(), currentMainPoint.longitude(), mainBearing, 40.0, "ACTIVE");
                    redisTasks.add(pushToRedis(mainPing));

                    activeGhosts.removeIf(ghost -> GeoUtils.calculateDistance(currentMainPoint, ghost.getCurrentLocation()) > 1500);

                    for (GhostVehicle ghost : activeGhosts) {
                        ghost.move(2.0);
                        redisTasks.add(pushToRedis(ghost.toLocationPing(vehicleType)));
                    }

                    return Flux.merge(redisTasks);
                })
                .doOnComplete(() -> {
                    System.out.println("✅ Demonstration route completed naturally for: " + mainSessionId);
                    activeSimulations.remove(mainSessionId);
                    cleanupGhostVehicles(mainSessionId);
                })
                .subscribe();

        activeSimulations.put(mainSessionId, simulationTask);
    }

    private void spawnGhostWave(String baseSessionId, RoutePoint spawnCenter, double mainBearing, List<GhostVehicle> ghosts) {
        String waveId = "-" + System.currentTimeMillis() % 1000;

        String oncomingId = baseSessionId + "-oncoming" + waveId;
        RoutePoint oncomingStart = GeoUtils.calculateDestination(spawnCenter, 20, mainBearing + 90);
        ghosts.add(new GhostVehicle(oncomingId, "PREDICTED", oncomingStart, 50.0, (mainBearing + 180) % 360));

        String parallelId = baseSessionId + "-parallel" + waveId;
        RoutePoint parallelStart = GeoUtils.calculateDestination(spawnCenter, 30, mainBearing - 90);
        ghosts.add(new GhostVehicle(parallelId, "ACTIVE", parallelStart, 55.0, mainBearing));

        String crossId = baseSessionId + "-cross" + waveId;
        RoutePoint crossStart = GeoUtils.calculateDestination(spawnCenter, 50, mainBearing);
        ghosts.add(new GhostVehicle(crossId, "PREDICTED", crossStart, 30.0, (mainBearing + random.nextInt(45, 135)) % 360));

        List<String> keys = ghostKeysTracker.get(baseSessionId);
        if(keys != null) {
            keys.add(oncomingId);
            keys.add(parallelId);
            keys.add(crossId);
        }
        System.out.println("👻 Spawned new ghost wave at distance marker!");
    }

    private double getRandomSpawnDistance() {
        return 200 + (300 * random.nextDouble());
    }

    private Mono<Boolean> pushToRedis(LocationPing ping) {
        try {
            String geoKey = "PREDICTED".equals(ping.status()) ? "predicted_locations" : "vehicle_locations";
            org.springframework.data.geo.Point point = new org.springframework.data.geo.Point(ping.longitude(), ping.latitude());

            // Clean string - the Object Template handles the Jackson serialization now!
            String memberValue = String.format("%s:%s:%.2f:%.2f",
                    ping.vehicleType(), ping.sessionId(), ping.speed(), ping.bearing());

            Mono<Long> removeOld = redisTemplate.opsForZSet().range(geoKey, org.springframework.data.domain.Range.unbounded())
                    .filter(member -> String.valueOf(member).contains(":" + ping.sessionId() + ":"))
                    .flatMap(member -> redisTemplate.opsForZSet().remove(geoKey, member))
                    .reduce(0L, Long::sum)
                    .defaultIfEmpty(0L);

            Mono<Long> addNew = redisTemplate.opsForGeo().add(geoKey, point, memberValue);
            return removeOld.then(addNew).thenReturn(true);
        } catch (Exception e) {
            return Mono.just(false);
        }
    }

    public void stopSimulation(String sessionId) {
        Disposable task = activeSimulations.remove(sessionId);
        if (task != null && !task.isDisposed()) {
            task.dispose();
            System.out.println("🛑 Simulation loop halted early for: " + sessionId);
        }
        cleanupGhostVehicles(sessionId);
    }

    private void cleanupGhostVehicles(String mainSessionId) {
        List<String> sessionIdsToDelete = new ArrayList<>();
        sessionIdsToDelete.add(mainSessionId);

        List<String> trackedGhosts = ghostKeysTracker.remove(mainSessionId);
        if (trackedGhosts != null) {
            sessionIdsToDelete.addAll(trackedGhosts);
        }

        if (!sessionIdsToDelete.isEmpty()) {
            Flux.fromIterable(sessionIdsToDelete)
                    .flatMap(sessionId -> {
                        Mono<Long> removeActive = redisTemplate.opsForZSet().range("vehicle_locations", org.springframework.data.domain.Range.unbounded())
                                .filter(member -> String.valueOf(member).contains(":" + sessionId + ":"))
                                .flatMap(member -> redisTemplate.opsForZSet().remove("vehicle_locations", member))
                                .reduce(0L, Long::sum).defaultIfEmpty(0L);

                        Mono<Long> removePredicted = redisTemplate.opsForZSet().range("predicted_locations", org.springframework.data.domain.Range.unbounded())
                                .filter(member -> String.valueOf(member).contains(":" + sessionId + ":"))
                                .flatMap(member -> redisTemplate.opsForZSet().remove("predicted_locations", member))
                                .reduce(0L, Long::sum).defaultIfEmpty(0L);

                        return Mono.when(removeActive, removePredicted);
                    })
                    .doOnComplete(() -> System.out.println("🧹 Cleaned up all ghost vehicles from Map Radar for session: " + mainSessionId))
                    .subscribe();
        }
    }
}