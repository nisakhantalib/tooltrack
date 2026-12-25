package com.nisakhantalib.tooltrack.service;

import static com.nisakhantalib.tooltrack.testutil.TestDatabase.toolId;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nisakhantalib.tooltrack.model.Role;
import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.ToolStatus;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.model.WorkOrderStatus;
import com.nisakhantalib.tooltrack.testutil.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.Transactional;

@SpringJUnitConfig(TestDatabase.class)
@Transactional
class WorkOrderServiceTest {
    @Autowired WorkOrderService workOrders;
    @Autowired ToolService tools;
    @Autowired JdbcTemplate jdbc;

    private NewWorkOrder input(int toolId, String type) {
        return new NewWorkOrder(String.valueOf(toolId), type, "Recertify after expiry", null, "HIGH", "Kumar Selvam",
            workOrders.today().plusDays(2).toString());
    }

    private static final Actor TECHNICIAN = new Actor("Kumar Selvam", Role.TECHNICIAN);
    private static final Actor SUPERVISOR = new Actor("Farah Nadia", Role.SUPERVISOR);

    private WorkOrder finish(WorkOrder w) {
        workOrders.changeStatus(w.getId(), "IN_PROGRESS", TECHNICIAN);
        return workOrders.changeStatus(w.getId(), "DONE", SUPERVISOR);
    }

    @Test
    void openingAWorkOrderTakesAnAvailableToolOutOfService() {
        int toolId = toolId(jdbc, "MWD-2215");
        WorkOrder w = workOrders.create(input(toolId, "CERTIFICATION"), "Farah Nadia");
        assertEquals(WorkOrderStatus.OPEN, w.getStatus());
        assertEquals(ToolStatus.IN_MAINTENANCE, tools.get(toolId).getStatus());
    }

    @Test
    void finishingACertificationRenewsTheCertificateAndReleasesTheTool() {
        int toolId = toolId(jdbc, "MWD-2215");               // certificate expired 4 days ago
        WorkOrder done = finish(workOrders.create(input(toolId, "CERTIFICATION"), "Farah Nadia"));
        assertEquals(WorkOrderStatus.DONE, done.getStatus());

        Tool t = tools.get(toolId);
        assertEquals(workOrders.today().plusMonths(WorkOrderService.CERTIFICATE_MONTHS), t.getCertDue());
        assertEquals(ToolStatus.AVAILABLE, t.getStatus());
        assertTrue(t.isReady(), "expired tool is now ready to deploy");
        assertEquals("STATUS", tools.history(toolId).get(0).getEventType());
    }

    @Test
    void aRepairDoesNotRenewTheCertificate() {
        int toolId = toolId(jdbc, "MWD-2215");
        finish(workOrders.create(input(toolId, "REPAIR"), null));
        Tool t = tools.get(toolId);
        assertEquals(ToolStatus.AVAILABLE, t.getStatus());
        assertTrue(t.isCertExpired());
        assertFalse(t.isReady());
    }

    @Test
    void toolStaysInMaintenanceWhileAnotherWorkOrderIsOpen() {
        int toolId = toolId(jdbc, "MTR-3105");
        WorkOrder first = workOrders.create(input(toolId, "REPAIR"), null);
        workOrders.create(input(toolId, "CERTIFICATION"), null);
        finish(first);
        assertEquals(ToolStatus.IN_MAINTENANCE, tools.get(toolId).getStatus());
    }

    @Test
    void workMustStartBeforeItIsDone() {
        WorkOrder w = workOrders.create(input(toolId(jdbc, "MTR-3105"), "REPAIR"), null);
        RuleException e = assertThrows(RuleException.class, () -> workOrders.changeStatus(w.getId(), "DONE", TECHNICIAN));
        assertTrue(e.getMessage().contains("from Open to Done"), e.getMessage());
    }

    @Test
    void toolsOnAJobOrInTransitCanNotTakeAWorkOrder() {
        assertThrows(RuleException.class, () -> workOrders.create(input(toolId(jdbc, "WL-1057"), "REPAIR"), null));
        assertThrows(RuleException.class, () -> workOrders.create(input(toolId(jdbc, "PCE-7014"), "REPAIR"), null));
    }

    @Test
    void validationReportsEveryBadField() {
        ValidationException e = assertThrows(ValidationException.class, () -> workOrders.create(
            new NewWorkOrder("", "PAINTING", " ", null, "URGENT", "", workOrders.today().minusDays(1).toString()), null));
        assertEquals(6, e.getFieldErrors().size(), e.getFieldErrors().toString());
    }

    @Test
    void listDefaultsToOpenWorkAndPages() {
        Page<WorkOrder> page = workOrders.list("OPEN_ALL", null, null, 1);
        assertTrue(page.getItems().stream().noneMatch(w -> w.getStatus().isClosed()));
        assertTrue(page.getItems().size() <= WorkOrderService.PAGE_SIZE);
        Page<WorkOrder> all = workOrders.list(null, null, null, 1);
        assertEquals(24, all.getTotal());
        assertEquals(2, all.getTotalPages());
    }

    @Test
    void onlyASupervisorCanSignOffACertification() {
        int toolId = toolId(jdbc, "MWD-2215");
        WorkOrder w = workOrders.create(input(toolId, "CERTIFICATION"), "Kumar Selvam");
        workOrders.changeStatus(w.getId(), "IN_PROGRESS", TECHNICIAN);
        RuleException e = assertThrows(RuleException.class, () -> workOrders.changeStatus(w.getId(), "DONE", TECHNICIAN));
        assertTrue(e.getMessage().contains("supervisor"), e.getMessage());
        assertTrue(tools.get(toolId).isCertExpired(), "certificate not renewed by the refused attempt");
        assertEquals(WorkOrderStatus.DONE, workOrders.changeStatus(w.getId(), "DONE", SUPERVISOR).getStatus());
    }

    @Test
    void aTechnicianCanFinishARepairButNotCancelOne() {
        WorkOrder w = workOrders.create(input(toolId(jdbc, "MTR-3105"), "REPAIR"), "Kumar Selvam");
        assertThrows(RuleException.class, () -> workOrders.changeStatus(w.getId(), "CANCELLED", TECHNICIAN));
        workOrders.changeStatus(w.getId(), "IN_PROGRESS", TECHNICIAN);
        assertEquals(WorkOrderStatus.DONE, workOrders.changeStatus(w.getId(), "DONE", TECHNICIAN).getStatus());
    }
}
