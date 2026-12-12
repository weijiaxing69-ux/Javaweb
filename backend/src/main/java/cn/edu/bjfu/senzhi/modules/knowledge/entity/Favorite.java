package cn.edu.bjfu.senzhi.modules.knowledge.entity;

import java.time.LocalDateTime;

/**
 * 物种收藏，对应 favorite 表。
 *
 * <p>取消收藏只把 is_active 置 0，同一用户和物种始终只有一行。</p>
 */
public class Favorite {
    /** 收藏记录主键，自增。 */
    private Long id;
    /** 收藏用户 id。 */
    private Long userId;
    /** 被收藏的物种 id。 */
    private Long speciesId;
    /** 收藏是否有效：true 已收藏、false 已取消；同一用户与物种始终只有一行。 */
    private Boolean isActive;
    /** 首次收藏时间。 */
    private LocalDateTime createdAt;
    /** 最后更新时间，取消或恢复收藏时变化。 */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getSpeciesId() { return speciesId; }
    public void setSpeciesId(Long speciesId) { this.speciesId = speciesId; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
