package cn.edu.bjfu.senzhi.common.security;
import java.util.*;
import org.apache.ibatis.annotations.*;
@Mapper
public interface AccountMapper {
    Map<String,Object> user(long id);
    Map<String,Object> userByName(String username);
    List<String> roles(long id);
}
