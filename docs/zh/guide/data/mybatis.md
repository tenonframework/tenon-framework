# MyBatis 多数据源

`tenon-data-mybatis` 提供 HikariCP 多数据源、每数据源独立的 `SqlSessionFactory`、Mapper Bean 注册与事务管理，通过 SPI 自注册（order 100）。

## 配置

数据源写在**顶层 `datasource`** 节点，而不是 `app` 或 `web` 下：

```yaml
datasource:
  db1:
    main: true                       # 主数据源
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

| 键 | 说明 |
| --- | --- |
| `main` | 是否为主数据源（未指定时取第一个） |
| `driver` / `url` / `username` / `password` | JDBC 连接信息 |
| `pool-name` / `maximum-pool-size` / `minimum-idle` | HikariCP 池设置 |
| `mybatis.enabled` | 是否为该数据源构建工厂 |
| `mybatis.map-underscore-to-camel-case` | 下划线转驼峰 |
| `mybatis.mapper-packages` | 扫描 Mapper 接口的包 |
| `mybatis.mapper-locations` | XML 映射文件的 classpath 通配模式 |

`DataSourceFactory` 为每个数据源建 HikariCP 池，`DataSourceRegistry` 保存名字到数据源的映射；`MapperScanner` 按 `mapper-packages` 发现接口，`SqlSessionFactoryBuilder` 为每个数据源构建独立的 `SqlSessionFactory`，`SqlSessionFactoryRegistry` 保存它们。

## 写 Mapper

### 注解方式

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

### XML 方式

`mapper/db2/OrderMapper.xml`：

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

XML 额外提供 `resultMap`、`<sql>` 片段与 `<include>`。

### 两种方式并存

`OrderMapper`（db2）演示同一接口内混用：

- `insert`、`findById`、`findAll`、`deleteById` 用注解；
- `findByUser` 来自 `mapper/db2/OrderMapper.xml`。

只要定义的是**不同方法**就能共存：框架先注册接口（解析注解），再加载 `mapper-locations` 的 XML，新增 id 会正常加入。

::: danger 不要重复定义同一方法
接口注解先注册，同 id 的 XML 语句会被静默忽略（注解胜出）；若反过来先加载 XML 再注册接口，会报 `Mapped Statements collection already contains key ...`。
:::

`mapper-locations` 的通配模式对目录和 jar 条目都会展开，所以 `tenon-maven-plugin` 打出的可执行 jar 能加载到与 IDE classpath 相同的 XML 文件。

## 注入与使用

```java
@Component
public class OrderService {

    @Inject private OrderMapper orderMapper;   // 由 MapperProxy 代理

    @Transactional
    public void create(Order order) {
        orderMapper.insert(order);
    }
}
```

Mapper Bean 按 `mapper-packages` 路由到对应数据源；`MyBatisTransactionManager` 按**被调用 Mapper 所属的数据源**选择 `SqlSessionFactory`，因此 `@Transactional` 在多数据源下不会串库。

`SqlSessionContext` 用 `ThreadValue<Map<String, Deque<SqlSession>>>` 维护每个数据源的 session 栈，请求结束自动解绑。

## 事务

```java
@Transactional(propagation = Propagation.REQUIRES_NEW,
               isolation = Isolation.READ_COMMITTED)
public void audit(...) { ... }
```

与 AOP 事务完全打通，详见 [AOP 与事务](/zh/guide/aop)。注意 Guice 方法拦截的限制：自调用、private/final 方法不生效。

## 相关类型

| 类型 | 作用 |
| --- | --- |
| `DataConfig` / `DataConfigLoader` | 读取顶层 `datasource` 节 |
| `DataSourceConfig` / `MyBatisConfig` | 单数据源与 MyBatis 设置 |
| `DataSourceFactory` / `DataSourceRegistry` | HikariCP 池与注册 |
| `MapperScanner` / `MapperProxy` | 接口发现与代理 |
| `SqlSessionFactoryBuilder` / `SqlSessionFactoryRegistry` | 工厂构建与注册 |
| `SqlSessionContext` | 请求级 session 栈 |
| `MyBatisTransactionManager` | 事务管理 |
| `MyBatisModule` / `MyBatisModuleProvider` | Guice 装配与 SPI |

## 下一步

- [AOP 与事务](/zh/guide/aop)
- [示例工程导览](/zh/guide/examples)
- [配置项速查](/zh/reference/config)
