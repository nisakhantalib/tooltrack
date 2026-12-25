package com.nisakhantalib.tooltrack.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;

/** Plain unit tests for the workflow rules and the readiness check, with no database. */
class ModelRulesTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    private Tool tool(ToolStatus status, LocalDate certDue) {
        Tool t = new Tool();
        t.setSerialNo("MWD-0001");
        t.setStatus(status);
        t.setCertDue(certDue);
        t.computeForDate(TODAY);
        return t;
    }

    @Test
    void workOrderMovesOpenToInProgressToDone() {
        assertEquals(EnumSet.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CANCELLED), WorkOrderStatus.OPEN.nextAllowed());
        assertTrue(WorkOrderStatus.IN_PROGRESS.canMoveTo(WorkOrderStatus.DONE));
        assertFalse(WorkOrderStatus.OPEN.canMoveTo(WorkOrderStatus.DONE), "work has to start before it is done");
        assertTrue(WorkOrderStatus.DONE.nextAllowed().isEmpty());
        assertTrue(WorkOrderStatus.CANCELLED.isClosed());
    }

    @Test
    void transferNeedsApprovalAndShippedCanOnlyBeReceived() {
        assertFalse(TransferStatus.REQUESTED.canMoveTo(TransferStatus.SHIPPED), "approval comes first");
        assertTrue(TransferStatus.REQUESTED.canMoveTo(TransferStatus.APPROVED));
        assertTrue(TransferStatus.APPROVED.canMoveTo(TransferStatus.SHIPPED));
        assertTrue(TransferStatus.REQUESTED.canMoveTo(TransferStatus.CANCELLED));
        assertTrue(TransferStatus.APPROVED.canMoveTo(TransferStatus.CANCELLED));
        assertTrue(TransferStatus.APPROVED.isPending());
        assertEquals(EnumSet.of(TransferStatus.RECEIVED), TransferStatus.SHIPPED.nextAllowed());
        assertTrue(TransferStatus.SHIPPED.isOpen());
        assertFalse(TransferStatus.RECEIVED.isOpen());
    }

    @Test
    void certificateDaysAreCountedFromToday() {
        assertTrue(tool(ToolStatus.AVAILABLE, TODAY.minusDays(1)).isCertExpired());
        Tool dueToday = tool(ToolStatus.AVAILABLE, TODAY);
        assertFalse(dueToday.isCertExpired(), "a certificate is still valid on its due date");
        assertTrue(dueToday.isCertExpiringSoon());
        assertTrue(tool(ToolStatus.AVAILABLE, TODAY.plusDays(30)).isCertExpiringSoon());
        assertFalse(tool(ToolStatus.AVAILABLE, TODAY.plusDays(31)).isCertExpiringSoon());
        assertEquals(18, tool(ToolStatus.AVAILABLE, TODAY.plusDays(18)).getCertDaysLeft());
    }

    @Test
    void readyMeansAvailableValidCertificateAndNothingOpen() {
        assertTrue(tool(ToolStatus.AVAILABLE, TODAY.plusDays(90)).isReady());
        assertFalse(tool(ToolStatus.ON_JOB, TODAY.plusDays(90)).isReady());
        assertFalse(tool(ToolStatus.AVAILABLE, TODAY.minusDays(4)).isReady(), "expired certificate");

        Tool withWork = tool(ToolStatus.AVAILABLE, TODAY.plusDays(90));
        withWork.setOpenWorkOrders(1);
        assertFalse(withWork.isReady(), "open work order");

        Tool moving = tool(ToolStatus.AVAILABLE, TODAY.plusDays(90));
        moving.setPendingTransfer(true);
        assertFalse(moving.isReady(), "transfer waiting to ship");
    }

    @Test
    void referencesArePadded() {
        WorkOrder w = new WorkOrder();
        w.setId(42);
        assertEquals("WO-00042", w.getReference());
        Transfer x = new Transfer();
        x.setId(7);
        assertEquals("TRF-00007", x.getReference());
    }

    @Test
    void overdueOnlyWhileOpen() {
        WorkOrder w = new WorkOrder();
        w.setStatus(WorkOrderStatus.OPEN);
        w.setDueDate(TODAY.minusDays(1));
        assertTrue(w.isOverdueOn(TODAY));
        w.setStatus(WorkOrderStatus.DONE);
        assertFalse(w.isOverdueOn(TODAY));
    }
}
