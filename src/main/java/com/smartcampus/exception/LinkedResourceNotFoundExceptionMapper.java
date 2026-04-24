package com.smartcampus.exception;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.util.Map;

/**
 * Part 5.2 - Maps LinkedResourceNotFoundException to HTTP 422 Unprocessable Entity.
 */
@Provider
public class LinkedResourceNotFoundExceptionMapper implements ExceptionMapper<LinkedResourceNotFoundException> {

    @Override
    public Response toResponse(LinkedResourceNotFoundException ex) {
        return Response.status(422)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of(
                        "status", 422,
                        "error", "Unprocessable Entity",
                        "message", "The request payload is syntactically valid JSON, but it references " +
                                   "a " + ex.getResourceType() + " with id '" + ex.getResourceId() +
                                   "' which does not exist in the system. " +
                                   "Please verify the referenced resource before retrying.",
                        "missingResource", ex.getResourceType(),
                        "missingId", ex.getResourceId()
                ))
                .build();
    }
}
