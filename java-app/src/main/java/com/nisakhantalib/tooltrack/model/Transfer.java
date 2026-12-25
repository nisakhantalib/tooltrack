package com.nisakhantalib.tooltrack.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Moving one tool from one base to another, with a reference such as TRF-00007 for the paperwork. */
public class Transfer {
    private int id;
    private int toolId;
    private String toolSerial;
    private String toolType;
    private LocalDate toolCertDue;
    private int fromBaseId;
    private String fromBaseName;
    private int toBaseId;
    private String toBaseName;
    private TransferStatus status;
    private String requestedBy;
    private LocalDateTime requestedAt;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private LocalDate eta;
    private LocalDateTime shippedAt;
    private LocalDateTime receivedAt;
    private String note;
    private boolean late;

    public String getReference() { return String.format("TRF-%05d", id); }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getToolId() { return toolId; }
    public void setToolId(int toolId) { this.toolId = toolId; }
    public String getToolSerial() { return toolSerial; }
    public void setToolSerial(String toolSerial) { this.toolSerial = toolSerial; }
    public String getToolType() { return toolType; }
    public void setToolType(String toolType) { this.toolType = toolType; }
    public LocalDate getToolCertDue() { return toolCertDue; }
    public void setToolCertDue(LocalDate toolCertDue) { this.toolCertDue = toolCertDue; }
    public int getFromBaseId() { return fromBaseId; }
    public void setFromBaseId(int fromBaseId) { this.fromBaseId = fromBaseId; }
    public String getFromBaseName() { return fromBaseName; }
    public void setFromBaseName(String fromBaseName) { this.fromBaseName = fromBaseName; }
    public int getToBaseId() { return toBaseId; }
    public void setToBaseId(int toBaseId) { this.toBaseId = toBaseId; }
    public String getToBaseName() { return toBaseName; }
    public void setToBaseName(String toBaseName) { this.toBaseName = toBaseName; }
    public TransferStatus getStatus() { return status; }
    public void setStatus(TransferStatus status) { this.status = status; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public String getApprovedText() { return Fmt.dateTime(approvedAt); }
    public LocalDate getEta() { return eta; }
    public void setEta(LocalDate eta) { this.eta = eta; }
    public LocalDateTime getShippedAt() { return shippedAt; }
    public void setShippedAt(LocalDateTime shippedAt) { this.shippedAt = shippedAt; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    /** Shipped and past its ETA but not yet received. */
    public boolean isLate() { return late; }
    public void setLate(boolean late) { this.late = late; }

    public String getRequestedText() { return Fmt.dateTime(requestedAt); }
    public String getShippedText() { return Fmt.dateTime(shippedAt); }
    public String getReceivedText() { return Fmt.dateTime(receivedAt); }
    public String getEtaText() { return Fmt.date(eta); }
    public String getToolCertDueText() { return Fmt.date(toolCertDue); }
}
