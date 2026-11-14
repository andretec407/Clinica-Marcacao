package br.com.nassautickets.clinic;

import br.com.nassautickets.common.ApiException;
import br.com.nassautickets.common.Cpf;
import br.com.nassautickets.common.Rows;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fluxo clínico: solicitação do paciente e atendimento pela equipe.
 * Estados: SOLICITADO, AGUARDANDO_CONFIRMACAO, AGENDADO, NA_ESPERA, CHAMADO, EM_ATENDIMENTO,
 * EM_COLETA, COLETA_REALIZADA, ATENDIMENTO_FINALIZADO, CONCLUIDO, FALTOU e CANCELADO.
 */
@Service
public class ClinicService {
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final Pattern TIME = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d(:[0-5]\\d)?$");

    private static final String SELECT_APPOINTMENT =
            "SELECT a.id, a.ticket_number, a.patient_id, p.user_id AS patient_user_id, p.full_name, p.cpf, "
                    + "p.birth_date, p.email, p.phone, p.payment_type, a.exams, a.desired_date, a.desired_time, "
                    + "a.notes, a.staff_note, a.document_path, a.status, a.attendant_id, a.confirmed_at, a.arrived_at, "
                    + "a.started_at, a.collection_started_at, a.collection_finished_at, a.finished_at, a.exited_at, "
                    + "a.created_at, a.updated_at "
                    + "FROM appointments a JOIN patients p ON p.id=a.patient_id";

    // Coluna de horário preenchida quando o agendamento entra em cada estado.
    private static final Map<String, String> TIME_COLUMNS = Map.of(
            "AGENDADO", "confirmed_at",
            "NA_ESPERA", "arrived_at",
            "EM_ATENDIMENTO", "started_at",
            "EM_COLETA", "collection_started_at",
            "COLETA_REALIZADA", "collection_finished_at",
            "ATENDIMENTO_FINALIZADO", "finished_at",
            "CONCLUIDO", "exited_at");

    private static final String IN_PROGRESS = "'CHAMADO','EM_ATENDIMENTO','EM_COLETA','COLETA_REALIZADA','ATENDIMENTO_FINALIZADO'";

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public ClinicService(JdbcTemplate jdbc, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    // ------------------------------------------------------------------ paciente

    /** Cria a solicitação do paciente autenticado. Os dados pessoais vêm do cadastro, não do formulário. */
    public Map<String, Object> createRequest(String userId, Map<String, String> form, List<String> exams,
            String documentPath) {
        String paymentType = form.get("paymentType");
        LocalDate desiredDate = parseDate(form.get("desiredDate"));
        LocalTime desiredTime = parseTime(form.get("desiredTime"));
        String notes = form.get("notes") == null ? null : form.get("notes").trim();
        if (exams.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selecione pelo menos um exame.");
        }
        if (notes != null && notes.length() > 1000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "As observações devem ter até 1000 caracteres.");
        }
        if (desiredDate.isBefore(LocalDate.now(RECIFE))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A data desejada não pode estar no passado.");
        }
        if (desiredTime.isBefore(LocalTime.of(7, 0)) || !desiredTime.isBefore(LocalTime.of(17, 0))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Escolha um horário entre 07:00 e 17:00.");
        }

        String appointmentId = tx.execute(ts -> {
            List<Map<String, Object>> patients = jdbc.queryForList(
                    "SELECT id,payment_type FROM patients WHERE user_id=? FOR UPDATE", userId);
            if (patients.isEmpty()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Perfil de paciente não encontrado.");
            }
            String patientId = (String) patients.get(0).get("id");
            if ("CONVENIO".equals(paymentType) || "PARTICULAR".equals(paymentType)) {
                jdbc.update("UPDATE patients SET payment_type=? WHERE id=?", paymentType, patientId);
            }

            jdbc.update("UPDATE appointment_sequence SET next_value=next_value+1 WHERE id=1");
            Long sequence = jdbc.queryForObject("SELECT next_value FROM appointment_sequence WHERE id=1", Long.class);
            String ticketNumber = "A" + sequence;

            LocalDateTime now = LocalDateTime.now(RECIFE);
            String id = UUID.randomUUID().toString();
            jdbc.update("INSERT INTO appointments(id,ticket_number,patient_id,exams,desired_date,desired_time,notes,"
                    + "document_path,status,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,'SOLICITADO',?,?)",
                    id, ticketNumber, patientId, Rows.toJson(exams), desiredDate, desiredTime,
                    notes == null || notes.isEmpty() ? null : notes, documentPath, now, now);
            addEvent(id, userId, "SOLICITADO", "Solicitação enviada pelo paciente.");
            return id;
        });

        Map<String, Object> appointment = details(appointmentId);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("id", appointmentId);
        summary.put("ticketNumber", appointment.get("ticket_number"));
        summary.put("status", appointment.get("status"));
        return summary;
    }

