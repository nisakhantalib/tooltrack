package com.nisakhantalib.tooltrack.service;

/** Raw input for a new work order from the form or the API. Strings, so each bad field gets its own message. */
public record NewWorkOrder(String toolId, String type, String title, String description, String priority,
                           String assignee, String dueDate) { }
