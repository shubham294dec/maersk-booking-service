Maersk Reactive Booking Microservice

This Spring Boot application provides two reactive microservice endpoints built using Spring WebFlux (Java 17) and MongoDB for handling container bookings, adhering to a TDD approach.

Key Features

Reactive Programming: Built on Spring WebFlux, using Mono and Flux throughout.

External Service Integration: Uses WebClient with a robust reactive retry mechanism.

MongoDB Persistence: Reactive persistence with custom, atomic, auto-incrementing bookingRef generation.

Input Validation: Strict validation on all incoming DTOs using Jakarta Validation annotations.

Java 17 Features: Utilizes Java Records for concise DTOs.

Test Coverage: Includes full unit and integration tests using WebTestClient and MockWebServer.

Prerequisites

Java 17+

Maven 3.6+

MongoDB Instance: A running MongoDB server (local or remote).

Setup and Running

1. Database Configuration

Ensure your MongoDB instance is running. The default configuration in src/main/resources/application.yml is:

spring:
data:
mongodb:
uri: mongodb://localhost:27017/maersk_booking_db


Adjust the uri if your MongoDB connection details are different.

2. Build the Application

Use Maven to compile and package the application:

mvn clean install


3. Run the Application

Execute the packaged JAR file:

java -jar target/booking-service-0.0.1-SNAPSHOT.jar


The service will start on http://localhost:8080.

API Endpoints (OpenAPI Specification)

HTTP Method

Path

Description

POST

/api/bookings/checkAvailable

Checks container availability via an external service.

POST

/api/bookings/

Creates a new booking and returns a unique bookingRef.

Endpoint Details

1. Check Container Availability (POST /api/bookings/checkAvailable)

This endpoint acts as a proxy, calling the configured external service and applying reactive retry logic on connection or 5xx failures.

Input Body:

{
"containerType" : "DRY",
"containerSize" : 20,
"origin" : "Southampton",
"destination" : "Singapore",
"quantity" : 5
}


Successful Response (200 OK):

{
"available": true
}


2. Create Booking (POST /api/bookings/)

This endpoint validates the request, generates an atomic, auto-incrementing bookingRef (starting at 957000001), and persists the data in the MongoDB maersk_bookings collection with snake_case field names.

Input Body:

{
"containerType" : "REEFER",
"containerSize" : 40,
"origin" : "Shanghai",
"destination" : "London",
"quantity" : 1,
"timestamp" : "2020-10-12T13:53:09Z"
}


Successful Response (201 CREATED):

{
"bookingRef": "957000001"
}


Error Handling: Any internal database errors are logged and result in a generic 500 INTERNAL SERVER ERROR response: {"message": "Sorry there was a problem processing your request"}.

Running Tests

To run the full suite of unit and integration tests:

mvn test


The test suite achieves high coverage, including mocking the external service interaction (MockWebServer) and verifying the reactive retry behavior.
