# Data objects and paging

`tenon-data` holds the framework's basic data objects and paging algorithms: page requests, paged results, sorting descriptions and query result carriers. It depends only on `tenon-core`, registers no SPI provider, adds no configuration section and pulls in no Jackson or HTTP container dependency. Add the artifact and use the types directly.

```xml
<dependency>
    <groupId>org.tenonframework</groupId>
    <artifactId>tenon-data</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

Packages: `org.tenonframework.data.page` for paging and sorting, `org.tenonframework.data.result` for query results. All objects are immutable and defensive-copy their collections.

## PageRequest

A 1-based page number, a page size and an optional `Sort`. Invalid input is **clamped, not rejected**, so it can be built straight from web query parameters.

| Input | Result |
| --- | --- |
| `page < 1` | `1` (`DEFAULT_PAGE`) |
| `size < 1` | `20` (`DEFAULT_SIZE`), capped by `maxSize` |
| `size > maxSize` | `maxSize` (`MAX_SIZE` = 1000 by default) |
| `sort == null` | `Sort.unsorted()` |

```java
PageRequest request = PageRequest.of(2, 10, Sort.parse("name:desc"));
request.offset();       // 10L, computed in long
request.limit();        // 10
request.endOffset();    // 20L
request.next();         // page 3, same size and sort
request.withSize(50);   // copy with a different size
```

`getPage()`, `getSize()`, `getSort()` and `getOffset()` are JavaBean getters, so a `PageRequest` can be passed directly to a MyBatis mapper and referenced as `#{offset}`, `#{size}`.

## Paging algorithms

`Paging` is a stateless utility; every derived value in the framework comes from it. Arithmetic uses `long` where `int` could overflow.

| Method | Behaviour |
| --- | --- |
| `offset(page, size)` | `((long) page - 1) * size`, `0` for invalid input |
| `totalPages(total, size)` | `(total - 1) / size + 1`, `0` when empty, capped at `Integer.MAX_VALUE` |
| `clampPage(page, totalPages)` | Clamps into `1..totalPages`, returns `1` when there are no pages |
| `lastOffset(total, size)` | Offset of the last page |
| `window(current, totalPages, radius)` | Continuous navigation window, padded at the edges (default radius 2) |
| `slice(list, request)` | In-memory paging, returns an unmodifiable copy |
| `sort(list, comparator)` | Stable sort of a copy, `null` comparator means natural ordering |

`(total - 1) / size + 1` is used instead of `(total + size - 1) / size` so that a very large `total` cannot overflow before the division.

## Page&lt;T&gt;

An immutable page of rows plus its metadata.

```java
Page<String> page = Page.of(List.of("a", "b", "c"), PageRequest.of(2, 10), 25);
page.getTotal();            // 25
page.getTotalPages();       // 3
page.getNumberOfElements(); // 3
page.getNavPages();         // [1, 2, 3]
page.hasNext();             // true (plain method, not a JSON property)
page.map(String::length);   // Page<Integer>, metadata preserved
```

Because the web layer serializes controller results with Jackson, the getters define the JSON shape:

```json
{
  "content": ["a", "b", "c"],
  "page": 2, "size": 10, "total": 25, "totalPages": 3,
  "offset": 10, "numberOfElements": 3, "navPages": [1, 2, 3],
  "sort": { "orders": [], "sorted": false },
  "first": false, "last": false, "empty": false
}
```

`hasNext()` and `hasPrevious()` are plain methods and therefore **not** serialized. With `web.serialization.long-as-string: true`, `total` and `offset` are written as strings. See [JSON serialization](/guide/web/serialization).

## QueryResult&lt;T&gt;

A carrier for the outcome of a query: `rows`, `total`, the originating `PageRequest`, `elapsedMillis` and a `metadata` map. It carries no `code` or `message` — it describes data, not an API response envelope.

