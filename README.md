# Smart Campus Sensor & Room Management API

**Module:** 5COSC022W – Client-Server Architectures  
**Student:** [Your Name / Student ID]  
**Tech Stack:** Java 11, JAX-RS (Jersey 2.39.1), Grizzly HTTP Server, Jackson JSON

---

## API Overview

This project implements a RESTful API for the University of Westminster's "Smart Campus" initiative. It manages **Rooms** and **Sensors** (CO2, Temperature, Occupancy, etc.) deployed across the campus. The API is versioned under `/api/v1` and follows REST architectural principles including proper HTTP status codes, JSON responses, resource nesting, and HATEOAS-style discovery.

### Resource Hierarchy

```
GET  /api/v1                              → Discovery / metadata
GET  /api/v1/rooms                        → List all rooms
POST /api/v1/rooms                        → Create a room
GET  /api/v1/rooms/{roomId}               → Get room by ID
DEL  /api/v1/rooms/{roomId}               → Delete room (403 if sensors present)

GET  /api/v1/sensors                      → List sensors (optional ?type= filter)
POST /api/v1/sensors                      → Register sensor (validates roomId)
GET  /api/v1/sensors/{sensorId}           → Get sensor by ID

GET  /api/v1/sensors/{sensorId}/readings  → Get sensor reading history
POST /api/v1/sensors/{sensorId}/readings  → Append a new reading
```

---

## Build & Run Instructions

### Prerequisites
- Java 11 or higher
- Apache Maven 3.6+

### Step 1 – Clone the repository
```bash
git clone https://github.com/[your-username]/smart-campus-api.git
cd smart-campus-api
```

### Step 2 – Build the executable JAR
```bash
mvn clean package
```
This produces `target/smart-campus-api-1.0-SNAPSHOT.jar` (an uber-jar with all dependencies).

### Step 3 – Start the server
```bash
java -jar target/smart-campus-api-1.0-SNAPSHOT.jar
```
The server starts on **http://localhost:8080**. The API root is **http://localhost:8080/api/v1**.

### Step 4 – Verify it's running
```bash
curl http://localhost:8080/api/v1
```

---

## Sample curl Commands

### 1. Discover the API (GET /api/v1)
```bash
curl -X GET http://localhost:8080/api/v1 \
  -H "Accept: application/json" | python3 -m json.tool
```

### 2. Create a new Room (POST /api/v1/rooms)
```bash
curl -X POST http://localhost:8080/api/v1/rooms \
  -H "Content-Type: application/json" \
  -d '{
    "id": "LAB-202",
    "name": "Robotics Lab",
    "capacity": 20
  }' | python3 -m json.tool
```

### 3. List all Sensors filtered by type (GET /api/v1/sensors?type=CO2)
```bash
curl -X GET "http://localhost:8080/api/v1/sensors?type=CO2" \
  -H "Accept: application/json" | python3 -m json.tool
```

### 4. Register a Sensor with an invalid roomId (triggers 422)
```bash
curl -X POST http://localhost:8080/api/v1/sensors \
  -H "Content-Type: application/json" \
  -d '{
    "id": "TEMP-999",
    "type": "Temperature",
    "status": "ACTIVE",
    "currentValue": 19.0,
    "roomId": "NONEXISTENT-ROOM"
  }' | python3 -m json.tool
```

### 5. Post a reading to a MAINTENANCE sensor (triggers 403)
```bash
curl -X POST http://localhost:8080/api/v1/sensors/OCC-001/readings \
  -H "Content-Type: application/json" \
  -d '{"value": 12.5}' | python3 -m json.tool
```

### 6. Delete a room with sensors (triggers 409)
```bash
curl -X DELETE http://localhost:8080/api/v1/rooms/LIB-301 | python3 -m json.tool
```

