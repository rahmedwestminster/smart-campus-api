package com.smartcampus.resource;

import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.util.HashMap;
import java.util.Map;

/**
 * Part 1.2 - Discovery endpoint at GET /api/v1
 * Returns API metadata including versioning, contact info, and resource links (HATEOAS).
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
public class DiscoveryResource {

    @GET
    public Response discover() {
        Map<String, Object> discovery = new HashMap<>();
        discovery.put("api", "Smart Campus Sensor & Room Management API");
        discovery.put("version", "1.0.0");
        discovery.put("description", "RESTful API for managing campus rooms and IoT sensors.");
        discovery.put("contact", Map.of(
                "name", "Smart Campus Admin",
                "email", "admin@smartcampus.ac.uk",
                "module", "5COSC022W Client-Server Architectures"
        ));
        discovery.put("links", Map.of(
                "self",     "/api/v1",
                "rooms",    "/api/v1/rooms",
                "sensors",  "/api/v1/sensors"
        ));
        return Response.ok(discovery).build();
    }
}
