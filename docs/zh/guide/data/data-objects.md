# 数据对象与分页

`tenon-data` 封装框架的基本数据对象与分页算法：分页请求、分页结果、排序描述和查询结果对象。它只依赖 `tenon-core`，不注册 SPI、不增加配置节，也不引入 Jackson 或 HTTP 容器依赖；加入依赖后直接使用即可。

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-data</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

包结构：`org.tenonframework.data.page` 放分页与排序，`org.tenonframework.data.result` 放查询结果。所有对象不可变，并对集合做防御性拷贝。

## PageRequest

包含 1 起始的页码、每页条数和可选的 `Sort`。非法值是**钳制而非拒绝**，因此可以直接由 Web 查询参数构造。

| 输入 | 结果 |
| --- | --- |
| `page < 1` | `1`（`DEFAULT_PAGE`） |
| `size < 1` | `20`（`DEFAULT_SIZE`），并受 `maxSize` 限制 |
| `size > maxSize` | `maxSize`（`MAX_SIZE` 默认 1000） |
| `sort == null` | `Sort.unsorted()` |

```java
PageRequest request = PageRequest.of(2, 10, Sort.parse("name:desc"));
request.offset();       // 10L，long 计算
request.limit();        // 10
request.endOffset();    // 20L
request.next();         // 第 3 页，size 与 sort 不变
request.withSize(50);   // 副本，换一个每页条数
```

`getPage()`、`getSize()`、`getSort()`、`getOffset()` 都是 JavaBean getter，因此 `PageRequest` 可以直接作为 MyBatis Mapper 参数，用 `#{offset}`、`#{size}` 引用。

## 分页算法

`Paging` 是无状态工具类，框架内所有派生值都由它计算；可能溢出的运算统一用 `long`。

| 方法 | 行为 |
| --- | --- |
| `offset(page, size)` | `((long) page - 1) * size`，非法输入返回 `0` |
| `totalPages(total, size)` | `(total - 1) / size + 1`，空结果返回 `0`，上限 `Integer.MAX_VALUE` |
| `clampPage(page, totalPages)` | 钳制到 `1..totalPages`，无页时返回 `1` |
| `lastOffset(total, size)` | 最后一页的起始偏移 |
| `window(current, totalPages, radius)` | 连续页码导航窗口，两端自动补齐（默认 radius 2） |
| `slice(list, request)` | 内存分页，返回不可变副本 |
| `sort(list, comparator)` | 对副本稳定排序，`null` 比较器表示自然序 |

用 `(total - 1) / size + 1` 而不是 `(total + size - 1) / size`，避免 `total` 极大时加法先溢出。

## Page&lt;T&gt;

不可变的一页数据及其分页元数据。

```java
Page<String> page = Page.of(List.of("a", "b", "c"), PageRequest.of(2, 10), 25);
page.getTotal();            // 25
page.getTotalPages();       // 3
page.getNumberOfElements(); // 3
page.getNavPages();         // [1, 2, 3]
page.hasNext();             // true（普通方法，不进 JSON）
page.map(String::length);   // Page<Integer>，元数据保留
```

Web 层用 Jackson 序列化控制器返回值，getter 即决定 JSON 形状：

```json
{
  "content": ["a", "b", "c"],
  "page": 2, "size": 10, "total": 25, "totalPages": 3,
  "offset": 10, "numberOfElements": 3, "navPages": [1, 2, 3],
  "sort": { "orders": [], "sorted": false },
  "first": false, "last": false, "empty": false
}
```

`hasNext()` / `hasPrevious()` 是普通方法，**不会**被序列化。开启 `web.serialization.long-as-string: true` 时，`total` 与 `offset` 会输出为字符串。见 [JSON 序列化](/zh/guide/web/serialization)。

## QueryResult&lt;T&gt;

一次查询的结果载体：`rows`、`total`、原始 `PageRequest`、`elapsedMillis` 与 `metadata` 扩展映射。它没有 `code` / `message`，描述的是数据而不是统一响应包装。

```java
QueryResult<User> result = QueryResult.of(users, request, 120, 8L,
        Map.of("source", "db1"));
result.withMetadata("trace", "t-1");   // 追加一个条目的副本
result.asPage();                       // Page<User>，复用同一份 rows
```

