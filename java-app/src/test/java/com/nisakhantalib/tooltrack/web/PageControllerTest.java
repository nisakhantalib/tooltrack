package com.nisakhantalib.tooltrack.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nisakhantalib.tooltrack.config.WebConfig;
import com.nisakhantalib.tooltrack.testutil.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** The JSP pages' controllers: models, redirects, CSRF protection and the PDF downloads. */
@SpringJUnitWebConfig({TestDatabase.class, WebConfig.class})
@Transactional
class PageControllerTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    private MockMvc mvc;
    private Cookie csrfCookie;
    private String csrf;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        MvcResult first = mvc.perform(get("/tools")).andReturn();
        csrf = (String) first.getModelAndView().getModel().get("csrf");
        csrfCookie = first.getResponse().getCookie("TT_CSRF");
    }

    private int id(String serial) { return TestDatabase.toolId(jdbc, serial); }

    @Test
    void dashboardRendersWithChartsAndSummary() throws Exception {
        mvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(forwardedUrl("/WEB-INF/jsp/dashboard.jsp"))
            .andExpect(model().attribute("baseChart", startsWith("<svg")))
            .andExpect(model().attribute("s", hasEntry("totalTools", 24)));
    }

    @Test
    void toolsPageFiltersByStatus() throws Exception {
        mvc.perform(get("/tools").param("status", "ON_JOB"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("tools", hasSize(6)));
    }

    @Test
    void postsWithoutTheCsrfTokenAreRejected() throws Exception {
        mvc.perform(post("/tools/dispatch").cookie(csrfCookie).param("id", String.valueOf(id("MTR-3105"))).param("rig", "Rig Kenari-A"))
            .andExpect(status().isForbidden());
    }

    @Test
    void dispatchFromThePageRedirectsWithAMessage() throws Exception {
        int toolId = id("MTR-3105");
        mvc.perform(post("/tools/dispatch").cookie(csrfCookie).param("_csrf", csrf)
                .param("id", String.valueOf(toolId)).param("rig", "Rig Kenari-A").param("actor", "Farah Nadia"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/tools/view?id=" + toolId))
            .andExpect(flash().attribute("flashOk", containsString("Rig Kenari-A")));
    }

    @Test
    void blockedDispatchShowsTheReason() throws Exception {
        mvc.perform(post("/tools/dispatch").cookie(csrfCookie).param("_csrf", csrf)
                .param("id", String.valueOf(id("MWD-2215"))).param("rig", "Rig Kenari-A"))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attribute("flashError", containsString("certificate expired")));
    }

    @Test
    void invalidWorkOrderFormComesBackWith400AndErrors() throws Exception {
        mvc.perform(post("/work-orders/new").cookie(csrfCookie).param("_csrf", csrf).param("toolId", "").param("title", ""))
            .andExpect(status().isBadRequest())
            .andExpect(forwardedUrl("/WEB-INF/jsp/work-order-form.jsp"))
            .andExpect(model().attributeExists("errors"));
    }

    @Test
    void unknownToolGives404() throws Exception {
        mvc.perform(get("/tools/view").param("id", "9999")).andExpect(status().isNotFound());
    }

    @Test
    void readinessReportDownloadsAsPdf() throws Exception {
        byte[] pdf = mvc.perform(get("/reports/readiness.pdf"))
            .andExpect(status().isOk())
            .andExpect(content().contentType("application/pdf"))
            .andReturn().getResponse().getContentAsByteArray();
        assertEquals("%PDF", new String(pdf, 0, 4));
    }

    @Test
    void transferNoteDownloadsAsPdf() throws Exception {
        mvc.perform(get("/transfers/note.pdf").param("id", "1"))
            .andExpect(status().isOk())
            .andExpect(content().contentType("application/pdf"));
    }

    @Test
    void csrfTokenIsInACookieNotASession() throws Exception {
        MvcResult r = mvc.perform(get("/tools")).andReturn();
        assertEquals(null, r.getRequest().getSession(false), "no server session is created");
        Cookie c = r.getResponse().getCookie("TT_CSRF");
        assertEquals(r.getModelAndView().getModel().get("csrf"), c.getValue());
        assertEquals(true, c.isHttpOnly());
    }

    @Test
    void flashMessageSurvivesTheRedirectInACookie() throws Exception {
        int toolId = id("MTR-3105");
        MvcResult post = mvc.perform(post("/tools/dispatch").cookie(csrfCookie).param("_csrf", csrf)
                .param("id", String.valueOf(toolId)).param("rig", "Rig Kenari-A"))
            .andExpect(status().is3xxRedirection()).andReturn();
        Cookie flash = post.getResponse().getCookie("TT_FLASH");
        // The next request may reach another copy of the app: only the cookie carries the message
        // (a query string, as a browser sends it: Spring matches flash messages to the redirect URL's query)
        mvc.perform(get("/tools/view?id=" + toolId).cookie(csrfCookie, flash))
            .andExpect(model().attribute("flashOk", containsString("sent to Rig Kenari-A")));
    }
}
