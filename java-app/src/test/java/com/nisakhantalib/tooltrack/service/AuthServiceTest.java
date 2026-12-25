package com.nisakhantalib.tooltrack.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nisakhantalib.tooltrack.model.AppUser;
import com.nisakhantalib.tooltrack.model.Role;
import com.nisakhantalib.tooltrack.security.Passwords;
import com.nisakhantalib.tooltrack.service.AuthService.SignInException;
import com.nisakhantalib.tooltrack.testutil.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.Transactional;

/** Sign-in rules against the database: success, wrong passwords, lockout, unlock, unknown and inactive accounts. */
@SpringJUnitConfig(TestDatabase.class)
@Transactional
class AuthServiceTest {
    @Autowired AuthService auth;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void addTestAccount() {
        // A low iteration count keeps the tests fast; the rules are the same.
        jdbc.update("INSERT INTO app_user (username, full_name, role, password_hash) VALUES (?, ?, ?, ?)",
            "tester", "Test Person", "TECHNICIAN", Passwords.hash("right-password", 1000));
    }

    private String lastOutcome() {
        return jdbc.queryForObject("SELECT outcome FROM sign_in_log ORDER BY id DESC LIMIT 1", String.class);
    }

    @Test
    void theRightPasswordSignsInAndIsLogged() {
        AppUser u = auth.signIn(" Tester ", "right-password", "10.0.0.1");
        assertEquals(Role.TECHNICIAN, u.role());
        assertEquals("SUCCESS", lastOutcome());
    }

    @Test
    void theSeededDemoAccountsWork() {
        assertEquals(Role.SUPERVISOR, auth.signIn("farah", "demo1234", null).role());
    }

    @Test
    void unknownUserAndWrongPasswordGetTheSameMessage() {
        SignInException unknown = assertThrows(SignInException.class, () -> auth.signIn("nobody", "x", null));
        assertEquals("UNKNOWN_USER", lastOutcome());
        SignInException wrong = assertThrows(SignInException.class, () -> auth.signIn("tester", "x", null));
        assertEquals("WRONG_PASSWORD", lastOutcome());
        assertEquals(unknown.getMessage(), wrong.getMessage());
    }

    @Test
    void fiveWrongPasswordsLockTheAccountEvenForTheRightPassword() {
        for (int i = 0; i < AuthService.MAX_FAILED - 1; i++) assertThrows(SignInException.class, () -> auth.signIn("tester", "nope", null));
        SignInException locking = assertThrows(SignInException.class, () -> auth.signIn("tester", "nope", null));
        assertTrue(locking.getMessage().contains("locked"), locking.getMessage());
        assertEquals("LOCKED_NOW", lastOutcome());

        assertThrows(SignInException.class, () -> auth.signIn("tester", "right-password", null));
        assertEquals("LOCKED", lastOutcome());

        auth.unlock("tester");
        assertEquals("tester", auth.signIn("tester", "right-password", null).username());
    }

    @Test
    void theWarningAppearsWhenTwoAttemptsAreLeft() {
        for (int i = 0; i < 2; i++) assertThrows(SignInException.class, () -> auth.signIn("tester", "nope", null));
        SignInException third = assertThrows(SignInException.class, () -> auth.signIn("tester", "nope", null));
        assertTrue(third.getMessage().contains("2 attempt(s) left"), third.getMessage());
    }

    @Test
    void anInactiveAccountCanNotSignIn() {
        jdbc.update("UPDATE app_user SET active = FALSE WHERE username = 'tester'");
        assertThrows(SignInException.class, () -> auth.signIn("tester", "right-password", null));
        assertEquals("INACTIVE", lastOutcome());
        assertTrue(auth.activeUser("tester").isEmpty(), "an existing cookie stops working too");
    }

    @Test
    void emptyInputIsRefusedWithoutTouchingTheDatabase() {
        assertThrows(SignInException.class, () -> auth.signIn("", "", null));
    }
}
