# Feedback Service

Customer Feedback Microservice for the Return & Refund Platform.

## Overview

The Feedback Service allows customers to submit 1-5 star ratings and comments only after their refund has been completed. Feedback is stored in MongoDB and displayed on the Operations Dashboard with average ratings, recent feedback, and customer comments.

## Features

- **Post-Refund Feedback**: Customers can only submit feedback after refund completion (stage=REFUNDED, refundStatus=PAID)
- **1-5 Star Rating System**: Validated rating input with min/max constraints
- **Comment Support**: Optional text comments for detailed feedback
- **Operations Dashboard**: Aggregated analytics including average rating, rating distribution, recent feedback, and comments
- **Duplicate Prevention**: One feedback per return request
- **RESTful API**: Full CRUD operations with validation
- **MongoDB Integration**: Persistent storage using Spring Data MongoDB

## Technology Stack

- Java 17
- Spring Boot 3.3.4
- Spring Data MongoDB
- Spring Validation
- SpringDoc OpenAPI (Swagger)
- Maven

## API Endpoints

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/feedback` | POST | Submit customer feedback |
| `/api/feedback/{id}` | GET | Get feedback by ID |
| `/api/feedback/return/{returnRequestId}` | GET | Get feedback by return request ID |
| `/api/feedback` | GET | Get all feedback (admin) |
| `/api/feedback/operations/dashboard` | GET | Get operations dashboard analytics |
| `/api/feedback/{id}` | DELETE | Delete feedback (admin) |
| `/swagger-ui.html` | GET | Interactive API documentation |
| `/actuator/health` | GET | Health check endpoint |

## Data Model

### CustomerFeedback

```json
{
  "id": "string (MongoDB ObjectId)",
  "returnRequestId": "string",
  "orderId": "string",
  "itemName": "string",
  "rating": "integer (1-5)",
  "comment": "string (optional)",
  "customerEmail": "string",
  "submittedAt": "datetime"
}
```

## Configuration

### Application Properties

```properties
server.port=8082
spring.data.mongodb.host=localhost
spring.data.mongodb.port=27017
spring.data.mongodb.database=capsule_feedback
return.service.url=http://localhost:8080
```

## Running the Service

### Local Development

```bash
cd feedback-service
mvn clean spring-boot:run
```

The service will start on port 8082.

### Using Docker

```bash
docker build -t feedback-service .
docker run -p 8082:8082 feedback-service
```

## Testing

```bash
mvn test
```

## Integration Points

1. **Return Service Integration**: Validates refund completion before allowing feedback submission
2. **Frontend Integration**: React components submit feedback via REST API
3. **Operations Dashboard**: Provides aggregated feedback analytics

## Business Rules

- Feedback can only be submitted when return stage is `REFUNDED` and refund status is `PAID`
- One feedback submission per return request
- Rating must be between 1 and 5 stars
- Comments are optional but encouraged
- Operations dashboard shows aggregated data for internal use only

## Error Handling

- `400 Bad Request`: Invalid input or refund not completed
- `404 Not Found`: Feedback not found
- `409 Conflict`: Duplicate feedback for same return request
- `500 Internal Server Error`: Unexpected server errors