package cn.edu.bjfu.senzhi.modules.knowledge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ChatMessageRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatMessage;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatSession;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.KnowledgeEntity;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.view.AskView;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** ChatService 单元测试：长句匹配、无匹配提示和提问节流。 */
class ChatServiceTest {
    private KnowledgeMapper db;
    private ChatService service;
    private final SessionIdentity.Principal actor =
        new SessionIdentity.Principal(1L, "测试用户", List.of("REGISTERED_USER"));
    private final Map<Long, ChatMessage> storedMessages = new HashMap<>();
    private final AtomicLong messageIds = new AtomicLong(10);

    @BeforeEach
    void setUp() {
        db = mock(KnowledgeMapper.class);
        KnowledgeAudit audit = mock(KnowledgeAudit.class);
        service = new ChatService(db, audit);

        ChatSession session = new ChatSession();
        session.setId(1L);
        session.setUserId(1L);
        session.setTitle("测试会话");
        when(db.findChatSessionById(1L)).thenReturn(session);
        when(db.countChatMessages(1L)).thenReturn(0L);

        doAnswer(invocation -> {
            ChatMessage message = invocation.getArgument(0);
            message.setId(messageIds.getAndIncrement());
            storedMessages.put(message.getId(), message);
            return 1;
        }).when(db).insertChatMessage(any());
        when(db.findChatMessageById(anyLong()))
            .thenAnswer(invocation -> storedMessages.get(invocation.getArgument(0)));
    }

    @Test
    void longQuestionMatchesEntityNameContainedInQuestion() {
        KnowledgeEntity panda = entity(100L, "大熊猫");
        when(db.matchEntities("大熊猫吃什么")).thenReturn(List.of(panda));
        when(db.countEntityVisible(100L, 1L, false)).thenReturn(1L);
        when(db.findEntityById(100L)).thenReturn(panda);

        AskView result = service.ask(actor, 1L, new ChatMessageRequest("大熊猫吃什么"));

        verify(db).matchEntities("大熊猫吃什么");
        assertEquals(1, result.references().size());
        assertEquals("大熊猫", result.references().get(0).entityName());
        assertFalse(result.expertQuestionSuggested());
    }

    @Test
    void unmatchedQuestionSuggestsExpertHelp() {
        when(db.matchEntities("外星生物是什么")).thenReturn(List.of());

        AskView result = service.ask(actor, 1L, new ChatMessageRequest("外星生物是什么"));

        assertTrue(result.expertQuestionSuggested());
        assertTrue(result.references().isEmpty());
        assertNotNull(result.assistantMessage());
        assertTrue(result.assistantMessage().content().contains("专家求助"));
    }

    @Test
    void twoQuestionsWithinThrottleWindowAreRejected() {
        when(db.matchEntities(any())).thenReturn(List.of());
        service.ask(actor, 1L, new ChatMessageRequest("大熊猫"));

        ApiException error = assertThrows(ApiException.class,
            () -> service.ask(actor, 1L, new ChatMessageRequest("大熊猫吃什么")));
        assertEquals(429, error.status);
    }

    private static KnowledgeEntity entity(long id, String name) {
        KnowledgeEntity entity = new KnowledgeEntity();
        entity.setId(id);
        entity.setName(name);
        entity.setEntityType("SPECIES");
        return entity;
    }
}
