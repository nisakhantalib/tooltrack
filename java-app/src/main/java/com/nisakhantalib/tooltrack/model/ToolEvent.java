package com.nisakhantalib.tooltrack.model;

import java.time.LocalDateTime;

/** One line in a tool's history, for example "Shipped from Kemaman Supply Base to Miri Base". */
public class ToolEvent {
    private final int id;
    private final int toolId;
    private final String toolSerial;
    private final LocalDateTime eventTime;
    private final String eventType;
    private final String description;
    private final String actor;

    public ToolEvent(int id, int toolId, String toolSerial, LocalDateTime eventTime, String eventType, String description, String actor) {
        this.id = id; this.toolId = toolId; this.toolSerial = toolSerial; this.eventTime = eventTime;
        this.eventType = eventType; this.description = description; this.actor = actor;
    }

    public int getId() { return id; }
    public int getToolId() { return toolId; }
    public String getToolSerial() { return toolSerial; }
    public LocalDateTime getEventTime() { return eventTime; }
    public String getEventType() { return eventType; }
    public String getDescription() { return description; }
    public String getActor() { return actor; }

    public String getWhen() { return Fmt.dateTime(eventTime); }
}
