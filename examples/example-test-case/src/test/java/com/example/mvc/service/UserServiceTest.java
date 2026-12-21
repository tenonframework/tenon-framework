package com.example.mvc.service;

import com.example.mvc.model.User;
import com.google.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.tenonframework.test.junit.TenonExtension;
import org.tenonframework.test.mark.TenonTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Service-layer unit test using the Tenon JUnit 5 extension.
 *
 * @author Tang
 */
@TenonTest(basePackages = "com.example.mvc.service")
@ExtendWith(TenonExtension.class)
class UserServiceTest {

    @Inject
    private UserService userService;

    @Inject
    private AuditService auditService;

    @Test
    void findsSeededUser() {
        User user = userService.find(1L);
        assertNotNull(user);
        assertEquals("Alice", user.getName());
    }

    @Test
    void savesAndFindsUser() {
        User saved = userService.save(new User(99L, "Carol", "carol@example.com"));
        assertEquals(99L, saved.getId());

        User found = userService.find(99L);
        assertNotNull(found);
        assertEquals("Carol", found.getName());
        assertEquals("carol@example.com", found.getEmail());
    }

    @Test
    void listsAllUsers() {
        List<User> users = userService.findAll();
        assertTrue(users.stream().anyMatch(user -> user.getId() == 1L));
        assertTrue(users.stream().anyMatch(user -> user.getId() == 2L));
    }

    @Test
    void injectsContainerManagedAuditService() {
        assertEquals("audited", auditService.describe());
    }
}
