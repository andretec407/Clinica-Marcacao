package br.com.nassautickets.clinic;

import br.com.nassautickets.common.ApiException;
import br.com.nassautickets.security.Auth;
import br.com.nassautickets.security.AuthUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Solicitações de exames do paciente, detalhes, pedido médico e notificações. */
@RestController
@RequestMapping("/api")
public class AppointmentController {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final ClinicService clinic;
    private final DocumentStorage storage;

    public AppointmentController(ClinicService clinic, DocumentStorage storage) {
        this.clinic = clinic;
        this.storage = storage;
    }

    /** Multipart: campos de texto (exams em JSON, desiredDate, desiredTime, notes...) + arquivo "medicalOrder". */
    @Auth(roles = "PACIENTE")
    @PostMapping("/appointments")
    public ResponseEntity<Map<String, Object>> create(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user,
            @RequestParam Map<String, String> form,
            @RequestParam(name = "medicalOrder", required = false) MultipartFile medicalOrder) {
        List<String> exams = parseExams(form.get("exams"));
        String documentPath = storage.save(medicalOrder);
        try {
            Map<String, Object> appointment = clinic.createRequest(user.id(), form, exams, documentPath);
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("message", "Solicitação criada com sucesso.");
            response.put("appointment", appointment);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (RuntimeException e) {
            storage.delete(documentPath);
            throw e;
        }
    }

    @Auth(roles = "PACIENTE")
    @GetMapping("/appointments/mine")
    public Map<String, Object> mine(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user) {
        return Map.of("appointments", clinic.listMine(user.id()));
    }

    @Auth(roles = { "PACIENTE", "ATENDENTE" })
    @GetMapping("/appointments/{id}")
    public Map<String, Object> details(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return Map.of("appointment", clinic.detailsFor(id, user.id(), user.role()));
    }

    @Auth(roles = { "PACIENTE", "ATENDENTE" })
    @GetMapping("/appointments/{id}/document")
    public ResponseEntity<byte[]> document(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user,
            @PathVariable String id) throws IOException {
        String name = clinic.documentPath(id, user.id(), user.role());
        Path file = storage.resolve(name);
        if (!Files.exists(file)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Nenhum documento foi anexado.");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(DocumentStorage.contentType(name)))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"pedido-medico-" + name + "\"")
                .body(Files.readAllBytes(file));
    }

    @Auth(roles = "PACIENTE")
    @GetMapping("/patient/notifications")
    public Map<String, Object> notifications(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user) {
        return Map.of("notifications", clinic.notifications(user.id()));
    }

    @Auth(roles = "PACIENTE")
    @PatchMapping("/patient/notifications/{id}/read")
    public Map<String, Object> markRead(@RequestAttribute(AuthUser.ATTRIBUTE) AuthUser user, @PathVariable String id) {
        return clinic.markNotificationRead(id, user.id());
    }

    private static List<String> parseExams(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ArrayList<>();
        }
        try {
            List<String> parsed = JSON.readValue(raw, new TypeReference<List<String>>() { });
            List<String> exams = new ArrayList<>();
            for (String exam : parsed) {
                if (exam != null && !exam.isBlank()) {
                    exams.add(exam.trim());
                }
            }
            return exams;
        } catch (JsonProcessingException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A lista de exames é inválida.");
        }
    }
}
