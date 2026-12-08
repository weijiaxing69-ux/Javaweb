package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.AuditDetails;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.*;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import java.time.LocalDateTime;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 知识模块审计组件。
 *
 * <p>把“实体快照 -> business_history JSON + operation_log”这段公共逻辑
 * 从业务 Service 中抽出来，避免每个 Service 重复拼审计对象。</p>
 */
@Component
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class KnowledgeAudit {
    private final KnowledgeMapper db;
    private final KnowledgeSupport support;
    private final OperationAuditService auditService;

    public KnowledgeAudit(KnowledgeMapper db,KnowledgeSupport support,OperationAuditService auditService) {
        this.db=db;this.support=support;this.auditService=auditService;
    }

    /** 记录新增/修改：before/after 直接传实体，自动序列化快照。 */
    public void record(SessionIdentity.Principal actor,String type,long id,Object before,Object after,
                       String action,String reason) {
        writeHistory(actor,type,id,state(before),state(after),reason,
            support.encode(before),support.encode(after));
        success(actor,action,type,id,new AuditDetails.Reason(reason));
    }

    /** 记录逻辑删除：先保存旧快照，再执行删除，最后保存带 deleted_at 的新快照。 */
    public void recordDeletion(SessionIdentity.Principal actor,String type,long id,Object before,
                               DeleteAction action,String reason) {
        String oldJson=support.encode(before);
        LocalDateTime deletedAt=LocalDateTime.now();
        action.delete(id,deletedAt);
        Object after;
        if(before instanceof Species species) after=copySpecies(species,deletedAt);
        else if(before instanceof Article article) after=copyArticle(article,deletedAt);
        else if(before instanceof KnowledgeRelation relation) after=copyRelation(relation,deletedAt);
        else {
            ((Taxon)before).setDeletedAt(deletedAt);
            after=before;
        }
        writeHistory(actor,type,id,state(before),state(after),reason,oldJson,support.encode(after));
        success(actor,"DELETE",type,id,new AuditDetails.Reason(reason));
    }

    public void success(SessionIdentity.Principal actor,String action,String type,Long id,Object detail) {
        auditService.success(actor.id(),actor.role(),action,type,id,detail);
    }

    public void batch(SessionIdentity.Principal actor,String type,int success,int failures,Object detail) {
        auditService.batch(actor.id(),actor.role(),type,success,failures,detail);
    }

    private void writeHistory(SessionIdentity.Principal actor,String type,long id,String beforeState,
                              String afterState,String reason,String oldJson,String newJson) {
        BusinessHistory history=new BusinessHistory();
        history.setType(type);
        history.setTargetId(id);
        history.setActor(actor.id());
        history.setRole(actor.role());
        history.setBefore(beforeState);
        history.setAfter(afterState);
        history.setReason(reason);
        history.setOldJson(oldJson);
        history.setNewJson(newJson);
        db.insertHistory(history);
    }

    private static String state(Object row) {
        if(row instanceof Article article) return article.getStatus();
        if(row instanceof Species species) return species.getReviewStatus();
        if(row instanceof KnowledgeRelation relation) return relation.getReviewStatus();
        return null;
    }

    private static Species copySpecies(Species source,LocalDateTime deletedAt) {
        Species copy=new Species();
        copy.setId(source.getId());
        copy.setTaxonId(source.getTaxonId());
        copy.setNameZh(source.getNameZh());
        copy.setScientificName(source.getScientificName());
        copy.setCategory(source.getCategory());
        copy.setHabitat(source.getHabitat());
        copy.setMorphology(source.getMorphology());
        copy.setIntroduction(source.getIntroduction());
        copy.setSource(source.getSource());
        copy.setProtectionLevel(source.getProtectionLevel());
        copy.setReviewStatus(source.getReviewStatus());
        copy.setMaintainerId(source.getMaintainerId());
        copy.setDeletedAt(deletedAt);
        return copy;
    }

    private static Article copyArticle(Article source,LocalDateTime deletedAt) {
        Article copy=new Article();
        copy.setId(source.getId());
        copy.setAuthorId(source.getAuthorId());
        copy.setTitle(source.getTitle());
        copy.setBody(source.getBody());
        copy.setSource(source.getSource());
        copy.setStatus(source.getStatus());
        copy.setDeletedAt(deletedAt);
        return copy;
    }

    private static KnowledgeRelation copyRelation(KnowledgeRelation source,LocalDateTime deletedAt) {
        KnowledgeRelation copy=new KnowledgeRelation();
        copy.setId(source.getId());
        copy.setSubjectId(source.getSubjectId());
        copy.setPredicate(source.getPredicate());
        copy.setObjectId(source.getObjectId());
        copy.setSource(source.getSource());
        copy.setReviewStatus(source.getReviewStatus());
        copy.setDeletedAt(deletedAt);
        return copy;
    }

    /** 由调用方提供对应 Mapper 的软删除方法。 */
    @FunctionalInterface
    public interface DeleteAction {
        int delete(long id,LocalDateTime deletedAt);
    }
}
