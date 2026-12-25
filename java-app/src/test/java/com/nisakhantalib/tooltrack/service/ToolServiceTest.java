package com.nisakhantalib.tooltrack.service;

import static com.nisakhantalib.tooltrack.testutil.TestDatabase.toolId;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nisakhantalib.tooltrack.model.Role;
import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.ToolEvent;
import com.nisakhantalib.tooltrack.model.ToolStatus;
import com.nisakhantalib.tooltrack.model.Transfer;
import com.nisakhantalib.tooltrack.model.TransferStatus;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.model.WorkOrderStatus;
import com.nisakhantalib.tooltrack.model.WorkOrderType;
import com.nisakhantalib.tooltrack.testutil.TestDatabase;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.Transactional;

/** Integration tests: real ToolService and DAOs against H2 loaded with the sample data. Each test is rolled back. */
@SpringJUnitConfig(TestDatabase.class)
@Transactional
class ToolServiceTest {
    @Autowired ToolService tools;
    @Autowired JdbcTemplate jdbc;

    private static final Actor FARAH = new Actor("Farah Nadia", Role.SUPERVISOR);
    private static final Actor JONATHAN = new Actor("Jonathan Lee", Role.SUPERVISOR);
    private static final Actor AIMAN = new Actor("Aiman Hakim", Role.TECHNICIAN);

    private int id(String serial) { return toolId(jdbc, serial); }

    @Test
    void dispatchSendsAReadyToolToTheRig() {
        Tool t = tools.dispatch(id("MTR-3105"), "Rig Kenari-A", "Farah Nadia");
        assertEquals(ToolStatus.ON_JOB, t.getStatus());
        assertEquals("Rig Kenari-A", t.getLocation());
        assertEquals("DISPATCHED", tools.history(t.getId()).get(0).getEventType());
    }

    @Test
    void dispatchIsBlockedWhenTheCertificateHasExpired() {
        RuleException e = assertThrows(RuleException.class, () -> tools.dispatch(id("MWD-2215"), "Rig Seroja-1", "Farah Nadia"));
        assertTrue(e.getMessage().contains("certificate expired"), e.getMessage());
        assertEquals(ToolStatus.AVAILABLE, tools.get(id("MWD-2215")).getStatus(), "nothing changed");
    }

    @Test
    void dispatchIsBlockedWhileATransferWaitsToShip() {
        RuleException e = assertThrows(RuleException.class, () -> tools.dispatch(id("WL-1042"), "Rig Kenari-A", null));
        assertTrue(e.getMessage().contains("transfer"), e.getMessage());
    }

    @Test
    void dispatchIsBlockedForAToolAlreadyOnAJob() {
        assertThrows(RuleException.class, () -> tools.dispatch(id("WL-1057"), "Rig Kenari-A", null));
    }

    @Test
    void dispatchNeedsARigName() {
        ValidationException e = assertThrows(ValidationException.class, () -> tools.dispatch(id("MTR-3105"), "  ", null));
        assertTrue(e.getFieldErrors().containsKey("rig"));
    }

    @Test
    void returningFromAJobOpensAPostJobInspection() {
        int toolId = id("WL-1057");
        WorkOrder w = tools.returnFromJob(toolId, "Jonathan Lee");
        assertEquals(WorkOrderType.POST_JOB_INSPECTION, w.getType());
        assertEquals(WorkOrderStatus.OPEN, w.getStatus());
        assertEquals(tools.today().plusDays(ToolService.POST_JOB_INSPECTION_DAYS), w.getDueDate());
        Tool t = tools.get(toolId);
        assertEquals(ToolStatus.IN_MAINTENANCE, t.getStatus());
        assertEquals(1, t.getOpenWorkOrders());
        assertFalse(t.isReady());
    }

