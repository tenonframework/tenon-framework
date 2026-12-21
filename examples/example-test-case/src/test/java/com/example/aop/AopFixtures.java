package com.example.aop;

import com.example.mvc.aop.Audit;
import org.tenonframework.aop.advice.AnnotationAdvice;
import org.tenonframework.aop.advice.Invocation;
import org.tenonframework.aop.mark.RequiresRole;
import org.tenonframework.aop.mark.Transactional;
import org.tenonframework.ioc.mark.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Components and advice used to verify Guice-based AOP.
 *
 * @author Tang
 */
public final class AopFixtures {

    /** Records advice invocations across test cases. */
    public static final List<String> EVENTS = new CopyOnWriteArrayList<>();

    private AopFixtures() {
    }

    /** Service with a method-level custom annotation. */
    @Component
    public static class AuditedService {

        /**
         * Returns an audited payload.
         * @return the payload
         */
        @Audit("method-level")
        public String describe() {
            return "audited";
        }

        /**
         * Returns a payload without an advice annotation.
         * @return the payload
         */
        public String plain() {
            return "plain";
        }
    }

    /** Service with a class-level custom annotation. */
    @Component
    @Audit("class-level")
    public static class ClassAuditedService {

        /**
         * Returns a payload from a class-level advised bean.
         * @return the payload
         */
        public String describe() {
            return "class-audited";
        }
    }

    /** Service guarded by a role check. */
    @Component
    public static class SecuredService {

        /**
         * Returns a payload for administrators.
         * @return the payload
         */
        @RequiresRole("admin")
        public String admin() {
            return "secret";
        }
    }

    /** Service with declarative transactions. */
    @Component
    public static class TransactionalService {

        /**
         * Returns a payload inside a transaction.
         * @return the payload
         */
        @Transactional
        public String ok() {
            return "ok";
        }

        /**
         * Always fails inside a transaction.
         * @return never returns normally
         */
        @Transactional
        public String fail() {
            throw new IllegalStateException("deliberate failure");
        }
    }

    /** Test advice that records matched invocations. */
    @Component
    public static class RecordingAuditAdvice implements AnnotationAdvice<Audit> {

        @Override
        public Class<Audit> annotationType() {
            return Audit.class;
        }

        @Override
        public Object around(Invocation invocation, Audit annotation) throws Throwable {
            EVENTS.add(annotation.value() + ":" + invocation.method().getName());
            return invocation.proceed();
        }

        @Override
        public int order() {
            return 20;
        }
    }
}
