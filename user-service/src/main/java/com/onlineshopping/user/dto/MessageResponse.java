package com.onlineshopping.user.dto;

import java.time.LocalDateTime;

/**
 * Structured message response for operations such as deleting a user.
 */
public class MessageResponse {

    private LocalDateTime timestamp;
    private String message;
    private Long resourceId;

    public MessageResponse() {
    }

    public MessageResponse(String message, Long resourceId) {
        this.timestamp = LocalDateTime.now();
        this.message = message;
        this.resourceId = resourceId;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Long getResourceId() {
        return resourceId;
    }

    public void setResourceId(Long resourceId) {
        this.resourceId = resourceId;
    }
}