### 7. Add a valid reading and observe currentValue update
```bash
curl -X POST http://localhost:8080/api/v1/sensors/TEMP-001/readings \
  -H "Content-Type: application/json" \
  -d '{"value": 23.7}' | python3 -m json.tool
```

---

## Report – Answers to Coursework Questions

---

### Part 1.1 – JAX-RS Resource Lifecycle

**Question:** Explain the default lifecycle of a JAX-RS Resource class. Is a new instance created per request or is it a singleton? How does this affect in-memory data management?

**Answer:**

By default, JAX-RS creates a **new instance of each Resource class for every incoming HTTP request** (request-scoped lifecycle). This means instance variables declared inside a resource class are not shared between requests — they exist only for the duration of a single request/response cycle.

This has critical implications for in-memory data management. If you store your data (e.g., a `HashMap<String, Room>`) as an instance field of the resource class, each request will see an empty, freshly constructed map, and all previously created rooms will vanish. This is a common and fatal mistake in JAX-RS development.

To preserve state across requests, data must be stored in a shared structure that lives independently of the resource classes. In this implementation, a **Singleton `DataStore` class** holds the maps (`ConcurrentHashMap<String, Room>`, etc.), and each resource class retrieves `DataStore.getInstance()` at construction time. This guarantees all requests share the same underlying data.

`ConcurrentHashMap` is used rather than a plain `HashMap` because multiple requests may arrive concurrently on different threads. A regular `HashMap` is not thread-safe — concurrent reads and writes to it can cause `ConcurrentModificationException` or silent data corruption. `ConcurrentHashMap` performs fine-grained bucket-level locking, allowing high-throughput concurrent reads while safely serialising writes. For the reading list (`List<SensorReading>`), `computeIfAbsent` is used atomically to initialise new lists without races.

---

### Part 1.2 – HATEOAS

**Question:** Why is Hypermedia (HATEOAS) considered a hallmark of advanced RESTful design, and how does it benefit client developers?

**Answer:**

HATEOAS (Hypermedia As The Engine Of Application State) is the principle that API responses should include links that guide clients to related actions and resources, rather than forcing clients to construct URLs from documentation. The discovery endpoint (`GET /api/v1`) exemplifies this by returning links to all primary resource collections.

The core benefit is that **clients become decoupled from the server's URL structure**. If the server moves a resource path, only the link in the response needs updating — clients following links dynamically adapt without code changes. This reduces the brittleness of integrations that hardcode URI patterns.

For client developers, HATEOAS enables **self-documenting APIs**: a developer can start at the discovery endpoint and navigate the entire API by following links, much like browsing a website. This lowers the learning curve and reduces the need for exhaustive external documentation. It also enables server-driven workflow — for example, a response to creating a sensor can include a link to its readings endpoint, guiding the client to the next natural action.

---

### Part 2.1 – Full Objects vs IDs in List Responses

**Question:** What are the implications of returning only IDs versus full room objects in a list response?

**Answer:**

Returning **only IDs** keeps the list payload small and fast, which is advantageous when the collection is large or when clients typically only need a subset of items. However, it forces clients to make N additional HTTP requests (one per ID) to fetch the details they need — the N+1 query problem. This increases latency, especially over mobile or high-latency networks.

Returning **full objects** increases payload size but allows clients to render a complete UI in a single round-trip. This is the better default for collections of moderate size. A good RESTful design can support both via query parameters — e.g., `?fields=id,name` for a lightweight projection, or `?expand=true` for embedded full objects — letting clients choose based on their context.

In this implementation, full room objects are returned by default, as the data is stored in memory and serialisation overhead is negligible at this scale.

---

### Part 2.2 – Idempotency of DELETE

**Question:** Is DELETE idempotent in your implementation? Justify by describing what happens on repeated DELETE requests.

**Answer:**

Yes, DELETE is idempotent in this implementation in accordance with the HTTP specification. Idempotency means that sending the same request multiple times produces the same **server state** as sending it once — the number of repetitions does not matter.

