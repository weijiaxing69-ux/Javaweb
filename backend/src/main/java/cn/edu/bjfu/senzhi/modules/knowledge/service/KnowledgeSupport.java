package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.Species;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 知识模块的强类型工具。
 *
 * <p>只保留实体/视图需要的转换：主键字符串化、时间格式化、参数校验、
 * 本地物种图片定位、审计 JSON 序列化。原先 Map 行转换方法已经删除。</p>
 */
@Component
public class KnowledgeSupport {
    private static final String SPECIES_IMAGE_DIR="static/species-images/";
    private static final String SPECIES_IMAGE_PATH="/api/knowledge/species/%d/image";
    private final ObjectMapper json;

    public KnowledgeSupport(ObjectMapper json) { this.json=json; }

    /** Long 主键转字符串，避免前端 BigInt 精度问题；null 保持 null。 */
    public static String idText(Long value) {
        return value==null?null:String.valueOf(value);
    }

    /** 数据库时间转带 +08:00 的 ISO8601，前端可以直接 new Date()。 */
    public static String timeText(LocalDateTime value) {
        return value==null?null:value.atOffset(ZoneOffset.ofHours(8)).toString();
    }

    /** 去首尾空白；空字符串统一转 null，避免把空白写进数据库。 */
    public static String normalize(String value) {
        if(value==null) return null;
        String text=value.trim();
        return text.isEmpty()?null:text;
    }

    /** 校验必填字符串并返回去空白后的值。 */
    public static String required(String value,String label) {
        String text=normalize(value);
        if(text==null) throw ApiException.bad("缺少必填字段："+label);
        return text;
    }

    /** 校验字符串长度，避免超长文本进入数据库。 */
    public static String limited(String value,String label,int maxLength) {
        String text=normalize(value);
        if(text!=null&&text.length()>maxLength) throw ApiException.bad(label+"不能超过"+maxLength+"字");
        return text;
    }

    /** 枚举白名单校验，非法值直接返回 400。 */
    public static String oneOf(String value,Set<String> allowed,String message) {
        if(value==null||!allowed.contains(value)) throw ApiException.bad(message);
        return value;
    }

    /** 解析分页参数，pageSize 最多 100。 */
    public static PageWindow page(int page,int pageSize) {
        if(page<1||page>1_000_000||pageSize<1||pageSize>100) throw ApiException.bad("分页参数超出范围");
        return new PageWindow(page,pageSize);
    }

    /** 总数变化后修正页码，避免删除最后一页后返回空列表。 */
    public static int validPage(long total,PageWindow window) {
        int last=(int)Math.max(1,(total+window.pageSize()-1)/window.pageSize());
        return Math.min(window.page(),last);
    }

    /** 学名 -> 本地图片文件名，例如 Ailuropoda melanoleuca -> ailuropoda-melanoleuca。 */
    public static String slug(String value) {
        String slug=String.valueOf(value==null?"":value).toLowerCase(java.util.Locale.ROOT)
            .replaceAll("[^a-z0-9]+","-").replaceAll("(^-+|-+$)","");
        if(slug.isEmpty()) throw ApiException.bad("学名无法生成图片标识");
        return slug;
    }

    /** 查找 classpath 中的物种图片；不存在时返回 null。 */
    public ClassPathResource speciesImageResource(String scientificName) {
        try {
            if(scientificName==null||scientificName.isBlank()) return null;
            ClassPathResource image=new ClassPathResource(SPECIES_IMAGE_DIR+slug(scientificName)+".jpg");
            return image.exists()?image:null;
        } catch(RuntimeException ex) {
            return null;
        }
    }

    /** 有本地图片时返回前端可访问的 URL。 */
    public String speciesImageUrl(Species species) {
        return species==null?null:speciesImageUrl(species.getId(),species.getScientificName());
    }

    /** 收藏列表只有物种摘要字段，也按同样规则拼图片地址。 */
    public String speciesImageUrl(Long speciesId,String scientificName) {
        if(speciesId==null||speciesImageResource(scientificName)==null) return null;
        return String.format(SPECIES_IMAGE_PATH,speciesId);
    }

    /** 把实体序列化成审计快照 JSON。 */
    public String encode(Object value) {
        try { return value==null?null:json.writeValueAsString(value); }
        catch(Exception ex) { throw ApiException.bad("JSON格式错误"); }
    }

    /** 分页窗口：页码和每页条数。 */
    public record PageWindow(int page,int pageSize) {}
}
