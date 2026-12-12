package cn.edu.bjfu.senzhi.modules.execution.service;

import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.ExecutionMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.CurrentActorPort;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskExecutionPort;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUserProvider;
import cn.edu.bjfu.senzhi.modules.recognition.service.FileRelationService;
import cn.edu.bjfu.senzhi.modules.recognition.storage.FileStorageService;
import cn.edu.bjfu.senzhi.modules.recognition.storage.StoredMedia;
import cn.edu.bjfu.senzhi.modules.recognition.vo.FileInfoVO;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Task scoped media operations shared by the drone and ground submission screens. */
@Service
@Profile("local")
@ConditionalOnProperty(prefix = "senzhi.recognition", name = "enabled", havingValue = "true")
public class ExecutionMediaService {
    private final ObjectProvider<CurrentActorPort> actorProvider;
    private final ObjectProvider<TaskExecutionPort> taskProvider;
    private final CurrentUserProvider userProvider;
    private final ExecutionMapper mapper;
    private final FileStorageService storage;
    private final FileRelationService relations;

    public ExecutionMediaService(ObjectProvider<CurrentActorPort> actorProvider,
                                 ObjectProvider<TaskExecutionPort> taskProvider,
                                 CurrentUserProvider userProvider,
                                 ExecutionMapper mapper,
                                 FileStorageService storage,
                                 FileRelationService relations) {
        this.actorProvider = actorProvider;
        this.taskProvider = taskProvider;
        this.userProvider = userProvider;
        this.mapper = mapper;
        this.storage = storage;
        this.relations = relations;
    }

    public List<Map<String, Object>> taskMedia(String taskId) {
        long task = taskId(taskId);
        access(taskId);
        return addContentUrls(mapper.selectTaskMedia(task), taskId);
    }

    public List<Map<String, Object>> flightMedia(String taskId, String flightId) {
        long task = taskId(taskId);
        long flight = id(flightId, "flightId");
        access(taskId);
        if (mapper.selectFlightOwner(task, flight) == null) throw PlanDraftException.notFound("找不到该任务的架次记录。");
        return addContentUrls(mapper.selectFlightMedia(task, flight), taskId);
    }

    public List<Map<String, Object>> uploadFlightMedia(String taskId, String flightId, MultipartFile[] files) {
        long task = taskId(taskId);
        long flight = id(flightId, "flightId");
        long actor = access(taskId);
        Map<String, Object> record = mapper.selectFlightOwner(task, flight);
        if (record == null) throw PlanDraftException.notFound("找不到该任务的架次记录。");
        if (number(record.get("operatorId")) != actor) throw PlanDraftException.conflict("只有该架次的执行人员可以上传原始影像。");
        return upload(taskId, actor, flight, "FLIGHT_RECORD", files);
    }

    public List<Map<String, Object>> uploadSubmissionMedia(String taskId, String submissionId, MultipartFile[] files) {
        long task = taskId(taskId);
        long submission = id(submissionId, "submissionId");
        long actor = access(taskId);
        Map<String, Object> record = mapper.selectSubmissionOwner(task, submission);
        if (record == null) throw PlanDraftException.notFound("找不到该任务的成果提交记录。");
        if (number(record.get("submittedBy")) != actor) throw PlanDraftException.conflict("只有成果提交人可以上传本次提交的附件。");
        return upload(taskId, actor, submission, "TASK_SUBMISSION", files);
    }

    public List<Map<String, Object>> uploadSiteMedia(String taskId, String siteId, MultipartFile[] files) {
        long task = taskId(taskId);
        long site = id(siteId, "siteId");
        long actor = access(taskId);
        Map<String, Object> target = mapper.selectSiteMediaOwner(task, site);
        if (target == null) throw PlanDraftException.notFound("找不到当前任务的计划点。");
        if (number(target.get("startedBy")) != actor) {
            throw PlanDraftException.conflict("只有当前现场执行人员可以上传该样点的材料。");
        }
        return upload(taskId, actor, site, "FIELD_EXECUTION_SITE", files);
    }

    public StoredMedia openTaskMedia(String taskId, String fileId) {
        long task = taskId(taskId);
        long file = id(fileId, "fileId");
        access(taskId);
        if (mapper.countTaskMedia(task, file) == 0) throw PlanDraftException.notFound("该媒体文件不属于当前任务。");
        return storage.openContentForAuthorizedTaskMedia(file);
    }

    private List<Map<String, Object>> upload(String taskId, long actor, long targetId,
                                             String targetType, MultipartFile[] files) {
        if (files == null || files.length == 0 || files.length > 20) throw PlanDraftException.badRequest("请选择1至20个照片或音频文件。");
        CurrentUser user = userProvider.currentUser();
        if (user.userId() != actor) throw PlanDraftException.conflict("当前会话身份不一致，请重新登录。");
        List<Map<String, Object>> result = new ArrayList<>();
        for (MultipartFile file : files) {
            FileInfoVO info = storage.upload(file, user);
            String usage = info.mediaType().equals("AUDIO") ? "ORIGINAL_AUDIO" : "ORIGINAL_IMAGE";
            relations.link(Long.parseLong(info.fileId()), targetType, targetId, usage, user);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("fileId", info.fileId());
            item.put("originalName", info.originalName());
            item.put("mimeType", info.mimeType());
            item.put("mediaType", info.mediaType());
            item.put("sizeBytes", info.sizeBytes());
            item.put("createdAt", info.createdAt());
            item.put("targetType", targetType);
            item.put("targetId", String.valueOf(targetId));
            item.put("usageCode", usage);
            item.put("contentUrl", contentUrl(taskId, info.fileId()));
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> addContentUrls(List<Map<String, Object>> rows, String taskId) {
        for (Map<String, Object> row : rows) row.put("contentUrl", contentUrl(taskId, String.valueOf(row.get("fileId"))));
        return rows;
    }

    private String contentUrl(String taskId, String fileId) {
        return "/api/execution/tasks/" + taskId + "/media/" + fileId + "/content";
    }

    private long access(String taskId) {
        CurrentActorPort actorPort = actorProvider.getIfAvailable();
        TaskExecutionPort taskPort = taskProvider.getIfAvailable();
        if (actorPort == null || taskPort == null) throw PlanDraftException.executionIntegrationRequired();
        long actor = actorPort.currentUserId();
        if (actor <= 0) throw PlanDraftException.conflict("请先登录。");
        var context = taskPort.requireCanReadExecution(taskId, actor);
        if (context == null || !taskId.equals(context.taskId())) throw PlanDraftException.notFound("找不到该任务。");
        return actor;
    }

    private long taskId(String value) { return id(value, "taskId"); }

    private long id(String value, String name) {
        try {
            long parsed = Long.parseLong(value);
            if (parsed < 1) throw new NumberFormatException();
            return parsed;
        } catch (Exception exception) {
            throw PlanDraftException.badRequest(name + " 必须是正整数。");
        }
    }

    private long number(Object value) {
        if (value instanceof Number number) return number.longValue();
        return Long.parseLong(String.valueOf(value));
    }
}