In practice:
- **First DELETE on `/api/v1/rooms/LAB-202`** (room exists, no sensors): the room is removed from the data store and HTTP 200 is returned.
- **Second DELETE on the same ID**: the room no longer exists. The server returns HTTP 404 — the state of the server is unchanged (the room is still absent). The response code differs, but the resource state is identical to after the first call.
- **DELETE on a room with sensors**: HTTP 409 is returned and the room remains. No state change occurs.

Idempotency is about server-side state, not response codes. All three scenarios are correctly idempotent: repeated calls do not cause additional deletions, duplicated side effects, or data corruption.

---

### Part 3.1 – @Consumes and Content-Type Mismatches

**Question:** What happens technically when a client sends data in `text/plain` or `application/xml` to an endpoint annotated `@Consumes(MediaType.APPLICATION_JSON)`?

**Answer:**

JAX-RS uses the `Content-Type` header to select the correct MessageBodyReader for deserialising the request body. When a client sends `Content-Type: text/plain` to a method annotated `@Consumes(MediaType.APPLICATION_JSON)`, JAX-RS cannot find a reader that matches both the declared media type and the incoming content type, so it **rejects the request before the method is even invoked**.

The JAX-RS runtime returns **HTTP 415 Unsupported Media Type** automatically. No resource method code executes. This is a clean, contract-driven rejection: the server is advertising the formats it can consume, and the client has violated that contract. This mechanism prevents malformed or unexpected data from ever reaching business logic, acting as a first line of defence for data integrity.

---

### Part 3.2 – @QueryParam vs @PathParam for Filtering

**Question:** Why is the `?type=` query parameter approach superior to embedding the filter in the URL path (`/sensors/type/CO2`) for collection filtering?

**Answer:**

Query parameters (`@QueryParam`) are semantically designed for filtering, searching, and pagination of collections, while path parameters (`@PathParam`) are designed to identify a specific resource.

The key distinctions are:

1. **Optionality**: Query parameters are naturally optional. `GET /sensors` and `GET /sensors?type=CO2` refer to the same collection resource — one unfiltered, one filtered. With a path parameter design (`/sensors/type/CO2`), the un-filtered case (`/sensors`) and the filtered case (`/sensors/type/CO2`) appear to be two entirely different resources, which is semantically wrong.

2. **Multiple filters**: Query parameters compose naturally. `?type=CO2&status=ACTIVE` adds a second filter with no URL restructuring. Path-based filtering would require a combinatorially complex URL tree.

3. **REST semantics**: A path segment identifies a resource. `/sensors/CO2` implies "the resource whose ID is CO2", not "sensors filtered by type CO2". Using path segments for filtering violates the principle of least surprise and makes the API harder to understand.

4. **Caching**: Proxies and CDNs can cache `/sensors` independently from `/sensors?type=CO2`. Path-based filtering interleaves filter state into the resource hierarchy, complicating cache keying.

---

### Part 4.1 – Sub-Resource Locator Pattern

**Question:** Discuss the architectural benefits of the Sub-Resource Locator pattern.

**Answer:**

The Sub-Resource Locator pattern allows a parent resource class to delegate handling of a nested path to a separate, dedicated class. In this API, `SensorResource` contains a method annotated with `@Path("/{sensorId}/readings")` that returns an instance of `SensorReadingResource` — no HTTP method annotation is placed on the locator method, so JAX-RS understands it as a delegation point rather than a terminal handler.

The primary architectural benefit is **separation of concerns**. Each resource class has a single, well-defined responsibility:
- `SensorResource` handles the `/sensors` collection.
- `SensorReadingResource` handles reading history for a specific sensor.

In a large API with dozens of nested paths, placing all handlers in one class creates a "God class" — thousands of lines, tangled logic, and high coupling. Sub-resource locators make each component independently readable, testable, and modifiable. A new developer can understand the readings logic without reading the entire sensor management code.

