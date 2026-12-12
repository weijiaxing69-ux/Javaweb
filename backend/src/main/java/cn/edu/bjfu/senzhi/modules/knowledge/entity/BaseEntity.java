package cn.edu.bjfu.senzhi.modules.knowledge.entity;

import java.time.LocalDateTime;

/**
 * 知识模块实体的公共字段。
 *
 * <p>MyBatis 开启 map-underscore-to-camel-case 后，会把
 * created_at / updated_at / deleted_at 自动映射到这里的属性。
 * 实体使用 JavaBean 写法，因为 MyBatis 需要 setter 回填查询结果和自增主键。</p>
 */
public abstract class BaseEntity {
    /** 主键，数据库自增；返回前端时由 view 层转成字符串，避免 JS 大整数精度丢失。 */
    private Long id;
    /** 创建时间，对应 created_at。 */
    private LocalDateTime createdAt;
    /** 最后更新时间，对应 updated_at，由数据库自动维护。 */
    private LocalDateTime updatedAt;
    /** 逻辑删除时间，对应 deleted_at；null 表示记录仍有效。 */
    private LocalDateTime deletedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
    public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }
}
