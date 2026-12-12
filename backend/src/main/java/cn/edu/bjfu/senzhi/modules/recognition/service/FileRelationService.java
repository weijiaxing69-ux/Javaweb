package cn.edu.bjfu.senzhi.modules.recognition.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRecord;
import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRelation;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRecordMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRelationMapper;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(prefix = "senzhi.recognition", name = "enabled", havingValue = "true")
public class FileRelationService {

    private static final Set<String> TARGET_TYPES = Set.of(
            "EXPERT_APPLICATION", "POST_REVISION", "ARTICLE",
            "EXPERT_QUESTION", "EXPERT_MESSAGE", "FLIGHT_RECORD", "TASK_SUBMISSION",
            "FIELD_EXECUTION_SITE");

    private final FileRecordMapper fileRecordMapper;
    private final FileRelationMapper fileRelationMapper;

    public FileRelationService(FileRecordMapper fileRecordMapper, FileRelationMapper fileRelationMapper) {
        this.fileRecordMapper = fileRecordMapper;
        this.fileRelationMapper = fileRelationMapper;
    }

    public void link(long fileId, String targetType, long targetId, String usageCode, CurrentUser user) {
        if (!TARGET_TYPES.contains(targetType) || targetId <= 0 || usageCode == null || usageCode.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RELATION", "附件关联参数不合法");
        }
        requireOwnedFile(fileId, user);
        FileRelation relation = new FileRelation();
        relation.setFileId(fileId);
        relation.setTargetType(targetType);
        relation.setTargetId(targetId);
        relation.setUsageCode(usageCode.trim().toUpperCase());
        fileRelationMapper.insert(relation);
    }

    public void unlink(long fileId, String targetType, long targetId, String usageCode, CurrentUser user) {
        requireOwnedFile(fileId, user);
        fileRelationMapper.delete(fileId, targetType, targetId, usageCode);
    }

    private FileRecord requireOwnedFile(long fileId, CurrentUser user) {
        FileRecord record = fileRecordMapper.findById(fileId);
        if (record == null || record.getDeletedAt() != null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", "文件不存在");
        }
        if (!user.isOwner(record.getUploadedBy())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权操作该文件");
        }
        return record;
    }
}
