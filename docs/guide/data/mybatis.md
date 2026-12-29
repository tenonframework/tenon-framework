# MyBatis multi-datasource

`tenon-data-mybatis` provides HikariCP multi-datasource support, a separate `SqlSessionFactory` per datasource, mapper bean registration and transaction management, self-registering through SPI (order 100).

## Configuration

Datasources live under the **top-level `datasource`** node, not under `app` or `web`:

```yaml
datasource:
  db1:
    main: true                       # primary datasource
    driver: org.h2.Driver
    url: "jdbc:h2:mem:tenon_db1"
    username: sa
    password: ""
    pool-name: tenon-db1-pool
    maximum-pool-size: 10
    minimum-idle: 2
    mybatis:
      enabled: true
      map-underscore-to-camel-case: true
      mapper-packages:
        - com.example.data.mapper
      mapper-locations:
        - classpath:mapper/db1/*.xml
  db2:
    driver: org.h2.Driver
    url: "jdbc:h2:mem:tenon_db2"
    username: sa
    password: ""
    mybatis:
      mapper-packages: [com.example.data.mapper2]
      mapper-locations: [classpath:mapper/db2/*.xml]
  db3:
    driver: com.mysql.cj.jdbc.Driver
    url: "jdbc:mysql://127.0.0.1:3306/tenon"
    username: root
    password: "12345678"
    mybatis:
      mapper-packages: [com.example.data.mapper3]
      mapper-locations: [classpath:mapper/db3/*.xml]
```

| Key | Description |
| --- | --- |
| `main` | Whether this is the primary datasource (the first one when unspecified) |
| `driver` / `url` / `username` / `password` | JDBC connection info |
| `pool-name` / `maximum-pool-size` / `minimum-idle` | HikariCP pool settings |
| `mybatis.enabled` | Whether to build a factory for this datasource |
| `mybatis.map-underscore-to-camel-case` | Underscore to camel case mapping |
| `mybatis.mapper-packages` | Packages to scan for mapper interfaces |
| `mybatis.mapper-locations` | Classpath glob patterns for XML mapping files |

`DataSourceFactory` builds a HikariCP pool per datasource and `DataSourceRegistry` keeps the name → datasource map; `MapperScanner` discovers interfaces by `mapper-packages`, `SqlSessionFactoryBuilder` builds a separate `SqlSessionFactory` per datasource, and `SqlSessionFactoryRegistry` holds them.

## Writing mappers

### Annotation style

```java
public interface OrderMapper {
    @Insert("INSERT INTO orders(id, user_id, amount, status) VALUES(#{id}, #{userId}, #{amount}, #{status})")
    void insert(Order order);

    @Select("SELECT * FROM orders WHERE id = #{id}")
    Order findById(@Param("id") long id);

    @Select("SELECT * FROM orders")
    List<Order> findAll();

    @Delete("DELETE FROM orders WHERE id = #{id}")
    void deleteById(@Param("id") long id);
}
```

### XML style

`mapper/db2/OrderMapper.xml`:

```xml
<mapper namespace="com.example.data.mapper2.OrderMapper">
    <resultMap id="orderResult" type="com.example.data.model.Order">
        <id property="id" column="id"/>
        <result property="userId" column="user_id"/>
        <result property="amount" column="amount"/>
    </resultMap>

    <sql id="columns">id, user_id, amount, status</sql>

    <select id="findByUser" resultMap="orderResult">
        SELECT <include refid="columns"/> FROM orders WHERE user_id = #{userId}
    </select>
</mapper>
```

XML additionally provides `resultMap`, `<sql>` fragments and `<include>`.

### Mixing both styles

`OrderMapper` (db2) demonstrates mixing within one interface:

- `insert`, `findById`, `findAll`, `deleteById` use annotations;
- `findByUser` comes from `mapper/db2/OrderMapper.xml`.

They coexist as long as they are **different methods**: the framework registers the interface (parsing annotations) first, then loads XML from `mapper-locations`, and new ids are added normally.

::: danger Never define the same method twice
Interface annotations are registered first, so an XML statement with the same id is silently ignored (annotations win); if XML were loaded before the interface instead, you would get `Mapped Statements collection already contains key ...`.
:::

Glob patterns in `mapper-locations` expand against both directories and jar entries, so the executable jar produced by `tenon-maven-plugin` loads the same XML files as the IDE classpath.

## Injection and usage

```java
@Component
public class OrderService {

    @Inject private OrderMapper orderMapper;   // proxied by MapperProxy

    @Transactional
    public void create(Order order) {
        orderMapper.insert(order);
    }
}
```

Mapper beans are routed to their datasource by `mapper-packages`; `MyBatisTransactionManager` selects the `SqlSessionFactory` by the **datasource of the invoked Mapper**, so `@Transactional` never crosses databases in a multi-datasource setup.

`SqlSessionContext` uses `ThreadValue<Map<String, Deque<SqlSession>>>` to maintain the session stack per datasource, automatically released at request end.

## Transactions

```java
@Transactional(propagation = Propagation.REQUIRES_NEW,
               isolation = Isolation.READ_COMMITTED)
public void audit(...) { ... }
```

Fully integrated with AOP transactions, see [AOP and transactions](/guide/aop). Note Guice method interception limits: self-invocation and private/final methods are not intercepted.

## Related types

| Type | Purpose |
| --- | --- |
| `DataConfig` / `DataConfigLoader` | Read the top-level `datasource` section |
| `DataSourceConfig` / `MyBatisConfig` | Single datasource and MyBatis settings |
| `DataSourceFactory` / `DataSourceRegistry` | HikariCP pools and registration |
| `MapperScanner` / `MapperProxy` | Interface discovery and proxying |
| `SqlSessionFactoryBuilder` / `SqlSessionFactoryRegistry` | Factory construction and registration |
| `SqlSessionContext` | Request-level session stack |
| `MyBatisTransactionManager` | Transaction management |
| `MyBatisModule` / `MyBatisModuleProvider` | Guice wiring and SPI |

## Next steps

- [AOP and transactions](/guide/aop)
- [Example projects](/guide/examples)
- [Configuration keys](/reference/config)
