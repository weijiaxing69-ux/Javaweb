package cn.edu.bjfu.senzhi.modules.execution.service;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.execution.mapper.ReopenPlanMapper;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.PlanDraftPort;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.context.annotation.*;
@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class ReopenPlanConfiguration {
    @Bean @ConditionalOnMissingBean(PlanDraftPort.class)
    @ConditionalOnProperty(name="senzhi.execution.reopen-adapter.enabled",havingValue="true",matchIfMissing=true)
    public PlanDraftPort reopenPlanPort(ReopenPlanMapper plans,SessionIdentity identity){return new ReopenPlanAdapter(plans,identity);}
}
