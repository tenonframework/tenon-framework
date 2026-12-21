package org.tenonframework.test.testng;

import com.google.inject.Injector;
import org.testng.IInvokedMethod;
import org.testng.IInvokedMethodListener;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestNGMethod;
import org.testng.ITestResult;
import org.tenonframework.test.context.TenonTestContext;
import org.tenonframework.test.mark.TenonTest;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TestNG listener that creates and caches application contexts and injects test instances.
 *
 * @author Tang
 */
public final class TenonTestListener implements ITestListener, IInvokedMethodListener {

    private final Map<Class<?>, Injector> injectorCache = new ConcurrentHashMap<>();
    private final Map<Object, Boolean> overrideApplied = new ConcurrentHashMap<>();

    /**
     * Creates the application context at the start of the test suite.
     * @param context the context
     */
    @Override
    public void onStart(ITestContext context) {
        for (ITestNGMethod method : context.getAllTestMethods()) {
            Class<?> realClass = method.getRealClass();
            if (injectorCache.containsKey(realClass)) {
                continue;
            }
            TenonTest ann = realClass.getAnnotation(TenonTest.class);
            if (ann == null) {
                continue;
            }
            boolean applied = TenonTestContext.applyProperties(realClass);
            try {
                injectorCache.put(realClass,
                        TenonTestContext.createInjector(realClass, ann.basePackages()));
            } finally {
                if (applied) {
                    TenonTestContext.clearProperties();
                }
            }
        }
    }

    /**
     * Injects dependencies into the test instance before each test method.
     * @param method the method
     * @param testResult the testResult
     */
    @Override
    public void beforeInvocation(IInvokedMethod method, ITestResult testResult) {
        Object instance = method.getTestMethod().getInstance();
        if (instance == null) {
            return;
        }
        boolean applied = TenonTestContext.applyProperties(instance.getClass());
        overrideApplied.put(instance, applied);
        Injector injector = injectorCache.get(instance.getClass());
        if (injector != null) {
            injector.injectMembers(instance);
        }
    }

    /**
     * No-op hook invoked after each test method.
     * @param method the method
     * @param testResult the testResult
     */
    @Override
    public void afterInvocation(IInvokedMethod method, ITestResult testResult) {
        Object instance = method.getTestMethod().getInstance();
        Boolean applied = instance == null ? null : overrideApplied.remove(instance);
        if (Boolean.TRUE.equals(applied)) {
            TenonTestContext.clearProperties();
        }
    }

    /**
     * Callback invoked when a test method starts.
     * @param result the result
     */
    @Override
    public void onTestStart(ITestResult result) {
        // Injection was already performed in beforeInvocation.
    }

    /**
     * Callback invoked when a test method succeeds.
     * @param result the result
     */
    @Override
    public void onTestSuccess(ITestResult result) {
    }

    /**
     * Callback invoked when a test method fails.
     * @param result the result
     */
    @Override
    public void onTestFailure(ITestResult result) {
    }

    /**
     * Callback invoked when a test method is skipped.
     * @param result the result
     */
    @Override
    public void onTestSkipped(ITestResult result) {
    }

    /**
     * Closes cached application contexts at the end of the test suite.
     * @param context the context
     */
    @Override
    public void onFinish(ITestContext context) {
        injectorCache.clear();
    }
}
