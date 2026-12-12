package cn.edu.bjfu.senzhi.modules.recognition.service;

import cn.edu.bjfu.senzhi.integration.image.BaiduImageRecognitionClient;
import cn.edu.bjfu.senzhi.integration.audio.BirdNetClient;
import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRecord;
import cn.edu.bjfu.senzhi.modules.recognition.entity.IdentifyResult;
import cn.edu.bjfu.senzhi.modules.recognition.entity.IdentifyTask;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRecordMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.IdentifyResultMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.IdentifyTaskMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RecognitionService {
    private static final long MAX_IMAGE_BYTES = 4L * 1024 * 1024;
    private static final int HISTORY_LIMIT = 50;

    private final FileRecordMapper fileRecordMapper;
    private final IdentifyTaskMapper taskMapper;
    private final IdentifyResultMapper resultMapper;
    private final RecognitionFileStorage fileStorage;
    private final BaiduImageRecognitionClient recognitionClient;
    private final ObjectMapper objectMapper;
    private final BirdNetClient audioClient;

    public RecognitionService(
            FileRecordMapper fileRecordMapper,
            IdentifyTaskMapper taskMapper,
            IdentifyResultMapper resultMapper,
            RecognitionFileStorage fileStorage,
            BaiduImageRecognitionClient recognitionClient,
            ObjectMapper objectMapper, BirdNetClient audioClient) {
        this.fileRecordMapper = fileRecordMapper;
        this.taskMapper = taskMapper;
        this.resultMapper = resultMapper;
        this.fileStorage = fileStorage;
        this.recognitionClient = recognitionClient;
        this.objectMapper = objectMapper;
        this.audioClient = audioClient;
    }

    /** 保存原图和任务，调用真实 API，再持久化供应商结果。 */
    @Transactional
    public Map<String, Object> recognizeImage(Long userId, MultipartFile image, String requestedScene) {
        if ("audio".equalsIgnoreCase(requestedScene)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "声音请使用音频上传接口");
        }
        return recognize(userId, image, requestedScene);
    }

    @Transactional
    public Map<String, Object> recognizeAudio(Long userId, MultipartFile audio) {
        return recognize(userId, audio, "audio");
    }

    private Map<String, Object> recognize(Long userId, MultipartFile image, String requestedScene) {
        String scene = requestedScene == null ? "" : requestedScene.toLowerCase(Locale.ROOT);
        boolean audio = scene.equals("audio");
        if (!scene.equals("animal") && !scene.equals("plant") && !scene.equals("count")
                && !scene.equals("individual") && !audio) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "当前支持动物识别（animal）、植物识别（plant）、个体比对（individual）和多主体计数（count）");
        }
        if (image == null || image.isEmpty() || image.getSize() > (audio ? 10L * 1024 * 1024 : MAX_IMAGE_BYTES)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, audio ? "请选择不超过 10 MB 的音频" : "请选择不超过 4 MB 的图片");
        }

        byte[] bytes;
        try {
            bytes = image.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无法读取上传图片");
        }
        String mimeType = audio ? detectAudioType(bytes) : detectImageType(bytes);
        String extension = audio ? switch (mimeType) {
            case "audio/wav" -> ".wav";
            case "audio/flac" -> ".flac";
            default -> ".mp3";
        } : RecognitionFileStorage.extensionFor(mimeType);
        String storageKey = fileStorage.save(bytes, extension);

        FileRecord fileRecord = new FileRecord();
        fileRecord.setUploadedBy(userId);
        fileRecord.setOriginalName(safeFileName(image.getOriginalFilename()));
        fileRecord.setStorageKey(storageKey);
        fileRecord.setMimeType(mimeType);
        fileRecord.setSizeBytes((long) bytes.length);
        fileRecord.setSha256(sha256Hex(bytes));

        IdentifyTask task = new IdentifyTask();
        task.setSubmittedBy(userId);
        // 个体比对复用动物识别的候选物种，再由本地哈希生成个体编号（模拟个体库匹配）。
        String providerScene = switch (scene) {
            case "count" -> "multi_object_detect";
            case "individual" -> "animal";
            default -> scene;
        };
        task.setTaskType(switch (scene) {
            case "count" -> "COUNT";
            case "individual" -> "INDIVIDUAL";
            default -> scene.toUpperCase(Locale.ROOT);
        });
        task.setMode("API");
        task.setStatus("PROCESSING");
        task.setProviderCode(audio ? "BIRDNET_2_4" : "BAIDU_COMBINATION");
        task.setCreatedAt(LocalDateTime.now());

        try {
            fileRecordMapper.insert(fileRecord);
            task.setFileId(fileRecord.getId());
            taskMapper.insert(task);
        } catch (RuntimeException databaseFailure) {
            fileStorage.delete(storageKey);
            throw databaseFailure;
        }

        JsonNode providerResult;
        try {
            providerResult = audio ? audioClient.recognize(bytes) : recognitionClient.recognize(bytes, providerScene);
        } catch (ResponseStatusException providerFailure) {
            String reason = providerFailure.getReason() == null
                    ? "图像识别服务暂时不可用"
                    : providerFailure.getReason();
            taskMapper.finish(task.getId(), "FAILED", reason);
            task.setStatus("FAILED");
            task.setFailureReason(reason);
            return taskView(task, List.of(), null, fileRecord.getOriginalName());
        }

        List<IdentifyResult> results = normalizeResults(task.getId(), providerScene, providerResult);
        if (scene.equals("individual") && !results.isEmpty()) {
            // 模拟个体库：用图片摘要生成稳定编号，便于同图重复识别得到同一结果，并明确标注为模拟。
            String code = "IND-" + sha256Hex(bytes).substring(0, 8).toUpperCase(Locale.ROOT);
            results.get(0).setIndividualCode(code);
        }
        for (IdentifyResult result : results) {
            resultMapper.insert(result);
        }
        taskMapper.finish(task.getId(), "SUCCEEDED", null);
        task.setStatus("SUCCEEDED");
        return taskView(task, results, providerResult, fileRecord.getOriginalName());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findMyRecentTasks(Long userId) {
        return taskMapper.findRecentByUser(userId, HISTORY_LIMIT).stream()
                .map(task -> taskView(task, resultMapper.findByTaskId(task.getId()), null, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findMyTask(Long userId, Long taskId) {
        IdentifyTask task = taskMapper.findOwned(taskId, userId);
        if (task == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "识别任务不存在");
        }
        return taskView(task, resultMapper.findByTaskId(task.getId()), null, null);
    }

    private Map<String, Object> taskView(
            IdentifyTask task,
            List<IdentifyResult> results,
            JsonNode providerResult,
            String fileName) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("taskId", task.getId());
        view.put("fileId", task.getFileId());
        view.put("fileName", fileName == null ? task.getOriginalName() : fileName);
        view.put("taskType", task.getTaskType());
        view.put("mode", task.getMode());
        view.put("status", task.getStatus());
        view.put("provider", task.getProviderCode());
        view.put("failureReason", task.getFailureReason());
        view.put("createdAt", task.getCreatedAt());
        view.put("results", results.stream().map(result -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rankNo", result.getRankNo());
            item.put("candidateName", result.getCandidateName());
            item.put("score", result.getScore());
            item.put("targetCount", result.getTargetCount());
            item.put("individualCode", result.getIndividualCode());
            item.put("annotation", parseJson(result.getAnnotation()));
            return item;
        }).toList());
        JsonNode raw = providerResult;
        if (raw == null && !results.isEmpty()) {
            raw = parseJson(results.get(0).getRawResult());
        }
        view.put("result", raw);
        return view;
    }

    private List<IdentifyResult> normalizeResults(Long taskId, String scene, JsonNode raw) {
        List<JsonNode> candidates = new ArrayList<>();
        JsonNode sceneResult = raw.path("result").path(scene);
        collectCandidates(sceneResult.isMissingNode() ? raw.path("result") : sceneResult, candidates, 0);

        // 无候选时保留原始响应，而不捏造物种名称或分数。
        if (candidates.isEmpty()) candidates.add(raw);
        List<IdentifyResult> results = new ArrayList<>();
        int rank = 1;
        String rawJson = raw.toString();
        for (JsonNode candidate : candidates) {
            IdentifyResult result = new IdentifyResult();
            result.setTaskId(taskId);
            int currentRank = rank++;
            result.setRankNo(currentRank);
            result.setCandidateName(candidateName(candidate));
            result.setScore(score(candidate));
            result.setTargetCount(integer(candidate, "target_count", "count", "num"));
            if (scene.equals("multi_object_detect") && currentRank == 1
                    && result.getTargetCount() == null && candidates.size() > 1) {
                // 多主体检测通常为每个检测框返回一个条目；无总数时使用条目数作为检测数。
                result.setTargetCount(candidates.size());
            }
            JsonNode annotation = firstPresent(candidate, "location", "box", "annotation");
            result.setAnnotation(annotation == null ? null : annotation.toString());
            // 原始 JSON 只存一次，避免每个候选都重复占用数据库空间。
            result.setRawResult(currentRank == 1 ? rawJson : null);
            results.add(result);
        }
        return results;
    }

    private void collectCandidates(JsonNode node, List<JsonNode> output, int depth) {
        if (node == null || node.isNull() || depth > 12) return;
        if (node.isArray()) {
            for (JsonNode child : node) collectCandidates(child, output, depth + 1);
            return;
        }
        if (!node.isObject()) return;
        if (candidateName(node) != null) {
            output.add(node);
            return;
        }
        node.elements().forEachRemaining(child -> collectCandidates(child, output, depth + 1));
    }

    private String candidateName(JsonNode node) {
        JsonNode name = firstPresent(node, "name", "keyword", "candidate_name", "label", "species", "class_name");
        if (name == null || name.isContainerNode()) return null;
        String value = name.asText().trim();
        if (value.isEmpty()) return null;
        return value.length() > 180 ? value.substring(0, 180) : value;
    }

    private BigDecimal score(JsonNode node) {
        JsonNode value = firstPresent(node, "score", "confidence", "probability");
        if (value == null) return null;
        try {
            BigDecimal score = new BigDecimal(value.asText());
            return score.compareTo(BigDecimal.ZERO) >= 0 && score.compareTo(BigDecimal.ONE) <= 0
                    ? score
                    : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer integer(JsonNode node, String... fields) {
        JsonNode value = firstPresent(node, fields);
        return value != null && value.canConvertToInt() ? value.asInt() : null;
    }

    private JsonNode firstPresent(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode value = node.path(field);
            if (!value.isMissingNode() && !value.isNull()) return value;
        }
        return null;
    }

    private JsonNode parseJson(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return objectMapper.readTree(value);
        } catch (JsonProcessingException ignored) {
            return null;
        }
    }

    private String detectImageType(byte[] bytes) {
        if (bytes.length >= 3
                && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff) return "image/jpeg";
        if (bytes.length >= 8
                && bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && bytes[4] == 0x0d && bytes[5] == 0x0a && bytes[6] == 0x1a && bytes[7] == 0x0a) {
            return "image/png";
        }
        if (bytes.length >= 2 && bytes[0] == 'B' && bytes[1] == 'M') return "image/bmp";
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "图片内容必须是 JPEG、PNG 或 BMP 格式");
    }

    private String detectAudioType(byte[] bytes) {
        if (bytes.length >= 12 && new String(bytes, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                && new String(bytes, 8, 4, StandardCharsets.US_ASCII).equals("WAVE")) return "audio/wav";
        if (bytes.length >= 4 && new String(bytes, 0, 4, StandardCharsets.US_ASCII).equals("fLaC")) return "audio/flac";
        if (bytes.length >= 3 && ((bytes[0] == 'I' && bytes[1] == 'D' && bytes[2] == '3')
                || ((bytes[0] & 255) == 255 && (bytes[1] & 224) == 224))) return "audio/mpeg";
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "音频内容必须为 WAV、FLAC 或 MP3");
    }

    private String safeFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) return "uploaded-image";
        String name = originalFilename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    private String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("当前 Java 环境不支持 SHA-256", impossible);
        }
    }
}
