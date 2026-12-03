package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeSql;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class KnowledgeSupport {
    private final ObjectMapper json;
    public KnowledgeSupport(ObjectMapper json) { this.json=json; }

    public static long id(Object value) {
        try {
            long number=Long.parseLong(String.valueOf(value));
            if(number<1) throw new NumberFormatException();
            return number;
        } catch(Exception ex) {
            throw ApiException.bad("业务编号必须为正整数");
        }
    }

    public static int integer(String value,int min,int max) {
        try {
            int number=Integer.parseInt(value);
            if(number<min||number>max) throw new NumberFormatException();
            return number;
        } catch(Exception ex) {
            throw ApiException.bad("分页参数超出范围");
        }
    }

    public static String snake(String value) {
        return value.replaceAll("([a-z0-9])([A-Z])","$1_$2").toLowerCase(Locale.ROOT);
    }

    public static String slug(String value) {
        String slug=String.valueOf(value==null?"":value).toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+","-").replaceAll("(^-+|-+$)","");
        if(slug.isEmpty()) throw ApiException.bad("学名无法生成图片标识");
        return slug;
    }

    public static String camel(String value) {
        StringBuilder result=new StringBuilder();
        boolean upper=false;
        for(char c:value.toCharArray()) {
            if(c=='_') upper=true;
            else { result.append(upper?Character.toUpperCase(c):c); upper=false; }
        }
        return result.toString();
    }

    public static boolean soft(String table) {
        return KnowledgeSql.COLUMNS.containsKey(table) && KnowledgeSql.COLUMNS.get(table).contains("deleted_at");
    }

    public Map<String,Object> output(Map<String,Object> row) {
        Map<String,Object> result=new LinkedHashMap<>();
        row.forEach((key,value)->result.put(camel(key),plain(value,key)));
        return result;
    }

    public List<Map<String,Object>> output(List<Map<String,Object>> rows) {
        return rows.stream().map(this::output).toList();
    }

    Object plain(Object value,String key) {
        if(value==null) return null;
        if(key.equals("id")||key.endsWith("_id")) return String.valueOf(value);
        if(value instanceof Timestamp t) return t.toLocalDateTime().atOffset(ZoneOffset.ofHours(8)).toString();
        if(value instanceof LocalDateTime t) return t.atOffset(ZoneOffset.ofHours(8)).toString();
        if(value instanceof java.sql.Date d) return d.toLocalDate().toString();
        if(value instanceof byte[] bytes) return Base64.getEncoder().encodeToString(bytes);
        return value;
    }

    public String encode(Object value) {
        try { return value instanceof String s?s:json.writeValueAsString(value); }
        catch(Exception ex) { throw ApiException.bad("JSON格式错误"); }
    }

    public Object decode(String value) {
        try { return json.readValue(value,Object.class); }
        catch(Exception ex) { throw ApiException.bad("JSON格式错误"); }
    }

    public static LocalDateTime time(Object value) {
        if(value instanceof Timestamp t) return t.toLocalDateTime();
        if(value instanceof LocalDateTime t) return t;
        try {
            return OffsetDateTime.parse(value.toString()).atZoneSameInstant(ZoneId.of("Asia/Shanghai")).toLocalDateTime();
        } catch(Exception ex) {
            throw ApiException.bad("时间须为带时区的ISO8601格式");
        }
    }
}
