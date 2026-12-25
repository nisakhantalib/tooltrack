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
import com.nisakhantalib.tooltrack.security.SessionToken;
import java.time.Instant;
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

/** The JSP pages' controllers: sign-in, roles, models, redirects, CSRF protection, the PDFs and the CSV export. */
@SpringJUnitWebConfig({TestDatabase.class, WebConfig.class})
@Transactional
class PageControllerTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired SessionToken tokens;
    private MockMvc mvc;
    private Cookie csrfCookie;
    private String csrf;

    @BeforeEach
    void setUp() throws Exception {
        // Every request is signed in as Farah (supervisor) unless a test sends another TT_AUTH cookie.
        mvc = MockMvcBuilders.webAppContextSetup(context).defaultRequest(get("/").cookie(signedIn("farah", "SUPERVISOR", "Farah Nadia"))).build();
        MvcResult first = mvc.perform(get("/tools")).andReturn();
        csrf = (String) first.getModelAndView().getModel().get("csrf");
        csrfCookie = first.getResponse().getCookie("TT_CSRF");
    }

    private int id(String serial) { return TestDatabase.toolId(jdbc, serial); }

    private Cookie signedIn(String username, String role, String fullName) {
        return new Cookie(SessionToken.COOKIE, tokens.issue(username, role, fullName, Instant.now().plusSeconds(3600)));
    }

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

    // ---- Sign-in and roles ----

    @Test
    void withoutSigningInAPageGoesToTheLoginPageAndComesBack() throws Exception {
        MockMvc anonymous = MockMvcBuilders.webAppContextSetup(context).build();
        anonymous.perform(get("/tools?status=ON_JOB"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?next=%2Ftools%3Fstatus%3DON_JOB"));
        anonymous.perform(get("/health")).andExpect(status().isOk());
        anonymous.perform(get("/api/summary")).andExpect(status().isOk());
    }

    @Test
    void anEditedSignInCookieIsTreatedAsSignedOut() throws Exception {
        MockMvc anonymous = MockMvcBuilders.webAppContextSetup(context).build();
        String good = tokens.issue("viewer", "VIEWER", "Guest Viewer", Instant.now().plusSeconds(600));
        String bad = good.substring(0, good.length() - 2) + (good.endsWith("AA") ? "BB" : "AA");
        anonymous.perform(get("/tools").cookie(new Cookie(SessionToken.COOKIE, bad))).andExpect(status().is3xxRedirection());
    }

    @Test
    void signingInSetsTheCookieAndRedirectsToTheRequestedPage() throws Exception {
        MockMvc anonymous = MockMvcBuilders.webAppContextSetup(context).build();
        MvcResult form = anonymous.perform(get("/login")).andExpect(status().isOk()).andReturn();
        String token = (String) form.getModelAndView().getModel().get("csrf");
        Cookie csrfC = form.getResponse().getCookie("TT_CSRF");
        MvcResult r = anonymous.perform(post("/login").cookie(csrfC).param("_csrf", token)
                .param("username", "aiman").param("password", "demo1234").param("next", "/transfers"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/transfers")).andReturn();
        Cookie auth = r.getResponse().getCookie(SessionToken.COOKIE);
        assertEquals("/", auth.getPath(), "the PHP module under /analytics reads it too");
        assertEquals(true, auth.isHttpOnly());
        assertEquals("aiman", tokens.verify(auth.getValue(), Instant.now()).orElseThrow().username());
    }

    @Test
    void aWrongPasswordShowsTheFormAgainWith401() throws Exception {
        MockMvc anonymous = MockMvcBuilders.webAppContextSetup(context).build();
        MvcResult form = anonymous.perform(get("/login")).andReturn();
        anonymous.perform(post("/login").cookie(form.getResponse().getCookie("TT_CSRF"))
                .param("_csrf", (String) form.getModelAndView().getModel().get("csrf"))
                .param("username", "aiman").param("password", "wrong"))
            .andExpect(status().isUnauthorized())
            .andExpect(model().attribute("error", containsString("Wrong username or password")));
    }

    @Test
    void theNextParameterCanNotSendPeopleToAnotherSite() {
        assertEquals("/", AuthController.safeNext("https://evil.example"));
        assertEquals("/", AuthController.safeNext("//evil.example"));
        assertEquals("/", AuthController.safeNext("/\\evil.example"));
        assertEquals("/tools?status=ON_JOB", AuthController.safeNext("/tools?status=ON_JOB"));
    }

    @Test
    void aViewerCanReadButNotChange() throws Exception {
        Cookie viewer = signedIn("viewer", "VIEWER", "Guest Viewer");
        mvc.perform(get("/tools").cookie(viewer)).andExpect(status().isOk());
        mvc.perform(post("/tools/dispatch").cookie(viewer, csrfCookie).param("_csrf", csrf)
                .param("id", String.valueOf(id("MTR-3105"))).param("rig", "Rig Kenari-A"))
            .andExpect(status().isForbidden());
        mvc.perform(get("/work-orders/new").cookie(viewer)).andExpect(status().isForbidden());
    }

    @Test
    void aTechnicianCanNotApproveATransferOrOpenTheTeamPage() throws Exception {
        Cookie aiman = signedIn("aiman", "TECHNICIAN", "Aiman Hakim");
        int requested = jdbc.queryForObject("SELECT id FROM transfer WHERE status = 'REQUESTED'", Integer.class);
        mvc.perform(post("/transfers/approve").cookie(aiman, csrfCookie).param("_csrf", csrf).param("id", String.valueOf(requested)))
            .andExpect(status().isForbidden());
        mvc.perform(get("/team").cookie(aiman)).andExpect(status().isForbidden());
    }

    @Test
    void theRoleComesFromTheDatabaseNotTheCookie() throws Exception {
        // A cookie claiming SUPERVISOR for a technician account still gets technician rights.
        Cookie claims = signedIn("aiman", "SUPERVISOR", "Aiman Hakim");
        mvc.perform(get("/team").cookie(claims)).andExpect(status().isForbidden());
    }

    @Test
    void aSupervisorApprovesAndTheirNameIsRecorded() throws Exception {
        int requested = jdbc.queryForObject("SELECT id FROM transfer WHERE status = 'REQUESTED'", Integer.class);
        mvc.perform(post("/transfers/approve").cookie(csrfCookie).param("_csrf", csrf).param("id", String.valueOf(requested)))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attribute("flashOk", containsString("approved")));
        assertEquals("Farah Nadia", jdbc.queryForObject("SELECT approved_by FROM transfer WHERE id = ?", String.class, requested));
    }

    @Test
    void actionsAreRecordedUnderTheSignedInName() throws Exception {
        int toolId = id("MTR-3105");
        mvc.perform(post("/tools/dispatch").cookie(signedIn("aiman", "TECHNICIAN", "Aiman Hakim"), csrfCookie).param("_csrf", csrf)
                .param("id", String.valueOf(toolId)).param("rig", "Rig Kenari-A").param("actor", "Someone Else"))
            .andExpect(status().is3xxRedirection());
        assertEquals("Aiman Hakim", jdbc.queryForObject(
            "SELECT actor FROM tool_event WHERE tool_id = ? ORDER BY id DESC LIMIT 1", String.class, toolId));
    }

    @Test
    void supervisorsCanUnlockAnAccount() throws Exception {
        jdbc.update("UPDATE app_user SET failed_logins = 5, locked_until = ? WHERE username = 'kumar'",
            java.sql.Timestamp.valueOf(java.time.LocalDateTime.now().plusMinutes(10)));
        mvc.perform(get("/team")).andExpect(status().isOk()).andExpect(model().attributeExists("users", "signIns"));
        mvc.perform(post("/team/unlock").cookie(csrfCookie).param("_csrf", csrf).param("username", "kumar"))
            .andExpect(redirectedUrl("/team"));
        assertEquals(0, jdbc.queryForObject("SELECT failed_logins FROM app_user WHERE username = 'kumar'", Integer.class));
    }

    // ---- Activity log ----

    @Test
    void activityCsvIsExcelSafe() throws Exception {
        int toolId = id("MTR-3105");
        jdbc.update("INSERT INTO tool_event (tool_id, event_type, description, actor) VALUES (?, 'NOTE', '=HYPERLINK(\"x\")', 'Farah Nadia')", toolId);
        String csv = mvc.perform(get("/activity.csv").param("type", "NOTE"))
            .andExpect(status().isOk())
            .andExpect(content().contentType("text/csv;charset=UTF-8"))
            .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\")\""), csv);
    }

    @Test
    void activityPageShowsFilterErrorsInsteadOfFailing() throws Exception {
        mvc.perform(get("/activity").param("from", "2026-12-31").param("to", "2026-01-01"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("filterError", containsString("before")));
    }
}