`total = UNKNOWN_TOTAL`（-1）表示未统计总数，此时 `asPage()` 抛 `IllegalStateException`；`Page.of` 中的负数 `total` 按 0 处理。

## 排序

`Sort` 持有一组有序的 `Order`，每条 `Order` 是逻辑属性名加 `Direction`。属性是 `userName` 这样的**逻辑名**，不是数据库列名。

```java
Sort sort = Sort.parse("name:asc,createTime:desc,id");
Sort.by("id", Direction.DESC);
sort.and("age", Direction.ASC);   // 返回新 sort
sort.getOrders();                 // 不可变列表
```

`Sort.parse` 按逗号切分，接受 `property` 或 `property:direction`，忽略空段，缺省方向为 `ASC`。`Direction.from` 还兼容 `ascending`、`descending`、`up`、`down` 和空文本（按 ASC）。非法属性名（仅允许 `[A-Za-z0-9_.]+`）与非法方向都会抛异常。

`Order.getDirection()` 返回**字符串**（`ASC` / `DESC`）而不是枚举，这样即使关闭 `web.serialization.enum-as-name`、枚举按序号输出，JSON 仍然可读。

## MyBatis 集成

`tenon-data-mybatis` 依赖 `tenon-data`，并在 `org.tenonframework.data.mybatis.page` 下提供两个助手。不安装 MyBatis 拦截器，也不改写 SQL。

### PageQuery

在同一会话内先查 count 再查 rows 并组装 `Page`。策略与 `MapperProxy` 一致：优先复用 `SqlSessionContext` 中的事务会话，否则开启短生命周期的自动提交会话。count 为 0 或 offset 越过总数时**跳过 rows 查询**。

```java
Page<User> page = PageQuery.query("db1", factory, UserMapper.class, request,
        UserMapper::countAll,
        (mapper, req) -> mapper.selectPage(req, orderBy));
```

`PageQuery.query(factory, ...)` 是简化重载，不加入任何事务。

### OrderBy

由 `Sort` 与 `property -> column` 白名单生成安全的 `ORDER BY` 片段。未知属性、非法列名都抛 `IllegalArgumentException`（fail-fast），方向来自枚举而非用户文本。

```java
Map<String, String> columns = Map.of("name", "name", "createTime", "create_time", "id", "id");
String orderBy = OrderBy.of(request.getSort(), columns, "id");
// Sort.parse("name") 时得到 "ORDER BY name ASC, id ASC"
```

第三个参数是可选的兜底唯一键：当它未出现在排序中时追加 `ASC`，保证非唯一排序下分页稳定。

::: warning SQL 注入
列名不能用 `#{}` 绑定，Mapper 里必须用 `${orderBy}`。**只能传 `OrderBy` 生成的值**，绝不能把原始请求参数透传进去。
:::

```xml
<select id="selectPage" resultMap="userResult">
    SELECT <include refid="columns"/> FROM users
    ${orderBy}
    LIMIT #{size} OFFSET #{offset}
</select>
```

对应 Mapper 方法 `List<User> selectPage(PageRequest req, @Param("orderBy") String orderBy)`。

## 常见坑

| 坑 | 建议 |
| --- | --- |
| `${orderBy}` 直接取用户输入 | SQL 注入；必须经 `OrderBy` 白名单 |
| 排序列不唯一 | 跨页可能重复或漏行；追加唯一键兜底 |
| 排序列无索引 | 深分页 + 排序触发 filesort；为排序列建索引 |
| `size` 传得极大 | `MAX_SIZE`（1000）会钳制；可用 `PageRequest.of(page, size, maxSize)` 调整 |
| count 与 rows 不在同一事务 | 两条语句可能看到不同快照；要求一致时放进 `@Transactional` |
| 期望 JSON 里有 `hasNext` | 它是普通方法；客户端请用 `first` / `last` / `totalPages` |

## 相关页面

- [MyBatis 多数据源](/zh/guide/data/mybatis)
- [JSON 序列化](/zh/guide/web/serialization)
- [核心 API 速查](/zh/reference/api)