Additionally, the locator pattern enables **constructor injection**: the `SensorReadingResource` is instantiated with the `sensorId` already resolved, so all methods inside it can focus on reading/writing data for that sensor without repeatedly resolving the parent.

---

### Part 5.2 – HTTP 422 vs HTTP 404 for Missing References

**Question:** Why is HTTP 422 Unprocessable Entity more semantically accurate than 404 when the issue is a missing reference inside a valid JSON payload?

**Answer:**

HTTP 404 Not Found means the **requested URL** does not map to any resource on the server. It is a routing error — the client navigated to a path that doesn't exist.

HTTP 422 Unprocessable Entity means the **request URL is valid, the payload is syntactically correct JSON, but the semantic content of the payload is invalid** — it contains a reference to something that cannot be resolved.

When a client POSTs a new sensor with `"roomId": "NONEXISTENT-ROOM"`, the URL `/api/v1/sensors` is perfectly valid (200 GET responds on it). The JSON is syntactically correct. The problem is that the *value* inside the payload refers to a Room that doesn't exist. Returning 404 would mislead the client into thinking they navigated to the wrong URL — they did not. Returning 422 precisely communicates: "your request arrived at the right place, and I understood its structure, but I cannot process it because the referenced entity does not exist."

This precision matters for client-side error handling. A client receiving 404 might retry a different URL. A client receiving 422 knows to correct the payload value.

---

### Part 5.4 – Cybersecurity Risks of Exposing Stack Traces

**Question:** From a cybersecurity standpoint, what risks are associated with exposing Java stack traces to external API consumers?

**Answer:**

Exposing raw Java stack traces to external clients is a significant security vulnerability categorised under **CWE-209: Information Exposure Through an Error Message**. An attacker can extract:

1. **Internal class and package names** (e.g., `com.smartcampus.repository.RoomRepository`): reveals the internal architecture, making it easier to map attack surfaces.
2. **Framework and library versions** (e.g., `jersey-server-2.39.1`): allows attackers to look up known CVEs for those exact versions.
3. **File paths and line numbers** (e.g., `RoomResource.java:47`): reveals source code structure, aiding reverse engineering.
4. **Database driver or ORM details**: if present, reveals the data layer technology, enabling targeted SQL injection or schema-guessing attacks.
5. **Logic flow**: the call stack reveals the exact sequence of methods called, exposing business logic that should be opaque.

The Global `ExceptionMapper<Throwable>` in this implementation ensures that stack traces are **only ever written to the server-side log** (accessible only to authorised operators), while clients receive a generic, non-informative 500 response. This follows the principle of defence in depth and the security best practice of minimal information disclosure.

---

### Part 5.5 – JAX-RS Filters vs Manual Logging

**Question:** Why is it advantageous to use JAX-RS filters for cross-cutting concerns like logging rather than inserting `Logger.info()` calls into every resource method?

**Answer:**

Cross-cutting concerns (logging, authentication, CORS, compression) are behaviours that need to apply uniformly across all endpoints. Implementing them inline in every resource method violates the **DRY (Don't Repeat Yourself)** principle and the **Single Responsibility Principle**.

With manual `Logger.info()` insertion:
- Every resource method must be modified to add logging, and every future method must include it by convention — this is easy to forget.
- Changing the log format requires touching every method across every class.
- The resource class mixes business logic with infrastructure concerns, making it harder to read and test.

With a JAX-RS `ContainerRequestFilter` / `ContainerResponseFilter`:
- The filter is registered **once** and automatically applies to every request/response in the application.
- Adding, removing, or modifying logging requires a change in **one file only**.
- Resource classes remain focused on their business logic — they never know logging is happening.
- Filters can be selectively applied using `@NameBinding` annotations if some endpoints need different treatment.

This is the same reasoning behind Spring's `@Aspect` / AOP, servlet filters, and middleware in Express.js — centralise cross-cutting behaviour to maximise cohesion and minimise coupling.