```java
QueryResult<User> result = QueryResult.of(users, request, 120, 8L,
        Map.of("source", "db1"));
result.withMetadata("trace", "t-1");   // copy with one more entry
result.asPage();                       // Page<User>, same rows, no duplication
```

`total = UNKNOWN_TOTAL` (-1) marks a query that did not count hits; `asPage()` then throws `IllegalStateException`. A negative `total` in `Page.of` is treated as zero.

## Sorting

`Sort` holds an ordered list of `Order` rules; each `Order` is a logical property name plus a `Direction`. A property is a **logical name** such as `userName`, not a database column.

```java
Sort sort = Sort.parse("name:asc,createTime:desc,id");
Sort.by("id", Direction.DESC);
sort.and("age", Direction.ASC);   // returns a new sort
sort.getOrders();                 // unmodifiable list
```

`Sort.parse` splits on commas, accepts `property` or `property:direction`, ignores empty segments and defaults to `ASC`. `Direction.from` also accepts `ascending`, `descending`, `up`, `down` and blank text (ASC). Invalid property names (`[A-Za-z0-9_.]+` only) and directions are rejected.

`Order.getDirection()` returns a **string** (`ASC` / `DESC`) rather than the enum, so JSON stays readable even when `web.serialization.enum-as-name` is off and enums are written as ordinals.

## MyBatis integration

`tenon-data-mybatis` depends on `tenon-data` and adds two helpers in `org.tenonframework.data.mybatis.page`. No MyBatis interceptor is installed and no SQL is rewritten.

### PageQuery

Runs a count query then a row query in the same session and assembles a `Page`. It mirrors `MapperProxy`: an active `SqlSessionContext` session is reused, otherwise a short auto-commit session is opened. A zero count or an offset beyond the total **skips the row query**.

```java
Page<User> page = PageQuery.query("db1", factory, UserMapper.class, request,
        UserMapper::countAll,
        (mapper, req) -> mapper.selectPage(req, orderBy));
```

`PageQuery.query(factory, ...)` is a shorter overload that never joins a transaction.

### OrderBy

Builds a safe `ORDER BY` fragment from a `Sort` and a whitelist of `property -> column` mappings. Unknown properties and illegal column names throw `IllegalArgumentException` (fail-fast), and the direction comes from the enum, never from user text.

```java
Map<String, String> columns = Map.of("name", "name", "createTime", "create_time", "id", "id");
String orderBy = OrderBy.of(request.getSort(), columns, "id");
// "ORDER BY name ASC, id ASC" for Sort.parse("name")
```

The third argument is an optional tie breaker: a unique key appended as `ASC` when it is not already in the sort, which keeps paging stable for non-unique sorts.

::: warning SQL injection
Column names cannot be bound with `#{}`, so the mapper uses `${orderBy}`. **Only ever pass the value produced by `OrderBy`**, never a raw request parameter.
:::

```xml
<select id="selectPage" resultMap="userResult">
    SELECT <include refid="columns"/> FROM users
    ${orderBy}
    LIMIT #{size} OFFSET #{offset}
</select>
```

Combined with the mapper method `List<User> selectPage(PageRequest req, @Param("orderBy") String orderBy)`.

## Common pitfalls

| Pitfall | Guidance |
| --- | --- |
| `${orderBy}` built from user input | SQL injection; always go through the `OrderBy` whitelist |
| Non-unique sort | Rows may repeat or disappear across pages; append a unique tie breaker |
| Sorting without an index on the column | Deep paging plus sorting triggers filesort; index the sort columns |
| `size` set very large | `MAX_SIZE` (1000) clamps it; tune with `PageRequest.of(page, size, maxSize)` |
| Count and rows not in one transaction | The two statements can see different snapshots; call inside `@Transactional` when consistency matters |
| Expecting `hasNext` in JSON | It is a plain method; use `first` / `last` / `totalPages` on the client |

## Related pages

- [MyBatis multi-datasource](/guide/data/mybatis)
- [JSON serialization](/guide/web/serialization)
- [Core API](/reference/api)
