package com.smartcampus.resource;

import com.smartcampus.application.DataStore;
import com.smartcampus.exception.SensorUnavailableException;
import com.smartcampus.model.Sensor;
import com.smartcampus.model.SensorReading;

import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Part 4 - SensorReadingResource.
 * Manages historical readings for a specific sensor.
 * Accessed via sub-resource locator in SensorResource:
 *   GET  /api/v1/sensors/{sensorId}/readings
 *   POST /api/v1/sensors/{sensorId}/readings
 *
 * A successful POST also updates the parent Sensor's currentValue (side-effect for data consistency).
 */
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SensorReadingResource {

    private final String sensorId;
    private final DataStore store = DataStore.getInstance();

    public SensorReadingResource(String sensorId) {
        this.sensorId = sensorId;
    }

    /**
     * GET /api/v1/sensors/{sensorId}/readings - retrieve full reading history
     */
    @GET
    public Response getReadings() {
        List<SensorReading> history = store.getReadings().getOrDefault(sensorId, List.of());
        return Response.ok(Map.of(
                "sensorId", sensorId,
                "count", history.size(),
                "readings", history
        )).build();
    }

    /**
     * POST /api/v1/sensors/{sensorId}/readings - append a new reading.
     *
     * Side-effect: updates parent Sensor's currentValue to ensure consistency.
     * Throws SensorUnavailableException (-> 403 Forbidden) if sensor is MAINTENANCE.
     */
    @POST
    public Response addReading(SensorReading reading) {
        Sensor sensor = store.getSensors().get(sensorId);

        // State constraint check (Part 5.3)
        if ("MAINTENANCE".equalsIgnoreCase(sensor.getStatus())) {
            throw new SensorUnavailableException(sensorId, sensor.getStatus());
        }

        if (reading == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", "Reading body is required"))
                    .build();
        }

        // Assign UUID + timestamp if not provided by client
        SensorReading newReading = new SensorReading(reading.getValue());
        if (reading.getId() != null && !reading.getId().isBlank()) {
            newReading.setId(reading.getId());
        }

        // Append to history
        store.getReadings()
             .computeIfAbsent(sensorId, k -> new java.util.ArrayList<>())
             .add(newReading);

        // Side-effect: keep parent sensor's currentValue in sync
        sensor.setCurrentValue(newReading.getValue());

        URI location = URI.create("/api/v1/sensors/" + sensorId + "/readings");
        return Response.created(location)
                .entity(Map.of(
                        "message", "Reading recorded successfully",
                        "sensorId", sensorId,
                        "reading", newReading,
                        "updatedSensorValue", sensor.getCurrentValue()
                ))
                .build();
    }
}
