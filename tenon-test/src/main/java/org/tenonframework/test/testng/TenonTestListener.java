package org.tenonframework.test.testng;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import org.testng.IInvokedMethod;
import org.testng.IInvokedMethodListener;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestNGMethod;
import org.testng.ITestResult;
import org.tenonframework.ioc.bind.TenonModule;
import org.tenonframework.test.mark.TenonTest;
import org.tenonframework.test.mock.MockModule;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TestNG listener that creates and caches application contexts and injects test instances.
 *
 * @author Tang
 */
public final class TenonTestListener implements ITestListener, IInvokedMethodListener {

    private final Map<Class<?>, Injector> injectorCache = new ConcurrentHashMap<>();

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
            String[] packages = ann.basePackages();
            if (packages.length == 0) {
                packages = new String[]{realClass.getPackageName()};
            }
            Module real = new TenonModule(packages);
            Set<Class<?>> stubs = MockModule.collectStubTypes(realClass);
            Module effective = stubs.isEmpty() ? real : MockModule.overrideWith(real, stubs);
            injectorCache.put(realClass, Guice.createInjector(effective));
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
        // No additional handling required.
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
