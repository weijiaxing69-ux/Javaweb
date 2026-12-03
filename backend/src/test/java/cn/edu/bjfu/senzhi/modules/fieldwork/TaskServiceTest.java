package cn.edu.bjfu.senzhi.modules.fieldwork;

import cn.edu.bjfu.senzhi.modules.fieldwork.mapper.*;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.*;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.FieldworkIdentity.Actor;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class TaskServiceTest {
    @SuppressWarnings("unchecked")
    @Test void reopeningPublishedTaskWithoutPlanProviderDoesNotChangeTask(){
        FieldworkMapper mapper=mock(FieldworkMapper.class);FieldworkService data=mock(FieldworkService.class);ObjectProvider<PlanDraftPort> provider=mock(ObjectProvider.class);
        Map<String,Object> task=new HashMap<>(Map.of("id",1L,"status","COMPLETED","current_plan_id",2L));when(mapper.lockTask(1)).thenReturn(task);
        TaskService service=new TaskService(data,mapper,mock(FieldworkIdentity.class),provider,mock(cn.edu.bjfu.senzhi.common.notification.NotificationService.class));
        assertThrows(FieldworkException.class,()->service.reopen(new Actor(1,"管理者",List.of("SUPER_ADMIN"),List.of(),List.of()),1,"重新调查"));
        verify(mapper,never()).update(anyString(),anyLong(),anyMap());assertEquals("COMPLETED",task.get("status"));
    }
    @Test void sqlRejectsUnregisteredIdentifiers(){
        FieldworkSql sql=new FieldworkSql();assertThrows(IllegalArgumentException.class,()->sql.insert(Map.of("table","sys_user","row",Map.of("status","DISABLED"))));
        assertThrows(IllegalArgumentException.class,()->sql.update(Map.of("table","field_task","row",Map.of("name = 'x'; DROP TABLE sys_user; --","x"))));
    }
}
