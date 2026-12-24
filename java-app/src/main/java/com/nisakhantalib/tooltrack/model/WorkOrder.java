package com.nisakhantalib.tooltrack.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A maintenance job on one tool: post-job inspection, repair or certification. */
public class WorkOrder {
    private int id;
    private int toolId;
    private String toolSerial;
    private String toolType;
    private String baseName;
    private WorkOrderType type;
    private String title;
    private String description;
    private Priority priority;
    private WorkOrderStatus status;
    private String assignee;
    private LocalDate dueDate;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private boolean overdue;

    public String getReference() { return String.format("WO-%05d", id); }

    public boolean isOverdueOn(LocalDate today) {
        return status != null && !status.isClosed() && dueDate != null && dueDate.isBefore(today);
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getToolId() { return toolId; }
    public void setToolId(int toolId) { this.toolId = toolId; }
    public String getToolSerial() { return toolSerial; }
    public void setToolSerial(String toolSerial) { this.toolSerial = toolSerial; }
    public String getToolType() { return toolType; }
    public void setToolType(String toolType) { this.toolType = toolType; }
    public String getBaseName() { return baseName; }
    public void setBaseName(String baseName) { this.baseName = baseName; }
    public WorkOrderType getType() { return type; }
    public void setType(WorkOrderType type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public WorkOrderStatus getStatus() { return status; }
    public void setStatus(WorkOrderStatus status) { this.status = status; }
    public String getAssignee() { return assignee; }
    public void setAssignee(String assignee) { this.assignee = assignee; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public boolean isOverdue() { return overdue; }
    public void setOverdue(boolean overdue) { this.overdue = overdue; }

    public String getDueText() { return Fmt.date(dueDate); }
    public String getCreatedText() { return Fmt.dateTime(createdAt); }
    public String getCompletedText() { return Fmt.dateTime(completedAt); }
}
