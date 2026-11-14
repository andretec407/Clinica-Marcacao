package br.com.nassautickets.queue;

import br.com.nassautickets.common.ApiException;
import br.com.nassautickets.security.Auth;
import br.com.nassautickets.security.AuthUser;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TicketController {
    private final TicketService tickets;

    public TicketController(TicketService tickets) {
        this.tickets = tickets;
    }

    // Públicas: totem e painel.
    @PostMapping("/tickets")
    public ResponseEntity<Map<String, Object>> issue(@RequestBody(required = false) Map<String, Object> body) {
        Object type = body == null ? null : body.get("type");
        Map<String, Object> ticket = tickets.createTicket(type == null ? null : String.valueOf(type));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("ticket", ticket));
    }

    @GetMapping("/queue")
    public Map<String, Object> queue() {
        return tickets.queue();
    }

    // Protegidas: terminal do atendente.
    @Auth(roles = "ATENDENTE")
    @PostMapping("/calls/next")
    public Map<String, Object> callNext(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user,
            @RequestBody(required = false) Map<String, Object> body) {
        return Map.of("ticket", tickets.callNext(user.id(), counterFrom(body)));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/calls/{id}/repeat")
    public Map<String, Object> repeat(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("ticket", tickets.repeatCall(user.id(), id));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/tickets/{id}/start")
    public Map<String, Object> start(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("ticket", tickets.startTicket(user.id(), id));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/tickets/{id}/finish")
    public Map<String, Object> finish(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("ticket", tickets.finishTicket(user.id(), id));
    }

    private static int counterFrom(Map<String, Object> body) {
        try {
            return Integer.parseInt(String.valueOf(body == null ? null : body.get("counter")));
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.CONFLICT, "Guichê inválido.");
        }
    }
}
