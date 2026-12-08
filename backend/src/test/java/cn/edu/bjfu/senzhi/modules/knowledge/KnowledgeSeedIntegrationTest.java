package cn.edu.bjfu.senzhi.modules.knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;

/**
 * 初始化数据验收：在临时数据库中执行 schema + seed，核对最终演示数据量。
 *
 * <p>默认跳过；本机 MySQL 可用时执行
 * {@code mvn -f backend/pom.xml test -Dsenzhi.seed.verify=true}。
 * 测试只操作临时库 {@code senzhi_seed_verify}，结束后删除。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("local")
@EnabledIfSystemProperty(named = "senzhi.seed.verify", matches = "true")
class KnowledgeSeedIntegrationTest {
    private static final String VERIFY_DB = "senzhi_seed_verify";

    @Autowired
    private DataSource dataSource;

    @Test
    void seedProvidesFinalDemoDataAndQuestionMatching() throws Exception {
        Path database = databaseDirectory();
        try (Connection connection = dataSource.getConnection()) {
            recreateDatabase(connection);
            run(connection, database.resolve("schema/01_基础表.sql"));
            run(connection, database.resolve("schema/02_只读视图.sql"));
            run(connection, database.resolve("schema/03_基础角色种子.sql"));
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("INSERT INTO sys_user(username,password_hash,display_name,status) "
                    + "VALUES('seed_verify','x','种子验证账号','ACTIVE')");
            }
            run(connection, database.resolve("seeds/06_knowledge_demo.sql"));

            assertEquals(30, count(connection, "SELECT COUNT(*) FROM species WHERE deleted_at IS NULL"));
            assertEquals(106, count(connection, "SELECT COUNT(*) FROM taxon WHERE deleted_at IS NULL"));
            assertEquals(30, count(connection, "SELECT COUNT(*) FROM knowledge_entity "
                + "WHERE entity_type='SPECIES' AND deleted_at IS NULL"));
            assertEquals(63, count(connection, "SELECT COUNT(*) FROM knowledge_entity WHERE deleted_at IS NULL"));
            assertEquals(46, count(connection, "SELECT COUNT(*) FROM knowledge_relation "
                + "WHERE deleted_at IS NULL"), "知识关系 46 条");
            assertEquals(20, count(connection, "SELECT COUNT(*) FROM chat_session WHERE deleted_at IS NULL"));
            assertEquals(20, count(connection, "SELECT COUNT(*) FROM chat_message WHERE message_type='USER'"));
            assertEquals(20, count(connection, "SELECT COUNT(*) FROM chat_message WHERE message_type='ASSISTANT'"));
            assertTrue(count(connection, "SELECT COUNT(*) FROM answer_reference") >= 20, "引用至少 20 条");

            assertEquals("大熊猫", firstMatch(connection, "大熊猫吃什么"),
                "长句应通过“问题包含节点名”命中大熊猫");
        } finally {
            try (Connection cleanup = dataSource.getConnection(); Statement statement = cleanup.createStatement()) {
                statement.execute("DROP DATABASE IF EXISTS " + VERIFY_DB);
            }
        }
    }

    private static Path databaseDirectory() {
        Path parent = Paths.get("..").toAbsolutePath().normalize();
        Path candidate = parent.resolve("database");
        if (Files.isDirectory(candidate)) return candidate;
        Path local = Paths.get("database").toAbsolutePath().normalize();
        assertTrue(Files.isDirectory(local), "找不到 database 目录，请在 代码/ 目录下运行测试");
        return local;
    }

    private static void recreateDatabase(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS " + VERIFY_DB);
            statement.execute("CREATE DATABASE " + VERIFY_DB
                + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            statement.execute("USE " + VERIFY_DB);
        }
    }

    private static void run(Connection connection, Path script) {
        assertTrue(Files.exists(script), "缺少脚本：" + script);
        ScriptUtils.executeSqlScript(connection, new FileSystemResource(script));
    }

    private static long count(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getLong(1);
        }
    }

    /**
     * 与 KnowledgeMapper.xml 的 matchEntities 保持同一匹配规则，
     * 用来验证“问题包含节点名”的排序优先级。
     */
    private static String firstMatch(Connection connection, String question) throws Exception {
        String sql = """
            SELECT e.name FROM knowledge_entity e
            LEFT JOIN species s ON s.id=e.species_id
            LEFT JOIN article a ON a.id=e.article_id
            WHERE e.deleted_at IS NULL
              AND (e.species_id IS NULL OR (s.deleted_at IS NULL AND s.review_status='APPROVED'))
              AND (e.article_id IS NULL OR (a.deleted_at IS NULL AND a.status='PUBLISHED'))
              AND (e.name LIKE CONCAT('%',?, '%')
                   OR e.description LIKE CONCAT('%',?, '%')
                   OR (CHAR_LENGTH(e.name)>=2 AND ? LIKE CONCAT('%',e.name, '%')))
            ORDER BY
              CASE
                  WHEN e.name=? THEN 0
                  WHEN CHAR_LENGTH(e.name)>=2 AND ? LIKE CONCAT('%',e.name, '%') THEN 1
                  WHEN e.name LIKE CONCAT('%',?, '%') THEN 2
                  ELSE 3
              END,
              CHAR_LENGTH(e.name) DESC,
              e.id
            LIMIT 5
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 1; index <= 6; index++) statement.setString(index, question);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString(1) : null;
            }
        }
    }
}
