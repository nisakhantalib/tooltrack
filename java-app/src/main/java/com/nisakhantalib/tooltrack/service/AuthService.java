package com.nisakhantalib.tooltrack.service;

import com.nisakhantalib.tooltrack.dao.UserDao;
import com.nisakhantalib.tooltrack.model.AppUser;
import com.nisakhantalib.tooltrack.model.SignInRecord;
import com.nisakhantalib.tooltrack.security.Passwords;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sign-in rules. Five wrong passwords in a row lock the account for 15 minutes. Every attempt is logged.
 * The message for an unknown user and a wrong password is the same, so the form doesn't reveal which usernames exist.
 */
@Service
public class AuthService {
    public static final int MAX_FAILED = 5;
    public static final int LOCK_MINUTES = 15;
    static final String WRONG = "Wrong username or password.";
    /** Checked when the username doesn't exist, so the answer takes as long as for a real account. */
    private static final String DUMMY_HASH = Passwords.hash("not-a-real-password");

    private final UserDao users;
    private final Clock clock;

    public AuthService(UserDao users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    /** The signed-in account if the username and password are right; otherwise throws with a message for the form. */
    @Transactional(noRollbackFor = SignInException.class)
    public AppUser signIn(String username, String password, String ip) {
        LocalDateTime now = LocalDateTime.now(clock);
        String name = Inputs.text(username).toLowerCase();
        if (name.isEmpty() || password == null || password.isEmpty()) throw new SignInException("Enter your username and password.");
        if (name.length() > 30) name = name.substring(0, 30);

        Optional<AppUser> found = users.findByUsername(name);
        if (found.isEmpty()) {
            Passwords.verify(password, DUMMY_HASH);
            users.logSignIn(name, "UNKNOWN_USER", ip, now);
            throw new SignInException(WRONG);
        }
        AppUser u = found.get();
        if (!u.active()) {
            users.logSignIn(name, "INACTIVE", ip, now);
            throw new SignInException(WRONG);
        }
        if (u.isLockedAt(now)) {
            users.logSignIn(name, "LOCKED", ip, now);
            throw new SignInException("This account is locked after " + MAX_FAILED + " wrong passwords. Try again after "
                + u.getLockedUntilText() + ", or ask a supervisor to unlock it.");
        }
        if (!Passwords.verify(password, u.passwordHash())) {
            boolean lockNow = u.failedLogins() + 1 >= MAX_FAILED;
            users.recordFailure(u.id(), lockNow ? now.plusMinutes(LOCK_MINUTES) : null);
            users.logSignIn(name, lockNow ? "LOCKED_NOW" : "WRONG_PASSWORD", ip, now);
            if (lockNow) throw new SignInException("Too many wrong passwords. The account is locked for " + LOCK_MINUTES + " minutes.");
            int left = MAX_FAILED - u.failedLogins() - 1;
            throw new SignInException(WRONG + (left <= 2 ? " " + left + " attempt(s) left before the account locks." : ""));
        }
        users.recordSuccess(u.id(), now);
        users.logSignIn(name, "SUCCESS", ip, now);
        return u;
    }

    /** The account behind a valid sign-in cookie, if it still exists and is active. */
    public Optional<AppUser> activeUser(String username) {
        return users.findByUsername(username).filter(AppUser::active);
    }

    public List<AppUser> allUsers() { return users.findAll(); }

    public List<SignInRecord> recentSignIns(int limit) { return users.recentSignIns(limit); }

    @Transactional
    public AppUser unlock(String username) {
        AppUser u = users.findByUsername(username).orElseThrow(() -> new NotFoundException("User " + username + " not found"));
        users.unlock(u.id());
        users.logSignIn(u.username(), "UNLOCKED", null, LocalDateTime.now(clock));
        return users.findByUsername(username).orElseThrow();
    }

    public static class SignInException extends RuntimeException {
        public SignInException(String message) { super(message); }
    }
}
