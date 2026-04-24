package com.smartcampus.exception;

import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Part 5.4 - Global catch-all Exception Mapper.
 * Intercepts ANY unhandled Throwable and returns a safe HTTP 500 response.
 * Raw stack traces are NEVER exposed to clients - logged server-side only.
 * WebApplicationException (e.g., 404 from JAX-RS) is re-thrown untouched.
 */
@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOGGER = Logger.getLogger(GlobalExceptionMapper.class.getName());

    @Override
    public Response toResponse(Throwable throwable) {
        // Let JAX-RS own WebApplicationExceptions pass through
        if (throwable instanceof WebApplicationException) {
            return ((WebApplicationException) throwable).getResponse();
        }

        // Log full stack trace server-side for debugging - never sent to client
        LOGGER.log(Level.SEVERE, "Unhandled exception caught by global safety net", throwable);

        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of(
                        "status", 500,
                        "error", "Internal Server Error",
                        "message", "An unexpected error occurred on the server. " +
                                   "Please contact the API administrator. Error reference: " +
                                   throwable.getClass().getSimpleName()
                ))
                .build();
    }
}
