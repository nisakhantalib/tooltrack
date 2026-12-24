package com.nisakhantalib.tooltrack.service;

import com.nisakhantalib.tooltrack.model.Base;
import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.ToolStatus;
import com.nisakhantalib.tooltrack.model.Transfer;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.model.WorkOrderStatus;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Numbers for the dashboard, the readiness report and the /api/summary endpoint. */
@Service
public class DashboardService {
    private final ToolService toolService;
    private final WorkOrderService workOrderService;

    public DashboardService(ToolService toolService, WorkOrderService workOrderService) {
        this.toolService = toolService;
        this.workOrderService = workOrderService;
    }

    public Map<String, Object> summary() {
        LocalDate today = toolService.today();
        List<Tool> tools = toolService.list(null, null, null, null);
        List<WorkOrder> workOrders = workOrderService.all();
        List<Transfer> transfers = toolService.transfers(null, null);

        Map<String, Integer> byStatus = new LinkedHashMap<>();
        for (ToolStatus s : ToolStatus.values()) byStatus.put(s.name(), 0);
        tools.forEach(t -> byStatus.merge(t.getStatus().name(), 1, Integer::sum));

        long ready = tools.stream().filter(Tool::isReady).count();
        long atBase = tools.stream().filter(t -> t.getStatus() != ToolStatus.ON_JOB).count();
        List<Tool> expired = tools.stream().filter(Tool::isCertExpired).sorted(Comparator.comparing(Tool::getCertDue)).toList();
        List<Tool> expiring = tools.stream().filter(Tool::isCertExpiringSoon).sorted(Comparator.comparing(Tool::getCertDue)).toList();
        List<WorkOrder> overdue = workOrders.stream().filter(WorkOrder::isOverdue).sorted(Comparator.comparing(WorkOrder::getDueDate)).toList();
        List<WorkOrder> open = workOrders.stream().filter(w -> !w.getStatus().isClosed()).toList();
        List<Transfer> lateTransfers = transfers.stream().filter(Transfer::isLate).toList();
        List<Transfer> inFlight = transfers.stream().filter(x -> x.getStatus().isOpen()).toList();

        // Tools per base, split by status, for the stacked bar chart.
        List<Map<String, Object>> perBase = new ArrayList<>();
        for (Base b : toolService.bases()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("base", b.getName());
            row.put("code", b.getCode());
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (ToolStatus s : ToolStatus.values()) {
                counts.put(s.name(), (int) tools.stream().filter(t -> t.getBaseId() == b.getId() && t.getStatus() == s).count());
            }
            row.put("counts", counts);
            row.put("ready", (int) tools.stream().filter(t -> t.getBaseId() == b.getId() && t.isReady()).count());
            perBase.add(row);
        }

        // Work orders completed in each of the last 6 months, and the average days from opening to done.
        Map<String, Integer> completedByMonth = new LinkedHashMap<>();
        YearMonth now = YearMonth.from(today);
        for (int i = 5; i >= 0; i--) {
            YearMonth m = now.minusMonths(i);
            String key = m.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + m.getYear();
            completedByMonth.put(key, (int) workOrders.stream()
                .filter(w -> w.getStatus() == WorkOrderStatus.DONE && w.getCompletedAt() != null
                    && YearMonth.from(w.getCompletedAt()).equals(m)).count());
        }
        double avgDays = workOrders.stream()
            .filter(w -> w.getStatus() == WorkOrderStatus.DONE && w.getCompletedAt() != null)
            .mapToDouble(w -> Duration.between(w.getCreatedAt(), w.getCompletedAt()).toHours() / 24.0)
            .average().orElse(0);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("asOf", today.toString());
        m.put("totalTools", tools.size());
        m.put("byStatus", byStatus);
        m.put("ready", ready);
        m.put("atBase", atBase);
        m.put("readinessPercent", atBase == 0 ? 0 : Math.round(ready * 100.0 / atBase));
        m.put("expiredCount", expired.size());
        m.put("expiringCount", expiring.size());
        m.put("openWorkOrders", open.size());
        m.put("overdueWorkOrders", overdue.size());
        m.put("transfersInFlight", inFlight.size());
        m.put("lateTransfers", lateTransfers.size());
        m.put("avgTurnaroundDays", Math.round(avgDays * 10) / 10.0);
        m.put("perBase", perBase);
        m.put("completedByMonth", completedByMonth);
        m.put("expired", expired);
        m.put("expiring", expiring);
        m.put("overdue", overdue);
        m.put("late", lateTransfers);
        return m;
    }
}