    @Test
    void transferGoesRequestedApprovedShippedReceivedAndMovesTheTool() {
        int toolId = id("MTR-3122");                       // Kemaman Supply Base
        Transfer x = tools.requestTransfer(String.valueOf(toolId), "3", tools.today().plusDays(4).toString(), "Farah Nadia", "For Miri job");
        assertEquals(TransferStatus.REQUESTED, x.getStatus());
        assertTrue(tools.get(toolId).isPendingTransfer());

        x = tools.approve(x.getId(), JONATHAN);
        assertEquals(TransferStatus.APPROVED, x.getStatus());
        assertEquals("Jonathan Lee", x.getApprovedBy());
        assertTrue(tools.get(toolId).isPendingTransfer(), "still waiting to ship");

        x = tools.ship(x.getId(), "Aiman Hakim");
        assertEquals(TransferStatus.SHIPPED, x.getStatus());
        Tool moving = tools.get(toolId);
        assertEquals(ToolStatus.IN_TRANSIT, moving.getStatus());
        assertEquals("In transit to Miri Base", moving.getLocation());

        x = tools.receive(x.getId(), "Siti Rahmah");
        assertEquals(TransferStatus.RECEIVED, x.getStatus());
        Tool arrived = tools.get(toolId);
        assertEquals(ToolStatus.AVAILABLE, arrived.getStatus());
        assertEquals("Miri Base", arrived.getBaseName());
        assertFalse(arrived.isPendingTransfer());
    }

    @Test
    void aShippedTransferCanNotBeCancelled() {
        int shipped = jdbc.queryForObject("SELECT MIN(id) FROM transfer WHERE status = 'SHIPPED'", Integer.class);
        assertThrows(RuleException.class, () -> tools.cancel(shipped, FARAH));
    }

    @Test
    void cancellingARequestLeavesTheToolWhereItIs() {
        int requested = jdbc.queryForObject("SELECT id FROM transfer WHERE status = 'REQUESTED'", Integer.class);
        Transfer x = tools.cancel(requested, FARAH);
        assertEquals(TransferStatus.CANCELLED, x.getStatus());
        Tool t = tools.get(id("WL-1042"));
        assertEquals("Miri Base", t.getBaseName());
        assertFalse(t.isPendingTransfer());
    }

    @Test
    void transferToTheSameBaseOrInThePastIsRejected() {
        int toolId = id("MTR-3122");                       // already at base 2
        ValidationException e = assertThrows(ValidationException.class, () ->
            tools.requestTransfer(String.valueOf(toolId), "2", tools.today().minusDays(1).toString(), "", null));
        assertEquals(List.of("toBaseId", "eta", "requestedBy").stream().sorted().toList(),
            e.getFieldErrors().keySet().stream().sorted().toList());
    }

    @Test
    void onlyAvailableToolsCanBeTransferred() {
        assertThrows(RuleException.class, () ->
            tools.requestTransfer(String.valueOf(id("JAR-4417")), "3", tools.today().plusDays(3).toString(), "Farah Nadia", null));
    }

    @Test
    void lateShippedTransfersAreFlagged() {
        List<Transfer> late = tools.transfers("SHIPPED", null).stream().filter(Transfer::isLate).toList();
        assertEquals(1, late.size());
        assertEquals("PCE-7014", late.get(0).getToolSerial());
    }

    @Test
    void filtersByStatusBaseAndSearch() {
        assertEquals(6, tools.list("ON_JOB", null, null, null).size());
        assertTrue(tools.list(null, null, null, "mwd").stream().allMatch(t -> t.getSerialNo().startsWith("MWD")));
        assertTrue(tools.list(null, "1", null, null).stream().allMatch(t -> t.getBaseId() == 1));
        assertThrows(ValidationException.class, () -> tools.list("BROKEN", null, null, null));
    }

    @Test
    void unknownToolIsNotFound() {
        assertThrows(NotFoundException.class, () -> tools.get(9999));
    }