    public List<Map<String, Object>> listMine(String userId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                SELECT_APPOINTMENT + " WHERE p.user_id=? ORDER BY a.created_at DESC", userId);
        List<Map<String, Object>> result = new ArrayList<>();
        if (rows.isEmpty()) {
            return result;
        }
        List<Object> ids = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            ids.add(row.get("id"));
        }
        List<Map<String, Object>> events = jdbc.queryForList(
                "SELECT id,appointment_id,status,note,created_at FROM appointment_events WHERE appointment_id IN ("
                        + String.join(",", Collections.nCopies(ids.size(), "?")) + ") ORDER BY created_at ASC",
                ids.toArray());
        Map<Object, List<Map<String, Object>>> histories = new LinkedHashMap<>();
        for (Object id : ids) {
            histories.put(id, new ArrayList<>());
        }
        for (Map<String, Object> event : events) {
            histories.get(event.get("appointment_id")).add(Rows.clean(event));
        }
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = Rows.appointment(row);
            item.put("history", histories.get(row.get("id")));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> details(String id) {
        List<Map<String, Object>> rows = jdbc.queryForList(SELECT_APPOINTMENT + " WHERE a.id=?", id);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Solicitação não encontrada.");
        }
        List<Map<String, Object>> events = jdbc.queryForList(
                "SELECT e.id,e.status,e.note,e.created_at,u.name AS actor_name FROM appointment_events e "
                        + "LEFT JOIN users u ON u.id=e.actor_user_id WHERE e.appointment_id=? ORDER BY e.created_at ASC",
                id);
        Map<String, Object> item = Rows.appointment(rows.get(0));
        item.put("history", Rows.clean(events));
        return item;
    }

    /** Detalhes para o paciente dono da solicitação ou para a equipe. */
    public Map<String, Object> detailsFor(String id, String userId, String role) {
        Map<String, Object> item = details(id);
        if ("PACIENTE".equals(role) && !userId.equals(item.get("patient_user_id"))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Você não tem acesso a esta solicitação.");
        }
        return item;
    }

    public String documentPath(String id, String userId, String role) {
        Map<String, Object> item = detailsFor(id, userId, role);
        Object path = item.get("document_path");
        if (path == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Nenhum documento foi anexado.");
        }
        return String.valueOf(path);
    }

    public List<Map<String, Object>> notifications(String userId) {
        return Rows.clean(jdbc.queryForList(
                "SELECT id,appointment_id,title,message,is_read,created_at FROM notifications "
                        + "WHERE user_id=? ORDER BY created_at DESC LIMIT 50", userId));
    }

    public Map<String, Object> markNotificationRead(String id, String userId) {
        jdbc.update("UPDATE notifications SET is_read=1 WHERE id=? AND user_id=?", id, userId);
        return Map.of("success", true);
    }

    // ------------------------------------------------------------------ equipe

    public Map<String, Object> dashboard() {
        LocalDateTime start = LocalDate.now(RECIFE).atStartOfDay();
        LocalDateTime end = start.plusDays(1);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("waiting", count("SELECT COUNT(*) FROM appointments WHERE status='NA_ESPERA'"));
        result.put("in_service", count("SELECT COUNT(*) FROM appointments WHERE status IN "
                + "('CHAMADO','EM_ATENDIMENTO','COLETA_REALIZADA','ATENDIMENTO_FINALIZADO')"));
        result.put("in_collection", count("SELECT COUNT(*) FROM appointments WHERE status='EM_COLETA'"));
        result.put("finished", count("SELECT COUNT(*) FROM appointments WHERE status='CONCLUIDO' "
                + "AND exited_at>=? AND exited_at<?", start, end));
        result.put("pending", count("SELECT COUNT(*) FROM appointments "
                + "WHERE status IN ('SOLICITADO','AGUARDANDO_CONFIRMACAO')"));
        return result;
    }

    public List<Map<String, Object>> waitingQueue() {
        return appointments(SELECT_APPOINTMENT
                + " WHERE a.status IN ('NA_ESPERA','CHAMADO','EM_ATENDIMENTO','EM_COLETA','COLETA_REALIZADA','ATENDIMENTO_FINALIZADO')"
                + " ORDER BY a.arrived_at ASC");
    }

    public List<Map<String, Object>> pendingRequests() {
        return appointments(SELECT_APPOINTMENT
                + " WHERE a.status IN ('SOLICITADO','AGUARDANDO_CONFIRMACAO') ORDER BY a.created_at ASC");
    }

    public List<Map<String, Object>> search(String query) {
        String term = query == null ? "" : query.trim();
        if (term.isEmpty()) {
            return new ArrayList<>();
        }
        String digits = Cpf.normalize(term);
        LocalDate birthDate = null;
        try {
            if (term.matches("\\d{4}-\\d{2}-\\d{2}")) {
                birthDate = LocalDate.parse(term);
            } else if (term.matches("\\d{2}/\\d{2}/\\d{4}")) {
                birthDate = LocalDate.parse(term.substring(6) + "-" + term.substring(3, 5) + "-" + term.substring(0, 2));
            }
        } catch (DateTimeParseException e) {
            birthDate = null;
        }
        return appointments(SELECT_APPOINTMENT
                + " WHERE a.ticket_number=? OR p.cpf LIKE ? OR p.full_name LIKE ? OR p.birth_date=?"
                + " ORDER BY a.created_at DESC LIMIT 50",
                term.toUpperCase(), "%" + (digits.isEmpty() ? term : digits) + "%", "%" + term + "%", birthDate);
    }

    public Map<String, Object> approve(String id, String actorId) {
        return advance(id, actorId, List.of("SOLICITADO"), "AGUARDANDO_CONFIRMACAO",
                "Solicitação aprovada; aguardando confirmação do agendamento.", null);
    }

    public Map<String, Object> confirm(String id, String actorId, String date, String time) {
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("desired_date", parseDate(date));
        extra.put("desired_time", parseTime(time));
        return advance(id, actorId, List.of("AGUARDANDO_CONFIRMACAO"), "AGENDADO",
                "Agendamento confirmado pela equipe.", extra);
    }

    public Map<String, Object> arrive(String id, String actorId) {
        return advance(id, actorId, List.of("AGENDADO"), "NA_ESPERA", "Chegada registrada na recepção.", null);
    }

    public Map<String, Object> startConsultation(String id, String actorId) {
        return advance(id, actorId, List.of("CHAMADO"), "EM_ATENDIMENTO", "Atendimento iniciado.", null);
    }

    public Map<String, Object> startCollection(String id, String actorId) {
        return advance(id, actorId, List.of("EM_ATENDIMENTO"), "EM_COLETA", "Coleta iniciada.", null);
    }

    public Map<String, Object> finishCollection(String id, String actorId) {
        return advance(id, actorId, List.of("EM_COLETA"), "COLETA_REALIZADA", "Coleta realizada.", null);
    }

    public Map<String, Object> finish(String id, String actorId, String note) {
        String cleanNote = note == null || note.isBlank() ? null : note.trim();
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("staff_note", cleanNote);
        return advance(id, actorId, List.of("COLETA_REALIZADA"), "ATENDIMENTO_FINALIZADO",
                cleanNote == null ? "Atendimento finalizado." : cleanNote, extra);
    }

    public Map<String, Object> registerExit(String id, String actorId) {
        return advance(id, actorId, List.of("ATENDIMENTO_FINALIZADO"), "CONCLUIDO", "Saída do paciente registrada.", null);
    }

    public Map<String, Object> markNoShow(String id, String actorId) {
        return advance(id, actorId, List.of("AGENDADO"), "FALTOU", "Paciente não compareceu.", null);
    }

    public Map<String, Object> cancel(String id, String actorId, String note) {
        return advance(id, actorId, List.of("SOLICITADO", "AGUARDANDO_CONFIRMACAO", "AGENDADO"), "CANCELADO",
                note == null || note.isBlank() ? "Solicitação cancelada." : note.trim(), null);
    }

    /** Chama o paciente há mais tempo na espera. Cada atendente só atende um paciente por vez. */
    public Map<String, Object> callNext(String actorId) {
        String id = tx.execute(ts -> {
            List<Map<String, Object>> active = jdbc.queryForList(
                    "SELECT ticket_number FROM appointments WHERE attendant_id=? AND status IN (" + IN_PROGRESS + ") "
                            + "ORDER BY updated_at DESC LIMIT 1 FOR UPDATE", actorId);
            if (!active.isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Conclua o atendimento " + active.get(0).get("ticket_number") + " antes de chamar outro paciente.");
            }
            List<Map<String, Object>> rows = jdbc.queryForList(
                    SELECT_APPOINTMENT + " WHERE a.status='NA_ESPERA' ORDER BY a.arrived_at ASC LIMIT 1 FOR UPDATE");
            if (rows.isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT, "Não há pacientes aguardando.");
            }
            Map<String, Object> next = rows.get(0);
            String appointmentId = (String) next.get("id");
            jdbc.update("UPDATE appointments SET status='CHAMADO', attendant_id=?, updated_at=? WHERE id=?",
                    actorId, LocalDateTime.now(RECIFE), appointmentId);
            addEvent(appointmentId, actorId, "CHAMADO", "Paciente chamado para atendimento.");
            sendNotification((String) next.get("patient_user_id"), appointmentId, "É sua vez",
                    "Dirija-se ao guichê para iniciar o atendimento.");
            return appointmentId;
        });
        return details(id);
    }

    // ------------------------------------------------------------------ internos

    /** Muda o estado respeitando a máquina de estados; registra histórico e notifica o paciente. */
    private Map<String, Object> advance(String id, String actorId, List<String> allowed, String next, String note,
            Map<String, Object> extra) {
        tx.executeWithoutResult(ts -> {
            List<Map<String, Object>> rows = jdbc.queryForList(SELECT_APPOINTMENT + " WHERE a.id=? FOR UPDATE", id);
            if (rows.isEmpty()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Solicitação não encontrada.");
            }
            Map<String, Object> current = rows.get(0);
            String currentStatus = String.valueOf(current.get("status"));
            if (!allowed.contains(currentStatus)) {
                throw new ApiException(HttpStatus.CONFLICT, "A solicitação não pode avançar de " + currentStatus + ".");
            }

            LocalDateTime now = LocalDateTime.now(RECIFE);
            // Os nomes de coluna vêm de constantes deste arquivo; os valores sempre como parâmetros.
            StringBuilder sql = new StringBuilder("UPDATE appointments SET status=?, updated_at=?");
            List<Object> params = new ArrayList<>();
            params.add(next);
            params.add(now);
            String timeColumn = TIME_COLUMNS.get(next);
            if (timeColumn != null) {
                sql.append(", ").append(timeColumn).append("=?");
                params.add(now);
            }
            if (extra != null) {
                for (Map.Entry<String, Object> entry : extra.entrySet()) {
                    sql.append(", ").append(entry.getKey()).append("=?");
                    params.add(entry.getValue());
                }
            }
            sql.append(" WHERE id=?");
            params.add(id);
            jdbc.update(sql.toString(), params.toArray());

            addEvent(id, actorId, next, note);
            sendNotification((String) current.get("patient_user_id"), id, "Atualização da solicitação", note);
        });
        return details(id);
    }

    private List<Map<String, Object>> appointments(String sql, Object... args) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(sql, args)) {
            result.add(Rows.appointment(row));
        }
        return result;
    }

    private void addEvent(String appointmentId, String actorId, String status, String note) {
        jdbc.update("INSERT INTO appointment_events(id,appointment_id,actor_user_id,status,note,created_at) "
                + "VALUES(?,?,?,?,?,?)", UUID.randomUUID().toString(), appointmentId, actorId, status, note,
                LocalDateTime.now(RECIFE));
    }

    private void sendNotification(String userId, String appointmentId, String title, String message) {
        jdbc.update("INSERT INTO notifications(id,user_id,appointment_id,title,message,created_at) "
                + "VALUES(?,?,?,?,?,?)", UUID.randomUUID().toString(), userId, appointmentId, title, message,
                LocalDateTime.now(RECIFE));
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value == null ? "" : value.trim());
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Informe uma data e um horário válidos.");
        }
    }

    private static LocalTime parseTime(String value) {
        if (value == null || !TIME.matcher(value.trim()).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Informe uma data e um horário válidos.");
        }
        return LocalTime.parse(value.trim());
    }
}
