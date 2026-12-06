package cn.edu.bjfu.senzhi.teaching.jdbc;

import cn.edu.bjfu.senzhi.teaching.aop.TeachingAudited;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 独立 JDBC 示例：PreparedStatement、ResultSet 和 try-with-resources。 */
@Controller
public class TeachingJdbcController {
    private static final Logger log = LoggerFactory.getLogger(TeachingJdbcController.class);
    private static final int MAX_ROWS = 50;
    private static final int MAX_KEYWORD = 60;
    private static final String SQL = """
            SELECT s.id, s.name_zh, s.scientific_name, s.category, t.name_zh AS taxon_name
              FROM species s
              JOIN taxon t ON t.id = s.taxon_id
             WHERE s.deleted_at IS NULL
               AND t.deleted_at IS NULL
               AND s.review_status = 'APPROVED'
               AND (? = '' OR s.name_zh LIKE ? ESCAPE '!' OR s.scientific_name LIKE ? ESCAPE '!')
             ORDER BY s.id
             LIMIT ?
            """;

    private final ObjectProvider<DataSource> dataSourceProvider;

    public TeachingJdbcController(ObjectProvider<DataSource> dataSourceProvider) {
        this.dataSourceProvider = dataSourceProvider;
    }

    @TeachingAudited("JDBC 物种查询")
    @GetMapping("/teaching/jdbc")
    public String page(@RequestParam(required = false) String keyword, Model model) {
        String clean = keyword == null ? "" : keyword.trim();
        if (clean.length() > MAX_KEYWORD) {
            clean = clean.substring(0, MAX_KEYWORD);
            model.addAttribute("error", "关键词不能超过 " + MAX_KEYWORD + " 个字符");
        }
        model.addAttribute("keyword", clean);
        model.addAttribute("maxRows", MAX_ROWS);

        DataSource dataSource = dataSourceProvider.getIfAvailable();
        if (dataSource == null) {
            model.addAttribute("error", "当前没有配置数据源，请使用 desktop 或 local profile 启动。");
            return "teaching/jdbc";
        }
        long started = System.nanoTime();
        try {
            model.addAttribute("rows", query(dataSource, clean));
            model.addAttribute("elapsedMs", (System.nanoTime() - started) / 1_000_000);
        } catch (SQLException ex) {
            log.error("JDBC teaching query failed", ex);
            model.addAttribute("error", "JDBC 查询失败，请检查数据库连接。");
        }
        return "teaching/jdbc";
    }

    private List<TeachingSpecies> query(DataSource dataSource, String keyword) throws SQLException {
        List<TeachingSpecies> rows = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL)) {
            statement.setString(1, keyword);
            String like = likePattern(keyword);
            statement.setString(2, like);
            statement.setString(3, like);
            statement.setInt(4, MAX_ROWS);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(new TeachingSpecies(
                            resultSet.getLong("id"),
                            resultSet.getString("name_zh"),
                            resultSet.getString("scientific_name"),
                            resultSet.getString("category"),
                            resultSet.getString("taxon_name")));
                }
            }
        }
        return rows;
    }

    private String likePattern(String keyword) {
        String escaped = keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }
}
