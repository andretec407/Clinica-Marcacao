package br.com.nassautickets.clinic;

import br.com.nassautickets.security.Auth;
import br.com.nassautickets.security.AuthUser;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Terminal da equipe: fila clínica, solicitações e mudanças de estado. Só o perfil ATENDENTE acessa. */
@RestController
@RequestMapping("/api/staff")
public class StaffController {
    private final ClinicService clinic;

    public StaffController(ClinicService clinic) {
        this.clinic = clinic;
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return clinic.dashboard();
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping("/queue")
    public Map<String, Object> queue() {
        return Map.of("patients", clinic.waitingQueue());
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping("/requests")
    public Map<String, Object> requests() {
        return Map.of("appointments", clinic.pendingRequests());
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping("/search")
    public Map<String, Object> search(@RequestParam(name = "q", defaultValue = "") String query) {
        return Map.of("appointments", clinic.search(query));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/queue/call-next")
    public Map<String, Object> callNext(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user) {
        return Map.of("appointment", clinic.callNext(user.id()));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/approve")
    public Map<String, Object> approve(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("appointment", clinic.approve(id, user.id()));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/confirm")
    public Map<String, Object> confirm(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> body) {
        return Map.of("appointment", clinic.confirm(id, user.id(), text(body, "desiredDate"), text(body, "desiredTime")));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/arrive")
    public Map<String, Object> arrive(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("appointment", clinic.arrive(id, user.id()));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/start")
    public Map<String, Object> start(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("appointment", clinic.startConsultation(id, user.id()));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/collection/start")
    public Map<String, Object> startCollection(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user,
            @PathVariable String id) {
        return Map.of("appointment", clinic.startCollection(id, user.id()));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/collection/finish")
    public Map<String, Object> finishCollection(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user,
            @PathVariable String id) {
        return Map.of("appointment", clinic.finishCollection(id, user.id()));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/finish")
    public Map<String, Object> finish(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> body) {
        String note = text(body, "note") != null ? text(body, "note") : text(body, "staffNote");
        return Map.of("appointment", clinic.finish(id, user.id(), note));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/exit")
    public Map<String, Object> exit(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("appointment", clinic.registerExit(id, user.id()));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/no-show")
    public Map<String, Object> noShow(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("appointment", clinic.markNoShow(id, user.id()));
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping("/appointments/{id}/cancel")
    public Map<String, Object> cancel(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> body) {
        return Map.of("appointment", clinic.cancel(id, user.id(), text(body, "note")));
    }

    private static String text(Map<String, Object> body, String key) {
        Object value = body == null ? null : body.get(key);
        return value == null ? null : String.valueOf(value);
    }
}
