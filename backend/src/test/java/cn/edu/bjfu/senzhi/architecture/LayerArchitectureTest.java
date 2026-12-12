package cn.edu.bjfu.senzhi.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

class LayerArchitectureTest {
    private static final Path MODULES = Path.of("src/main/java/cn/edu/bjfu/senzhi/modules");

    @Test
    void moduleLayersHaveNoReverseDependencies() throws IOException {
        List<Path> files;
        try (Stream<Path> paths = Files.walk(MODULES)) {
            files = paths.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".java")).toList();
        }
        assertFalse(files.isEmpty(), "module sources should exist");

        for (Path file : files) {
            String source = Files.readString(file, StandardCharsets.UTF_8);
            String relative = MODULES.relativize(file).toString();
            if (relative.contains("\\controller\\") || relative.contains("/controller/")) {
                assertFalse(source.matches("(?s).*import\\s+[^;]*\\.mapper\\.[^;]*;.*"),
                        relative + " must delegate persistence access to a Service");
                assertFalse(source.matches("(?s).*@(Select|Insert|Update|Delete)(Provider)?\\s*\\(.*"),
                        relative + " must not declare SQL mappings");
            }
            if (relative.contains("\\service\\") || relative.contains("/service/")) {
                assertFalse(source.matches("(?s).*import\\s+[^;]*\\.controller\\.[^;]*;.*"),
                        relative + " must not depend on the HTTP layer");
            }
            if (relative.contains("\\mapper\\") || relative.contains("/mapper/")) {
                assertFalse(source.matches("(?s).*import\\s+[^;]*\\.service\\.[^;]*;.*"),
                        relative + " must not depend on business-service classes");
                assertFalse(source.matches("(?s).*import\\s+[^;]*\\.controller\\.[^;]*;.*"),
                        relative + " must not depend on controllers");
            }
        }
    }

    @Test
    void sqlMapperXmlsUseTheirMapperNamespace() throws IOException {
        Path mapperRoot = Path.of("src/main/resources/mapper");
        try (Stream<Path> paths = Files.walk(mapperRoot)) {
            for (Path xml : paths.filter(path -> path.toString().endsWith("Mapper.xml")).toList()) {
                String source = Files.readString(xml, StandardCharsets.UTF_8);
                assertTrue(source.contains("<mapper namespace="), xml + " must declare a MyBatis mapper namespace");
            }
        }
    }

    @Test
    void everyMapperXmlBuildsItsMappedStatements() throws IOException {
        Path mapperRoot = Path.of("src/main/resources/mapper");
        Configuration configuration = new Configuration();
        try (Stream<Path> paths = Files.walk(mapperRoot)) {
            for (Path xml : paths.filter(path -> path.toString().endsWith("Mapper.xml")).toList()) {
                try (InputStream input = Files.newInputStream(xml)) {
                    new XMLMapperBuilder(input, configuration, xml.toString(), configuration.getSqlFragments()).parse();
                }
            }
        }
        assertTrue(configuration.getMappedStatementNames().size() >= 100,
                "all migrated mapper XML statements should be registered");

        var insert = configuration.getMappedStatement(
                "cn.edu.bjfu.senzhi.modules.community.mapper.CommunityMapper.insert");
        var update = configuration.getMappedStatement(
                "cn.edu.bjfu.senzhi.modules.community.mapper.CommunityMapper.update");
        Map<String, Object> arguments = Map.of(
                "table", "post",
                "id", 9L,
                "row", Map.of("status", "PENDING", "category", "WILDLIFE"));
        var insertSql = insert.getBoundSql(arguments);
        var updateSql = update.getBoundSql(arguments);
        assertTrue(insertSql.getSql().contains("`status`") && insertSql.getSql().contains("`category`"),
                "dynamic insert columns should resolve from the closed table/column whitelist");
        assertTrue(updateSql.getSql().contains("`status`=?") && updateSql.getSql().contains("`category`=?"),
                "dynamic update columns should resolve to bound parameters");
        assertTrue(insertSql.getParameterMappings().size() >= 2);
        assertTrue(updateSql.getParameterMappings().size() >= 3);

        var fieldworkInsert = configuration.getMappedStatement(
                "cn.edu.bjfu.senzhi.modules.fieldwork.mapper.FieldworkMapper.insert");
        var fieldworkUpdate = configuration.getMappedStatement(
                "cn.edu.bjfu.senzhi.modules.fieldwork.mapper.FieldworkMapper.update");
        Map<String, Object> fieldworkArguments = Map.of(
                "table", "work_area",
                "id", 4L,
                "row", Map.of("name", "North ridge", "status", "ACTIVE"));
        assertTrue(fieldworkInsert.getBoundSql(fieldworkArguments).getSql().contains("`work_area`"));
        assertTrue(fieldworkUpdate.getBoundSql(fieldworkArguments).getParameterMappings().size() >= 3);
    }
}
