package org.tenonframework.web.shiro;

import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.TypeLiteral;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.mgt.SecurityManager;
import org.apache.shiro.realm.Realm;
import org.apache.shiro.session.mgt.AbstractSessionManager;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the Shiro {@link SecurityManager} used by {@link ShiroInterceptor}.
 *
 * <p>Contribution precedence follows the rest of the framework: a user-declared
 * {@code @Bean SecurityManager} replaces the whole manager; otherwise user-declared
 * {@code @Bean Realm} instances replace the YAML realm; otherwise {@link YamlRealm} is created
 * from {@code web.security.shiro}. An optional {@code @Bean CredentialsMatcher} is applied to
 * the YAML realm when present.</p>
 *
 * @author Tang
 */
public final class ShiroSecurityManagerFactory {

    private static final Log LOG = LogFactory.getLog(ShiroSecurityManagerFactory.class);

    private ShiroSecurityManagerFactory() {
    }

    /**
     * Resolves the configuration, preferring a user-declared {@code @Bean ShiroConfiguration}.
     * @param injector the injector
     * @return the configuration
     */
    public static ShiroConfiguration resolveConfiguration(Injector injector) {
        Binding<ShiroConfiguration> binding =
                injector.getExistingBinding(Key.get(ShiroConfiguration.class));
        return binding != null ? binding.getProvider().get() : ShiroConfigLoader.load();
    }

    /**
     * Creates the security manager.
     * @param injector the injector used to discover user contributions
     * @param configuration the resolved configuration
     * @return the security manager
     */
    public static SecurityManager create(Injector injector, ShiroConfiguration configuration) {
        Binding<SecurityManager> custom = injector.getExistingBinding(Key.get(SecurityManager.class));
        if (custom != null) {
            LOG.info("Using @Bean SecurityManager contributed by the application");
            SecurityUtils.setSecurityManager(custom.getProvider().get());
            return SecurityUtils.getSecurityManager();
        }

        List<Realm> realms = userRealms(injector);
        if (realms.isEmpty()) {
            Binding<org.apache.shiro.authc.credential.CredentialsMatcher> matcherBinding =
                    injector.getExistingBinding(
                            Key.get(org.apache.shiro.authc.credential.CredentialsMatcher.class));
            realms.add(matcherBinding == null
                    ? new YamlRealm(configuration)
                    : new YamlRealm(configuration, matcherBinding.getProvider().get()));
        }

        DefaultSecurityManager manager = new DefaultSecurityManager(realms);
        if (manager.getSessionManager() instanceof AbstractSessionManager) {
            ((AbstractSessionManager) manager.getSessionManager())
                    .setGlobalSessionTimeout(configuration.getSessionTimeout());
        }
        SecurityUtils.setSecurityManager(manager);
        LOG.info("Shiro enabled with " + realms.size() + " realm(s), " + configuration);
        return manager;
    }

    /**
     * Collects user-declared realms without duplicate keys.
     * @param injector the injector
     * @return the realms
     */
    private static List<Realm> userRealms(Injector injector) {
        Map<Key<?>, Realm> unique = new LinkedHashMap<>();
        for (Binding<Realm> binding : injector.findBindingsByType(TypeLiteral.get(Realm.class))) {
            Realm realm = binding.getProvider().get();
            if (realm != null) {
                unique.putIfAbsent(binding.getKey(), realm);
            }
        }
        return new ArrayList<>(unique.values());
    }
}
