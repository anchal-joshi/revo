package com.revo.support;

import com.revo.category.repository.CategoryRepository;
import com.revo.common.mail.EmailService;
import com.revo.user.entity.User;
import com.revo.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Map;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

    protected static final String PASSWORD = "StrongPassword123!";

    @Value("${local.server.port}")
    private int port;

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected CategoryRepository categoryRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Replaces the real email sender so tests can read the verification token. */
    @MockitoBean
    protected EmailService emailService;

    protected ApiClient api;

    private String cachedPasswordHash;

    @BeforeEach
    void resetDatabase() {
        // Never wipe anything except the dedicated test database
        if (!datasourceUrl.contains("revo_test")) {
            throw new IllegalStateException(
                    "Refusing to run: the test database URL must contain 'revo_test' but is " + datasourceUrl);
        }
        jdbc.execute("TRUNCATE TABLE users CASCADE");
        api = new ApiClient(port);
    }

    // ---------- Helpers ----------

    /** A verified, active user. Created directly in the database, so tests start fast. */
    protected User createUser(String email) {
        if (cachedPasswordHash == null) {
            cachedPasswordHash = passwordEncoder.encode(PASSWORD);
        }
        User user = new User("Test " + email, email, cachedPasswordHash,
                "+9779812345678", "Kathmandu", "Kathmandu Metropolitan City", null);
        user.markEmailVerified();
        return userRepository.save(user);
    }

    protected User createAdmin(String email) {
        User user = createUser(email);
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", user.getId());
        return user;
    }

    protected ApiResult login(String email) {
        return login(email, PASSWORD);
    }

    protected ApiResult login(String email, String password) {
        return api.post("/auth/login", Map.of("email", email, "password", password), null);
    }

    /** Logs in with the standard test password and returns the access token. */
    protected String token(String email) {
        ApiResult result = login(email);
        if (result.status() != 200) {
            throw new IllegalStateException("Login failed for " + email + ": " + result.body());
        }
        return result.str("data.accessToken");
    }
}