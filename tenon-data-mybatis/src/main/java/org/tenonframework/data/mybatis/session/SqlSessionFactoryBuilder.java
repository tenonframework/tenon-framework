package org.tenonframework.data.mybatis.session;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.data.mybatis.config.DataSourceConfig;
import org.tenonframework.data.mybatis.config.MyBatisConfig;
import org.tenonframework.data.mybatis.mapper.MapperScanner;

import javax.sql.DataSource;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Builds a MyBatis {@link SqlSessionFactory} programmatically from Tenon configuration.
 *
 * @author Tang
 */
public final class SqlSessionFactoryBuilder {

    private static final Log LOG = LogFactory.getLog(SqlSessionFactoryBuilder.class);

    /**
     * Builds the SqlSessionFactory for one named datasource.
     * @param config the datasource configuration
     * @param dataSource the datasource
     * @return the factory
     */
    public SqlSessionFactory build(DataSourceConfig config, DataSource dataSource) {
        MyBatisConfig myBatis = config.getMyBatis();
        Configuration configuration = new Configuration();
        configuration.setEnvironment(
                new Environment(config.getName(), new JdbcTransactionFactory(), dataSource));
        configuration.setMapUnderscoreToCamelCase(myBatis.isMapUnderscoreToCamelCase());
        applySettings(configuration, myBatis.getSettings());

        registerTypeAliases(configuration, myBatis);
        registerMappers(configuration, myBatis);
        loadMapperXml(configuration, myBatis);

        LOG.info("MyBatis SqlSessionFactory built for datasource '" + config.getName()
                + "': " + myBatis);
        return new org.apache.ibatis.session.SqlSessionFactoryBuilder().build(configuration);
    }

    /**
     * Applies a small set of common MyBatis settings supplied as strings.
     */
    private void applySettings(Configuration configuration, Map<String, String> settings) {
        for (Map.Entry<String, String> entry : settings.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if ("cacheEnabled".equalsIgnoreCase(key)) {
                configuration.setCacheEnabled(Boolean.parseBoolean(value));
            } else if ("lazyLoadingEnabled".equalsIgnoreCase(key)) {
                configuration.setLazyLoadingEnabled(Boolean.parseBoolean(value));
            } else if ("aggressiveLazyLoading".equalsIgnoreCase(key)) {
                configuration.setAggressiveLazyLoading(Boolean.parseBoolean(value));
            } else if ("useGeneratedKeys".equalsIgnoreCase(key)) {
                configuration.setUseGeneratedKeys(Boolean.parseBoolean(value));
            } else if ("defaultExecutorType".equalsIgnoreCase(key)) {
                configuration.setDefaultExecutorType(
                        org.apache.ibatis.session.ExecutorType.valueOf(value.toUpperCase()));
            } else if ("jdbcTypeForNull".equalsIgnoreCase(key)) {
                configuration.setJdbcTypeForNull(org.apache.ibatis.type.JdbcType.valueOf(value));
            } else {
                LOG.warn("Unsupported MyBatis setting ignored: " + key);
            }
        }
    }

    /**
     * Registers type alias packages.
     */
    private void registerTypeAliases(Configuration configuration, MyBatisConfig myBatis) {
        for (String pkg : myBatis.getTypeAliasesPackages()) {
            configuration.getTypeAliasRegistry().registerAliases(pkg);
        }
    }

    /**
     * Registers mapper interfaces by scanning configured packages.
     */
    private void registerMappers(Configuration configuration, MyBatisConfig myBatis) {
        Set<Class<?>> mappers = new MapperScanner().scan(
                myBatis.getMapperPackages().toArray(new String[0]));
        for (Class<?> mapper : mappers) {
            configuration.addMapper(mapper);
        }
        if (!mappers.isEmpty()) {
            LOG.info("Registered " + mappers.size() + " MyBatis mapper interface(s)");
        }
    }

    /**
     * Loads mapper XML files matching configured resource patterns.
     */
    private void loadMapperXml(Configuration configuration, MyBatisConfig myBatis) {
        for (String location : myBatis.getMapperLocations()) {
            for (String resource : resolveResources(location)) {
                try (InputStream in = openResource(resource)) {
                    if (in == null) {
                        LOG.warn("Mapper XML not found: " + resource);
                        continue;
                    }
                    XMLMapperBuilder builder = new XMLMapperBuilder(
                            in, configuration, resource, configuration.getSqlFragments());
                    builder.parse();
                    LOG.debug("Loaded mapper XML: " + resource);
                } catch (Exception e) {
                    throw new IllegalStateException("Failed to load mapper XML: " + resource, e);
                }
            }
        }
    }

    /**
     * Resolves a resource pattern such as {@code classpath:mapper/db1/*.xml} into concrete paths.
     * Both exploded directories ({@code file:}) and jar entries ({@code jar:}) are expanded, so
     * a shaded fat jar loads the same XML mappers as an IDE classpath. Results are sorted for a
     * deterministic loading order.
     */
    private List<String> resolveResources(String location) {
        String path = location.trim();
        if (path.startsWith("classpath:")) {
            path = path.substring("classpath:".length());
        }
        List<String> result = new ArrayList<>();
        if (!path.contains("*")) {
            result.add(path);
            return result;
        }
        int star = path.indexOf('*');
        String prefix = path.substring(0, star);
        int slash = prefix.lastIndexOf('/');
        String dir = slash >= 0 ? prefix.substring(0, slash) : "";
        if (dir.isEmpty()) {
            LOG.warn("Mapper pattern without a directory is not supported: " + location);
            return result;
        }
        String filePattern = prefix.substring(slash + 1);
        String dirPrefix = dir + "/";
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        Set<String> found = new TreeSet<>();
        try {
            Enumeration<URL> urls = cl.getResources(dir);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                if ("file".equals(url.getProtocol())) {
                    File root = new File(URLDecoder.decode(url.getFile(), StandardCharsets.UTF_8));
                    File[] files = root.listFiles((d, name) -> name.endsWith(".xml")
                            && name.startsWith(filePattern));
                    if (files != null) {
                        for (File file : files) {
                            found.add(dirPrefix + file.getName());
                        }
                    }
                } else if ("jar".equals(url.getProtocol())) {
                    collectJarResources(url, dirPrefix, filePattern, found);
                } else {
                    LOG.warn("Cannot expand mapper pattern (unsupported resource): " + url);
                }
            }
        } catch (Exception e) {
            LOG.warn("Failed to expand mapper pattern: " + location, e);
        }
        result.addAll(found);
        return result;
    }

    /**
     * Expands a wildcard pattern against the entries of one jar resource.
     */
    private void collectJarResources(URL url, String dirPrefix, String filePattern,
                                     Set<String> found) {
        try {
            JarURLConnection connection = (JarURLConnection) url.openConnection();
            connection.setUseCaches(false);
            try (JarFile jar = connection.getJarFile()) {
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (entry.isDirectory() || !name.startsWith(dirPrefix)
                            || !name.endsWith(".xml")) {
                        continue;
                    }
                    String relative = name.substring(dirPrefix.length());
                    if (!relative.contains("/") && relative.startsWith(filePattern)) {
                        found.add(name);
                    }
                }
            }
        } catch (IOException e) {
            LOG.warn("Failed to expand mapper pattern in jar: " + url, e);
        }
    }

    /**
     * Opens a classpath resource by path.
     */
    private InputStream openResource(String path) {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        InputStream in = cl != null ? cl.getResourceAsStream(path) : null;
        if (in == null) {
            in = SqlSessionFactoryBuilder.class.getClassLoader().getResourceAsStream(path);
        }
        return in;
    }
}
