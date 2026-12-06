# teaching/jdbc

独立 JDBC 示例，入口：`/teaching/jdbc`。

`TeachingJdbcController` 直接使用 `DataSource`、`Connection`、`PreparedStatement`、`ResultSet` 和 try-with-resources，按关键词查询已审核物种。它不经过 MyBatis，专门用于对照课程中的 JDBC 知识点；正式业务仍统一使用 MyBatis Mapper。

说明：

- 使用 `?` 占位符和 `setString`/`setInt` 绑定参数，避免 SQL 注入。
- 三个 JDBC 资源都通过 try-with-resources 自动关闭。
- 查询条件限制为 `deleted_at IS NULL` 且 `review_status='APPROVED'`，不绕过知识模块的可见性规则。
- 默认 profile（scaffold）没有数据源时，页面会给出提示；使用 desktop 或 local profile 启动后即可查询。
