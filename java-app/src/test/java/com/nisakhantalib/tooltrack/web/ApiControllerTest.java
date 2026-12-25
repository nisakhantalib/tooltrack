package com.nisakhantalib.tooltrack.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nisakhantalib.tooltrack.config.WebConfig;
import com.nisakhantalib.tooltrack.testutil.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** The REST API through the full Spring MVC stack (interceptors, JSON, error handler) on the H2 sample data. */
@SpringJUnitWebConfig({TestDatabase.class, WebConfig.class})
@Transactional
class ApiControllerTest {
    private static final String KEY = "dev-key";   // the default when API_KEY is not set
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
        return b.header("X-API-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private int id(String serial) { return TestDatabase.toolId(jdbc, serial); }

    @Test
    void listsToolsWithReadinessFields() throws Exception {
        mvc.perform(get("/api/tools").param("status", "IN_TRANSIT"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].status").value("IN_TRANSIT"))
            .andExpect(jsonPath("$[0]", hasKey("certDaysLeft")))
            .andExpect(jsonPath("$[0]", hasKey("ready")));
    }

    @Test
    void summaryHasTheDashboardNumbers() throws Exception {
        mvc.perform(get("/api/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalTools").value(24))
            .andExpect(jsonPath("$.byStatus.ON_JOB").value(6))
            .andExpect(jsonPath("$.expiredCount").value(2));
    }

    @Test
    void writesNeedTheApiKey() throws Exception {
        mvc.perform(post("/api/tools/" + id("MTR-3105") + "/dispatch").contentType(MediaType.APPLICATION_JSON).content("{\"rig\":\"Rig Kenari-A\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tools/" + id("MTR-3105") + "/dispatch").header("X-API-Key", "wrong")
                .contentType(MediaType.APPLICATION_JSON).content("{\"rig\":\"Rig Kenari-A\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void dispatchReturnsTheUpdatedTool() throws Exception {
        mvc.perform(json(post("/api/tools/" + id("MTR-3105") + "/dispatch"), "{\"rig\":\"Rig Kenari-A\",\"actor\":\"Farah Nadia\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ON_JOB"))
            .andExpect(jsonPath("$.location").value("Rig Kenari-A"));
    }

    @Test
    void expiredCertificateBlocksDispatchWith409() throws Exception {
        mvc.perform(json(post("/api/tools/" + id("MWD-2215") + "/dispatch"), "{\"rig\":\"Rig Kenari-A\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error", containsString("certificate expired")));
    }

    @Test
    void createsAWorkOrderWith201AndLocation() throws Exception {
        String body = "{\"toolId\":" + id("MWD-2215") + ",\"type\":\"CERTIFICATION\",\"title\":\"Recertify\","
            + "\"priority\":\"HIGH\",\"assignee\":\"Kumar Selvam\",\"dueDate\":\"2099-01-31\"}";
        mvc.perform(json(post("/api/work-orders"), body))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", containsString("/api/work-orders/")))
            .andExpect(jsonPath("$.status").value("OPEN"))
            .andExpect(jsonPath("$.dueDate").value("2099-01-31"));
    }

    @Test
    void badWorkOrderInputGives400WithFieldErrors() throws Exception {
        mvc.perform(json(post("/api/work-orders"), "{\"toolId\":\"abc\",\"title\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fields.toolId").exists())
            .andExpect(jsonPath("$.fields.title").exists());
        mvc.perform(json(post("/api/work-orders"), "not json"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void illegalWorkflowStepGives409() throws Exception {
        int open = jdbc.queryForObject("SELECT MIN(id) FROM work_order WHERE status = 'OPEN'", Integer.class);
        mvc.perform(json(patch("/api/work-orders/" + open + "/status"), "{\"status\":\"DONE\"}"))
            .andExpect(status().isConflict());
        mvc.perform(json(patch("/api/work-orders/" + open + "/status"), "{\"status\":\"IN_PROGRESS\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void transferRequestApproveThenShip() throws Exception {
        String body = "{\"toolId\":" + id("MTR-3122") + ",\"toBaseId\":3,\"eta\":\"2099-01-10\",\"requestedBy\":\"Farah Nadia\"}";
        String location = mvc.perform(json(post("/api/transfers"), body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("REQUESTED"))
            .andExpect(header().string("Location", containsString("/api/transfers/")))
            .andReturn().getResponse().getHeader("Location");
        String transferId = location.substring(location.lastIndexOf('/') + 1);
        mvc.perform(json(post("/api/transfers/" + transferId + "/ship"), "{}"))
            .andExpect(status().isConflict());
        mvc.perform(json(post("/api/transfers/" + transferId + "/approve"), "{\"actor\":\"Farah Nadia\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error", containsString("another supervisor")));
        mvc.perform(json(post("/api/transfers/" + transferId + "/approve"), "{\"actor\":\"Jonathan Lee\"}"))
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.approvedBy").value("Jonathan Lee"));
        mvc.perform(json(post("/api/transfers/" + transferId + "/ship"), "{}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SHIPPED"));
        mvc.perform(get("/api/tools/" + id("MTR-3122")))
            .andExpect(jsonPath("$.status").value("IN_TRANSIT"))
            .andExpect(jsonPath("$.location", endsWith("Miri Base")));
    }

    @Test
    void unknownIdsGive404() throws Exception {
        mvc.perform(get("/api/tools/9999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/transfers/9999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/work-orders/9999")).andExpect(status().isNotFound());
    }

    @Test
    void createToolReturns201OrFieldErrors() throws Exception {
        mvc.perform(json(post("/api/tools"), "{\"serialNo\":\"CTI-6099\",\"toolType\":\"Coiled tubing injector head\","
                + "\"category\":\"Well intervention\",\"baseCode\":\"LBN\",\"certDue\":\"2099-06-30\",\"actor\":\"Import\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.serialNo").value("CTI-6099"))
            .andExpect(jsonPath("$.status").value("AVAILABLE"));
        mvc.perform(json(post("/api/tools"), "{\"serialNo\":\"CTI-6099\",\"toolType\":\"x\",\"category\":\"y\",\"baseCode\":\"LBN\",\"certDue\":\"2099-06-30\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fields.serialNo", containsString("already")));
    }
}
