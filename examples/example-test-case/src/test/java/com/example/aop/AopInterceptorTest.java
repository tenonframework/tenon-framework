package com.example.aop;

import com.google.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.tenonframework.aop.aspect.AccessDeniedException;
import org.tenonframework.aop.aspect.SecurityContext;
import org.tenonframework.aop.tx.TransactionDefinition;
import org.tenonframework.aop.tx.TransactionManager;
import org.tenonframework.aop.tx.TransactionStatus;
import org.tenonframework.test.junit.TenonExtension;
import org.tenonframework.test.mark.Stub;
import org.tenonframework.test.mark.TenonTest;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies that built-in and custom advices work through Guice method interception.
 *
 * @author Tang
 */
@TenonTest(basePackages = "com.example.aop")
@ExtendWith(TenonExtension.class)
class AopInterceptorTest {

    @Stub
    private TransactionManager transactionManager;

    @Stub
    private TransactionStatus transactionStatus;

    @Inject
    private AopFixtures.AuditedService auditedService;

    @Inject
    private AopFixtures.ClassAuditedService classAuditedService;

    @Inject
    private AopFixtures.SecuredService securedService;

    @Inject
    private AopFixtures.TransactionalService transactionalService;

    @BeforeEach
    void setUp() {
        AopFixtures.EVENTS.clear();
        reset(transactionManager, transactionStatus);
        when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(transactionStatus);
    }

    @AfterEach
    void tearDown() {
        SecurityContext.clear();
    }

    @Test
    void customAdviceInterceptsMethodAnnotation() {
        assertEquals("audited", auditedService.describe());
        assertTrue(AopFixtures.EVENTS.contains("method-level:describe"));
    }

    @Test
    void customAdviceInterceptsClassAnnotation() {
        assertEquals("class-audited", classAuditedService.describe());
        assertTrue(AopFixtures.EVENTS.contains("class-level:describe"));
    }

    @Test
    void unannotatedMethodIsNotIntercepted() {
        assertEquals("plain", auditedService.plain());
        assertFalse(AopFixtures.EVENTS.stream().anyMatch(event -> event.endsWith(":plain")));
    }

    @Test
    void securityAdviceAllowsAuthorizedSubject() {
        SecurityContext.setSubject(new SecurityContext.Subject("alice", Set.of("admin")));
        assertEquals("secret", securedService.admin());
    }

    @Test
    void securityAdviceRejectsMissingSubject() {
        assertThrows(AccessDeniedException.class, () -> securedService.admin());
    }

    @Test
    void securityAdviceRejectsMissingRole() {
        SecurityContext.setSubject(new SecurityContext.Subject("bob", Set.of("user")));
        assertThrows(AccessDeniedException.class, () -> securedService.admin());
    }

    @Test
    void transactionAdviceCommitsOnSuccess() {
        assertEquals("ok", transactionalService.ok());
        verify(transactionManager).getTransaction(any(TransactionDefinition.class));
        verify(transactionManager).commit(transactionStatus);
    }

    @Test
    void transactionAdviceRollsBackOnFailure() {
        assertThrows(IllegalStateException.class, () -> transactionalService.fail());
        verify(transactionManager).getTransaction(any(TransactionDefinition.class));
        verify(transactionManager).rollback(transactionStatus);
    }

    @Test
    void authorizedCallStillProceedsThroughChain() {
        SecurityContext.setSubject(new SecurityContext.Subject("alice", Set.of("admin")));
        assertDoesNotThrow(() -> securedService.admin());
    }
}
