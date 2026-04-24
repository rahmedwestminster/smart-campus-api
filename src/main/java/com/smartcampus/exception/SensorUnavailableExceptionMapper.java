package com.smartcampus.exception;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.util.Map;

/**
 * Part 5.3 - Maps SensorUnavailableException to HTTP 403 Forbidden.
 */
@Provider
public class SensorUnavailableExceptionMapper implements ExceptionMapper<SensorUnavailableException> {

    @Override
    public Response toResponse(SensorUnavailableException ex) {
        return Response.status(Response.Status.FORBIDDEN)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of(
                        "status", 403,
                        "error", "Forbidden",
                        "message", "Sensor '" + ex.getSensorId() + "' is physically unavailable " +
                                   "(current status: " + ex.getStatus() + "). " +
                                   "New readings cannot be posted until the sensor is back ONLINE or ACTIVE.",
                        "sensorId", ex.getSensorId(),
                        "currentStatus", ex.getStatus()
                ))
                .build();
    }
}
