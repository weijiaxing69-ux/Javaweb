package cn.edu.bjfu.senzhi.modules.admin.mapper;

import java.time.LocalDateTime;
import java.util.*;
import org.apache.ibatis.annotations.*;

/**
 * 系统管理工作台的只读聚合查询。
 * 所有统计由数据库计算；筛选项（单位、作业区、类别、日期）通过参数下推，
 * 保证概览、图表、明细和导出使用同一口径。
 */
@Mapper
public interface AdminStatsMapper {

    @Select("""
        <script>
        SELECT
          (SELECT COUNT(*) FROM species s
             WHERE s.deleted_at IS NULL
             <if test='category != null'> AND s.category=#{category}</if>
             <if test='from != null'> AND s.created_at &gt;= #{from}</if>
             <if test='to != null'> AND s.created_at &lt;= #{to}</if>) AS speciesTotal,
          (SELECT COUNT(*) FROM species s
             WHERE s.deleted_at IS NULL AND s.category='ANIMAL'
             <if test='from != null'> AND s.created_at &gt;= #{from}</if>
             <if test='to != null'> AND s.created_at &lt;= #{to}</if>) AS animalTotal,
          (SELECT COUNT(*) FROM species s
             WHERE s.deleted_at IS NULL AND s.category='PLANT'
             <if test='from != null'> AND s.created_at &gt;= #{from}</if>
             <if test='to != null'> AND s.created_at &lt;= #{to}</if>) AS plantTotal,
          (SELECT COUNT(*) FROM taxon) AS taxonTotal,
          (SELECT COUNT(*) FROM species_sample smp
             WHERE smp.deleted_at IS NULL
             <if test='organizationId != null'> AND smp.organization_id=#{organizationId}</if>
             <if test='workAreaId != null'> AND smp.work_area_id=#{workAreaId}</if>
             <if test='from != null'> AND smp.created_at &gt;= #{from}</if>
             <if test='to != null'> AND smp.created_at &lt;= #{to}</if>) AS sampleTotal,
          (SELECT COUNT(*) FROM observation o
             WHERE o.deleted_at IS NULL
             <if test='organizationId != null'> AND o.organization_id=#{organizationId}</if>
             <if test='workAreaId != null'> AND o.work_area_id=#{workAreaId}</if>
             <if test='from != null'> AND o.observed_at &gt;= #{from}</if>
             <if test='to != null'> AND o.observed_at &lt;= #{to}</if>) AS observationTotal,
          (SELECT COUNT(*) FROM article a
             WHERE a.deleted_at IS NULL
             <if test='from != null'> AND a.created_at &gt;= #{from}</if>
             <if test='to != null'> AND a.created_at &lt;= #{to}</if>) AS articleTotal,
          (SELECT COUNT(*) FROM post p
             WHERE p.deleted_at IS NULL
             <if test='from != null'> AND p.created_at &gt;= #{from}</if>
             <if test='to != null'> AND p.created_at &lt;= #{to}</if>) AS postTotal,
          (SELECT COUNT(*) FROM expert_question q
             WHERE q.deleted_at IS NULL
             <if test='from != null'> AND q.created_at &gt;= #{from}</if>
             <if test='to != null'> AND q.created_at &lt;= #{to}</if>) AS questionTotal,
          (SELECT COUNT(*) FROM sys_user WHERE deleted_at IS NULL) AS userTotal,
          (SELECT COUNT(*) FROM organization WHERE deleted_at IS NULL) AS organizationTotal,
          (SELECT COUNT(*) FROM work_area wa
             WHERE wa.deleted_at IS NULL
             <if test='organizationId != null'> AND wa.organization_id=#{organizationId}</if>
             <if test='workAreaId != null'> AND wa.id=#{workAreaId}</if>) AS workAreaTotal,
          (SELECT COUNT(*) FROM field_task t
             WHERE t.deleted_at IS NULL
             <if test='workAreaId != null'> AND t.work_area_id=#{workAreaId}</if>
             <if test='organizationId != null'> AND t.project_id IN (SELECT id FROM project WHERE organization_id=#{organizationId} AND deleted_at IS NULL)</if>
             <if test='from != null'> AND t.starts_at &gt;= #{from}</if>
             <if test='to != null'> AND t.starts_at &lt;= #{to}</if>) AS taskTotal,
          (SELECT COUNT(*) FROM plan_site) AS planSiteTotal
        </script>
        """)
    Map<String, Object> counts(
            @Param("category") String category,
            @Param("organizationId") Long organizationId,
            @Param("workAreaId") Long workAreaId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Select("""
        <script>
        SELECT t.status AS status, COUNT(*) AS total
        FROM field_task t
        WHERE t.deleted_at IS NULL
        <if test='workAreaId != null'> AND t.work_area_id=#{workAreaId}</if>
        <if test='organizationId != null'> AND t.project_id IN (SELECT id FROM project WHERE organization_id=#{organizationId} AND deleted_at IS NULL)</if>
        <if test='from != null'> AND t.starts_at &gt;= #{from}</if>
        <if test='to != null'> AND t.starts_at &lt;= #{to}</if>
        GROUP BY t.status
        ORDER BY FIELD(t.status,'DRAFT','PENDING_ACCEPT','PENDING_START','RUNNING','PENDING_REVIEW','NEEDS_CORRECTION','COMPLETED','CANCELLED','ARCHIVED')
        </script>
        """)
    List<Map<String, Object>> taskStates(
            @Param("organizationId") Long organizationId,
            @Param("workAreaId") Long workAreaId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Select("""
        <script>
        SELECT id, name, center_longitude AS longitude, center_latitude AS latitude,
               boundary, status
        FROM work_area
        WHERE deleted_at IS NULL AND center_longitude IS NOT NULL AND center_latitude IS NOT NULL
        <if test='organizationId != null'> AND organization_id=#{organizationId}</if>
        ORDER BY id
        </script>
        """)
    List<Map<String, Object>> workAreas(@Param("organizationId") Long organizationId);

    /** 分区边界：概览地图用虚线与作业区区分。 */
    @Select("""
        <script>
        SELECT s.id, s.work_area_id AS workAreaId, s.code, s.name, s.boundary, s.status
        FROM subarea s JOIN work_area wa ON wa.id=s.work_area_id
        WHERE s.deleted_at IS NULL AND wa.deleted_at IS NULL
        <if test='organizationId != null'> AND wa.organization_id=#{organizationId}</if>
        <if test='workAreaId != null'> AND s.work_area_id=#{workAreaId}</if>
        ORDER BY s.id
        </script>
        """)
    List<Map<String, Object>> subareas(
            @Param("organizationId") Long organizationId,
            @Param("workAreaId") Long workAreaId);

    @Select("""
        <script>
        SELECT s.id, s.name_zh AS nameZh, s.scientific_name AS scientificName, s.category, s.created_at AS createdAt
        FROM species s
        WHERE s.deleted_at IS NULL
        <if test='category != null'> AND s.category=#{category}</if>
        ORDER BY s.id DESC LIMIT #{limit}
        </script>
        """)
    List<Map<String, Object>> recentSpecies(@Param("category") String category, @Param("limit") int limit);

    @Select("""
        <script>
        SELECT t.id, t.task_no AS taskNo, t.name, t.method, t.status, t.starts_at AS startsAt
        FROM field_task t
        WHERE t.deleted_at IS NULL
        <if test='workAreaId != null'> AND t.work_area_id=#{workAreaId}</if>
        <if test='organizationId != null'> AND t.project_id IN (SELECT id FROM project WHERE organization_id=#{organizationId} AND deleted_at IS NULL)</if>
        ORDER BY t.id DESC LIMIT #{limit}
        </script>
        """)
    List<Map<String, Object>> recentTasks(
            @Param("organizationId") Long organizationId,
            @Param("workAreaId") Long workAreaId,
            @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM operation_log")
    long logCount();

    @Select("SELECT id, actor_id AS actorId, actor_role AS actorRole, action, target_type AS targetType, target_id AS targetId, result, detail, created_at AS createdAt FROM operation_log ORDER BY id DESC LIMIT #{size} OFFSET #{offset}")
    List<Map<String, Object>> logs(@Param("size") int size, @Param("offset") int offset);

    // —— 导出：任务 / 样本 / 观察 ——

    @Select("""
        <script>
        SELECT t.task_no AS taskNo, t.name, wa.name AS workAreaName, p.name AS projectName,
               o.name AS organizationName, t.method, t.status, t.starts_at AS startsAt, t.ends_at AS endsAt,
               u.display_name AS leaderName
        FROM field_task t
        JOIN project p ON p.id=t.project_id
        JOIN organization o ON o.id=p.organization_id
        LEFT JOIN work_area wa ON wa.id=t.work_area_id
        LEFT JOIN sys_user u ON u.id=t.leader_id
        WHERE t.deleted_at IS NULL
        <if test='organizationId != null'> AND p.organization_id=#{organizationId}</if>
        <if test='workAreaId != null'> AND t.work_area_id=#{workAreaId}</if>
        <if test='from != null'> AND t.starts_at &gt;= #{from}</if>
        <if test='to != null'> AND t.starts_at &lt;= #{to}</if>
        ORDER BY t.id
        </script>
        """)
    List<Map<String, Object>> exportTasks(
            @Param("organizationId") Long organizationId,
            @Param("workAreaId") Long workAreaId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Select("""
        <script>
        SELECT smp.id, smp.media_type AS mediaType, s.name_zh AS speciesName, wa.name AS workAreaName,
               o.name AS organizationName, smp.review_status AS reviewStatus, smp.collected_at AS collectedAt
        FROM species_sample smp
        LEFT JOIN species s ON s.id=smp.species_id
        LEFT JOIN work_area wa ON wa.id=smp.work_area_id
        LEFT JOIN organization o ON o.id=smp.organization_id
        WHERE smp.deleted_at IS NULL
        <if test='organizationId != null'> AND smp.organization_id=#{organizationId}</if>
        <if test='workAreaId != null'> AND smp.work_area_id=#{workAreaId}</if>
        <if test='from != null'> AND smp.created_at &gt;= #{from}</if>
        <if test='to != null'> AND smp.created_at &lt;= #{to}</if>
        ORDER BY smp.id
        </script>
        """)
    List<Map<String, Object>> exportSamples(
            @Param("organizationId") Long organizationId,
            @Param("workAreaId") Long workAreaId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Select("""
        <script>
        SELECT o.id, s.name_zh AS speciesName, o.provisional_name AS provisionalName, wa.name AS workAreaName,
               org.name AS organizationName, o.quantity, o.observed_at AS observedAt,
               o.longitude, o.latitude, o.location_source AS locationSource
        FROM observation o
        LEFT JOIN species s ON s.id=o.species_id
        LEFT JOIN work_area wa ON wa.id=o.work_area_id
        LEFT JOIN organization org ON org.id=o.organization_id
        WHERE o.deleted_at IS NULL
        <if test='organizationId != null'> AND o.organization_id=#{organizationId}</if>
        <if test='workAreaId != null'> AND o.work_area_id=#{workAreaId}</if>
        <if test='from != null'> AND o.observed_at &gt;= #{from}</if>
        <if test='to != null'> AND o.observed_at &lt;= #{to}</if>
        ORDER BY o.id
        </script>
        """)
    List<Map<String, Object>> exportObservations(
            @Param("organizationId") Long organizationId,
            @Param("workAreaId") Long workAreaId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Select("SELECT id, name FROM organization WHERE deleted_at IS NULL ORDER BY id")
    List<Map<String, Object>> organizationOptions();
}
