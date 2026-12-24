package com.nisakhantalib.tooltrack.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** One serialised oilfield tool, for example MWD tool MWD-2215 at Labuan Base. */
public class Tool {
    private int id;
    private String serialNo;
    private String toolType;
    private String category;
    private int baseId;
    private String baseCode;
    private String baseName;
    private ToolStatus status;
    private String location;
    private LocalDate certDue;
    private LocalDate lastService;
    private long certDaysLeft;
    private boolean pendingTransfer;
    private int openWorkOrders;

    /** Fills the fields that depend on today's date. */
    public void computeForDate(LocalDate today) {
        certDaysLeft = ChronoUnit.DAYS.between(today, certDue);
    }

    public boolean isCertExpired() { return certDaysLeft < 0; }
    public boolean isCertExpiringSoon() { return certDaysLeft >= 0 && certDaysLeft <= 30; }

    /** Ready to deploy: at a base, available, certificate valid, nothing open against it. */
    public boolean isReady() {
        return status == ToolStatus.AVAILABLE && !isCertExpired() && !pendingTransfer && openWorkOrders == 0;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }
    public String getToolType() { return toolType; }
    public void setToolType(String toolType) { this.toolType = toolType; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public int getBaseId() { return baseId; }
    public void setBaseId(int baseId) { this.baseId = baseId; }
    public String getBaseCode() { return baseCode; }
    public void setBaseCode(String baseCode) { this.baseCode = baseCode; }
    public String getBaseName() { return baseName; }
    public void setBaseName(String baseName) { this.baseName = baseName; }
    public ToolStatus getStatus() { return status; }
    public void setStatus(ToolStatus status) { this.status = status; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public LocalDate getCertDue() { return certDue; }
    public void setCertDue(LocalDate certDue) { this.certDue = certDue; }
    public LocalDate getLastService() { return lastService; }
    public void setLastService(LocalDate lastService) { this.lastService = lastService; }
    public long getCertDaysLeft() { return certDaysLeft; }
    public boolean isPendingTransfer() { return pendingTransfer; }
    public void setPendingTransfer(boolean pendingTransfer) { this.pendingTransfer = pendingTransfer; }
    public int getOpenWorkOrders() { return openWorkOrders; }
    public void setOpenWorkOrders(int openWorkOrders) { this.openWorkOrders = openWorkOrders; }

    public String getCertDueText() { return Fmt.date(certDue); }
    public String getLastServiceText() { return Fmt.date(lastService); }
}