    @Test
    void aTransferCanNotShipBeforeASupervisorApprovesIt() {
        int requested = jdbc.queryForObject("SELECT id FROM transfer WHERE status = 'REQUESTED'", Integer.class);
        RuleException e = assertThrows(RuleException.class, () -> tools.ship(requested, "Aiman Hakim"));
        assertTrue(e.getMessage().contains("requested"), e.getMessage());
    }

    @Test
    void theRequesterCanNotApproveTheirOwnTransfer() {
        int requested = jdbc.queryForObject("SELECT id FROM transfer WHERE status = 'REQUESTED'", Integer.class); // by Jonathan Lee
        RuleException e = assertThrows(RuleException.class, () -> tools.approve(requested, JONATHAN));
        assertTrue(e.getMessage().contains("another supervisor"), e.getMessage());
        assertEquals(TransferStatus.APPROVED, tools.approve(requested, FARAH).getStatus());
        assertEquals("Transfer " + String.format("TRF-%05d", requested) + " approved", tools.history(id("WL-1042")).get(0).getDescription());
    }

    @Test
    void aTechnicianCanNotApproveOrCancel() {
        int requested = jdbc.queryForObject("SELECT id FROM transfer WHERE status = 'REQUESTED'", Integer.class);
        assertThrows(RuleException.class, () -> tools.approve(requested, AIMAN));
        assertThrows(RuleException.class, () -> tools.cancel(requested, AIMAN));
        assertEquals(TransferStatus.REQUESTED, tools.transfer(requested).getStatus());
    }

    @Test
    void anApprovedTransferStillBlocksDispatch() {
        int requested = jdbc.queryForObject("SELECT id FROM transfer WHERE status = 'REQUESTED'", Integer.class);
        tools.approve(requested, FARAH);
        assertThrows(RuleException.class, () -> tools.dispatch(id("WL-1042"), "Rig Kenari-A", "Aiman Hakim"));
    }

    @Test
    void createAddsAToolAsAvailableWithAHistoryLine() {
        Tool t = tools.create("ESP-5540", "Electric submersible pump", "Artificial lift", "mri",
            tools.today().plusDays(200).toString(), tools.today().minusDays(3).toString(), "Import script");
        assertEquals(ToolStatus.AVAILABLE, t.getStatus());
        assertEquals("Miri Base", t.getBaseName());
        ToolEvent first = tools.history(t.getId()).get(0);
        assertEquals("CREATED", first.getEventType());
        assertEquals("Import script", first.getActor());
    }

    @Test
    void createRejectsDuplicatesBadSerialsUnknownBasesAndFutureService() {
        ValidationException dup = assertThrows(ValidationException.class, () ->
            tools.create("WL-1042", "Wireline logging tool", "Wireline", "MRI", "2027-01-01", null, "x"));
        assertTrue(dup.getFieldErrors().get("serialNo").contains("already"));
        ValidationException bad = assertThrows(ValidationException.class, () ->
            tools.create("wl1042", "", "", "XYZ", "31/12/2027", tools.today().plusDays(1).toString(), "x"));
        assertEquals(List.of("baseCode", "category", "certDue", "lastService", "serialNo", "toolType"),
            bad.getFieldErrors().keySet().stream().sorted().toList());
    }

    @Test
    void activityFiltersByPersonTypeAndDate() {
        List<ToolEvent> all = tools.activity(null, null, null, null);
        assertFalse(all.isEmpty());
        String someone = all.get(0).getActor();
        assertTrue(tools.activity(someone, null, null, null).stream().allMatch(e -> e.getActor().equals(someone)));
        assertTrue(tools.activity(null, "TRANSFER", null, null).stream().allMatch(e -> e.getEventType().equals("TRANSFER")));
        String tomorrow = tools.today().plusDays(1).toString();
        assertTrue(tools.activity(null, null, tomorrow, null).isEmpty());
        assertThrows(ValidationException.class, () -> tools.activity(null, null, tomorrow, tools.today().toString()));
    }
}
