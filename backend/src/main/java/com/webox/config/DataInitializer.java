package com.webox.config;

import com.webox.common.enums.Role;
import com.webox.menu.repo.MenuRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
public class DataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final MenuRepo menuRepo;
    private final Clock clock;

    public DataInitializer(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder, MenuRepo menuRepo, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.menuRepo = menuRepo;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        Long adminId = ensureUser("admin@webox.local", "Admin123", Role.ADMIN.name());
        Long employeeId = ensureUser("employee@webox.local", "Employee123", Role.EMPLOYEE.name());
        ensureTodayMenu();
        ensureEmployeeSeed(employeeId, adminId);
        log.info("Seed data ready. Demo accounts: admin@webox.local / Admin123, employee@webox.local / Employee123");
    }

    private Long ensureUser(String email, String rawPassword, String role) {
        var ids = jdbcTemplate.queryForList("SELECT id FROM users WHERE email = ?", Long.class, email);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        jdbcTemplate.update("INSERT INTO users (email, password_hash, role, created_at) VALUES (?, ?, ?, ?)",
                email, passwordEncoder.encode(rawPassword), role, LocalDateTime.now(clock));
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private void ensureTodayMenu() {
        LocalDate today = LocalDate.now(clock);
        if (menuRepo.countDailyMenuByDate(today) > 0) {
            return;
        }
        for (long dishId = 1; dishId <= 9; dishId++) {
            menuRepo.upsertDailyMenu(today, dishId, 50);
        }
    }

    private void ensureEmployeeSeed(Long employeeId, Long adminId) {
        if (adminId != null) {
            Integer adminPrefs = jdbcTemplate.queryForObject(
                    "SELECT COUNT(user_id) FROM user_preferences WHERE user_id = ?", Integer.class, adminId);
            if (adminPrefs != null && adminPrefs == 0) {
                jdbcTemplate.update("INSERT INTO user_preferences (user_id, allergens, preferred_cuisines, spice_preference, flavor_preference, budget_min, budget_max, recommend_enabled) VALUES (?, '', '', NULL, NULL, NULL, NULL, 0)", adminId);
            }
        }
        if (employeeId == null) {
            return;
        }
        Integer prefCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(user_id) FROM user_preferences WHERE user_id = ?", Integer.class, employeeId);
        if (prefCount != null && prefCount == 0) {
            jdbcTemplate.update("INSERT INTO user_preferences (user_id, allergens, preferred_cuisines, spice_preference, flavor_preference, budget_min, budget_max, recommend_enabled) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    employeeId, "", "Chinese,Japanese", "Medium", "Medium", new java.math.BigDecimal("15.00"), new java.math.BigDecimal("40.00"), 0);
        }
        Integer addressCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(id) FROM user_addresses WHERE user_id = ?", Integer.class, employeeId);
        if (addressCount != null && addressCount == 0) {
            jdbcTemplate.update("INSERT INTO user_addresses (user_id, address, created_at) VALUES (?, ?, ?)",
                    employeeId, "Building A, Floor 3, WeBox Office", LocalDateTime.now(clock));
        }
    }
}
