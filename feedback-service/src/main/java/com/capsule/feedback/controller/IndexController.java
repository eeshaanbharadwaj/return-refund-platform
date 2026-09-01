package com.capsule.feedback.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
public class IndexController {

    @GetMapping("/")
    public Map<String, Object> index() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "Feedback Service");
        response.put("version", "1.0.0");
        response.put("description", "Customer Feedback Microservice for Return & Refund Platform");
        response.put("endpoints", Map.of(
            "submit feedback", "POST /api/feedback",
            "get feedback by id", "GET /api/feedback/{id}",
            "get feedback by return request", "GET /api/feedback/return/{returnRequestId}",
            "get all feedback", "GET /api/feedback",
            "operations dashboard", "GET /api/feedback/operations/dashboard",
            "delete feedback", "DELETE /api/feedback/{id}",
            "swagger docs", "/swagger-ui.html",
            "health check", "/actuator/health"
        ));
        return response;
    }
}