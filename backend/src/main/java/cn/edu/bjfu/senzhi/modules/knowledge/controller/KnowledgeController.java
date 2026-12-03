package cn.edu.bjfu.senzhi.modules.knowledge.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.service.ChatService;
import cn.edu.bjfu.senzhi.modules.knowledge.service.GraphService;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeService;
import jakarta.servlet.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/knowledge")
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class KnowledgeController {
    private final KnowledgeService knowledge;
    private final GraphService graph;
    private final ChatService chat;
    private final SessionIdentity identity;

    public KnowledgeController(KnowledgeService knowledge,GraphService graph,ChatService chat,SessionIdentity identity) {
        this.knowledge=knowledge;this.graph=graph;this.chat=chat;this.identity=identity;
    }

    @GetMapping("/status")
    public Object status() { return ApiResponse.ok(knowledge.readiness()); }

    @PostMapping("/session")
    public Object login(@RequestBody Map<String,String> body,HttpServletRequest request) {
        return ApiResponse.ok(identity.login(body.get("username"),body.get("password"),request));
    }

    @GetMapping("/session")
    public Object me(HttpServletRequest request) {
        return ApiResponse.ok(identity.info(request.getSession(false)));
    }

    @DeleteMapping("/session")
    public Object logout(HttpServletRequest request) {
        identity.logout(request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/taxa")
    public Object taxa(@RequestParam Map<String,String> query,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.list(identity.current(request.getSession(false)),"taxa",query));
    }

    @GetMapping("/taxa/tree")
    public Object taxonTree(HttpServletRequest request) {
        identity.current(request.getSession(false));
        return ApiResponse.ok(knowledge.taxonTree());
    }

    @GetMapping("/taxa/{taxonId}")
    public Object taxon(@PathVariable long taxonId,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.detail(identity.current(request.getSession(false)),"taxa",taxonId));
    }

    @PostMapping("/taxa")
    public Object createTaxon(@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.save(identity.current(request.getSession(false)),"taxa",null,body));
    }

    @PatchMapping("/taxa/{taxonId}")
    public Object updateTaxon(@PathVariable long taxonId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.save(identity.current(request.getSession(false)),"taxa",taxonId,body));
    }

    @DeleteMapping("/taxa/{taxonId}")
    public Object deleteTaxon(@PathVariable long taxonId,HttpServletRequest request) {
        identity.csrf(request);
        knowledge.delete(identity.current(request.getSession(false)),"taxa",taxonId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/species")
    public Object species(@RequestParam Map<String,String> query,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.list(identity.current(request.getSession(false)),"species",query));
    }

    @GetMapping("/species/options")
    public Object speciesOptions(HttpServletRequest request) {
        identity.current(request.getSession(false));
        return ApiResponse.ok(knowledge.speciesOptions());
    }

    @GetMapping("/species/{speciesId}")
    public Object speciesDetail(@PathVariable long speciesId,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.detail(identity.current(request.getSession(false)),"species",speciesId));
    }

    @GetMapping("/species/{speciesId}/image")
    public ResponseEntity<Resource> speciesImage(@PathVariable long speciesId,HttpServletRequest request) {
        Resource image=knowledge.speciesImage(identity.current(request.getSession(false)),speciesId);
        return ResponseEntity.ok()
            .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
            .contentType(MediaType.IMAGE_JPEG)
            .body(image);
    }

    @PostMapping("/species")
    public Object createSpecies(@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.save(identity.current(request.getSession(false)),"species",null,body));
    }

    @PatchMapping("/species/{speciesId}")
    public Object updateSpecies(@PathVariable long speciesId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.save(identity.current(request.getSession(false)),"species",speciesId,body));
    }

    @DeleteMapping("/species/{speciesId}")
    public Object deleteSpecies(@PathVariable long speciesId,HttpServletRequest request) {
        identity.csrf(request);
        knowledge.delete(identity.current(request.getSession(false)),"species",speciesId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/articles")
    public Object articles(@RequestParam Map<String,String> query,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.list(identity.current(request.getSession(false)),"articles",query));
    }

    @GetMapping("/articles/{articleId}")
    public Object article(@PathVariable long articleId,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.detail(identity.current(request.getSession(false)),"articles",articleId));
    }

    @PostMapping("/articles")
    public Object createArticle(@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.save(identity.current(request.getSession(false)),"articles",null,body));
    }

    @PatchMapping("/articles/{articleId}")
    public Object updateArticle(@PathVariable long articleId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.save(identity.current(request.getSession(false)),"articles",articleId,body));
    }

    @PostMapping("/articles/{articleId}/submit")
    public Object submitArticle(@PathVariable long articleId,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.submitArticle(identity.current(request.getSession(false)),articleId));
    }

    @DeleteMapping("/articles/{articleId}")
    public Object deleteArticle(@PathVariable long articleId,HttpServletRequest request) {
        identity.csrf(request);
        knowledge.delete(identity.current(request.getSession(false)),"articles",articleId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/favorites")
    public Object favorites(@RequestParam Map<String,String> query,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.favorites(identity.current(request.getSession(false)),query));
    }

    @PutMapping("/favorites/{speciesId}")
    public Object favoriteOn(@PathVariable long speciesId,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.favoriteOn(identity.current(request.getSession(false)),speciesId));
    }

    @DeleteMapping("/favorites/{speciesId}")
    public Object favoriteOff(@PathVariable long speciesId,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.favoriteOff(identity.current(request.getSession(false)),speciesId));
    }

    @GetMapping("/relations")
    public Object relations(@RequestParam Map<String,String> query,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.list(identity.current(request.getSession(false)),"relations",query));
    }

    @PostMapping("/relations")
    public Object createRelation(@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.save(identity.current(request.getSession(false)),"relations",null,body));
    }

    @PatchMapping("/relations/{relationId}")
    public Object updateRelation(@PathVariable long relationId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.save(identity.current(request.getSession(false)),"relations",relationId,body));
    }

    @DeleteMapping("/relations/{relationId}")
    public Object deleteRelation(@PathVariable long relationId,HttpServletRequest request) {
        identity.csrf(request);
        knowledge.delete(identity.current(request.getSession(false)),"relations",relationId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/entities")
    public Object entities(@RequestParam(required=false) String type,@RequestParam(required=false) String keyword,
                           @RequestParam Map<String,String> query,HttpServletRequest request) {
        return ApiResponse.ok(graph.listEntities(identity.current(request.getSession(false)),type,keyword,query));
    }

    @PostMapping("/entities")
    public Object createEntity(@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(graph.createEntity(identity.current(request.getSession(false)),body));
    }

    @PatchMapping("/entities/{entityId}")
    public Object updateEntity(@PathVariable long entityId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(graph.updateEntity(identity.current(request.getSession(false)),entityId,body));
    }

    @DeleteMapping("/entities/{entityId}")
    public Object deleteEntity(@PathVariable long entityId,HttpServletRequest request) {
        identity.csrf(request);
        graph.deleteEntity(identity.current(request.getSession(false)),entityId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/species/{speciesId}/graph")
    public Object speciesGraph(@PathVariable long speciesId,HttpServletRequest request) {
        return ApiResponse.ok(graph.graph(identity.current(request.getSession(false)),speciesId));
    }

    @GetMapping("/chat-sessions")
    public Object chatSessions(@RequestParam Map<String,String> query,HttpServletRequest request) {
        return ApiResponse.ok(chat.listSessions(identity.current(request.getSession(false)),query));
    }

    @PostMapping("/chat-sessions")
    public Object createChatSession(@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(chat.createSession(identity.current(request.getSession(false)),body));
    }

    @GetMapping("/chat-sessions/{sessionId}")
    public Object chatSession(@PathVariable long sessionId,HttpServletRequest request) {
        return ApiResponse.ok(chat.getSession(identity.current(request.getSession(false)),sessionId));
    }

    @PatchMapping("/chat-sessions/{sessionId}")
    public Object renameChatSession(@PathVariable long sessionId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(chat.renameSession(identity.current(request.getSession(false)),sessionId,body));
    }

    @DeleteMapping("/chat-sessions/{sessionId}")
    public Object deleteChatSession(@PathVariable long sessionId,HttpServletRequest request) {
        identity.csrf(request);
        chat.deleteSession(identity.current(request.getSession(false)),sessionId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/chat-sessions/{sessionId}/messages")
    public Object messages(@PathVariable long sessionId,HttpServletRequest request) {
        return ApiResponse.ok(chat.messages(identity.current(request.getSession(false)),sessionId));
    }

    @PostMapping("/chat-sessions/{sessionId}/messages")
    public Object ask(@PathVariable long sessionId,@RequestBody Map<String,Object> body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(chat.ask(identity.current(request.getSession(false)),sessionId,body));
    }

    public record Batch(String resource,List<Object> ids) {}

    @PostMapping("/batch-delete")
    public Object batchDelete(@RequestBody Batch body,HttpServletRequest request) {
        identity.csrf(request);
        var actor=identity.current(request.getSession(false));
        if("favorites".equals(body.resource())) {
            int success=0;
            List<Map<String,Object>> failures=new ArrayList<>();
            for(Object value:new LinkedHashSet<>(body.ids()==null?List.of():body.ids())) {
                try {
                    knowledge.favoriteOff(actor,Long.parseLong(String.valueOf(value)));
                    success++;
                } catch(Exception ex) {
                    failures.add(Map.of("id",String.valueOf(value),"code","CONFLICT","message",ex.getMessage()));
                }
            }
            return ApiResponse.ok(Map.of("successCount",success,"failures",failures));
        }
        if("chat-sessions".equals(body.resource())) {
            int success=0;
            List<Map<String,Object>> failures=new ArrayList<>();
            for(Object value:new LinkedHashSet<>(body.ids()==null?List.of():body.ids())) {
                try {
                    chat.deleteSession(actor,Long.parseLong(String.valueOf(value)));
                    success++;
                } catch(Exception ex) {
                    failures.add(Map.of("id",String.valueOf(value),"code","CONFLICT","message",ex.getMessage()));
                }
            }
            return ApiResponse.ok(Map.of("successCount",success,"failures",failures));
        }
        return ApiResponse.ok(knowledge.batchDelete(actor,body.resource(),body.ids()));
    }
}
