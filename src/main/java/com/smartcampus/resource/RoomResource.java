package com.smartcampus.resource;

import com.smartcampus.application.DataStore;
import com.smartcampus.exception.RoomNotEmptyException;
import com.smartcampus.model.Room;

import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.net.URI;
import java.util.*;

/**
 * Part 2 - Room Resource.
 * Manages CRUD operations for /api/v1/rooms.
 */
@Path("/rooms")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class RoomResource {

    private final DataStore store = DataStore.getInstance();

    /**
     * GET /api/v1/rooms - list all rooms
     */
    @GET
    public Response getAllRooms() {
        Collection<Room> roomList = store.getRooms().values();
        return Response.ok(roomList).build();
    }

    /**
     * POST /api/v1/rooms - create a new room
     * Returns 201 Created with Location header pointing to the new resource.
     */
    @POST
    public Response createRoom(Room room) {
        if (room == null || room.getId() == null || room.getId().isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", "Room id is required"))
                    .build();
        }
        if (store.getRooms().containsKey(room.getId())) {
            return Response.status(Response.Status.CONFLICT)
                    .entity(Map.of("error", "Room with id '" + room.getId() + "' already exists"))
                    .build();
        }
        if (room.getSensorIds() == null) {
            room.setSensorIds(new ArrayList<>());
        }
        store.getRooms().put(room.getId(), room);

        URI location = URI.create("/api/v1/rooms/" + room.getId());
        return Response.created(location)
                .entity(Map.of(
                        "message", "Room created successfully",
                        "room", room,
                        "link", location.toString()
                ))
                .build();
    }

    /**
     * GET /api/v1/rooms/{roomId} - get a specific room by ID
     */
    @GET
    @Path("/{roomId}")
    public Response getRoomById(@PathParam("roomId") String roomId) {
        Room room = store.getRooms().get(roomId);
        if (room == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("error", "Room not found: " + roomId))
                    .build();
        }
        return Response.ok(room).build();
    }

    /**
     * DELETE /api/v1/rooms/{roomId} - decommission a room.
     * Business Rule: Cannot delete a room that still has sensors assigned.
     * Throws RoomNotEmptyException (-> 409 Conflict) if sensors are present.
     *
     * Idempotency: DELETE is idempotent. If the room doesn't exist, we return 404.
     * If it does exist but has sensors, we return 409. Repeated calls on an already
     * deleted room simply return 404 each time — safe to retry.
     */
    @DELETE
    @Path("/{roomId}")
    public Response deleteRoom(@PathParam("roomId") String roomId) {
        Room room = store.getRooms().get(roomId);
        if (room == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("error", "Room not found: " + roomId))
                    .build();
        }

        // Safety check — cannot orphan sensors
        if (room.getSensorIds() != null && !room.getSensorIds().isEmpty()) {
            throw new RoomNotEmptyException(roomId, room.getSensorIds());
        }

        store.getRooms().remove(roomId);
        return Response.ok(Map.of("message", "Room '" + roomId + "' successfully decommissioned")).build();
    }
}
