package br.com.nassautickets.queue;

import br.com.nassautickets.common.ApiException;
import br.com.nassautickets.common.Rows;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Senhas SP/SE/SG: emissão, chamadas, atendimento e painel. */
@Service
public class TicketService {
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final List<String> TYPES = List.of("SP", "SE", "SG");

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final boolean enforceBusinessHours;

    public TicketService(JdbcTemplate jdbc, TransactionTemplate tx,
            @Value("${nassau.enforce-business-hours:true}") boolean enforceBusinessHours) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.enforceBusinessHours = enforceBusinessHours;
    }

    public Map<String, Object> createTicket(String type) {
        ensureBusinessHours();
        if (!TYPES.contains(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tipo de senha inválido.");
        }
        return tx.execute(ts -> {
            LocalDate today = LocalDate.now(RECIFE);
            LocalDateTime now = LocalDateTime.now(RECIFE);
            jdbc.update("INSERT INTO ticket_sequences(issue_date,type,next_sequence) VALUES(?,?,2) "
                    + "ON DUPLICATE KEY UPDATE next_sequence=next_sequence+1", today, type);
            Long sequence = jdbc.queryForObject(
                    "SELECT next_sequence-1 FROM ticket_sequences WHERE issue_date=? AND type=? FOR UPDATE",
                    Long.class, today, type);
            int sequenceNumber = sequence == null ? 1 : sequence.intValue();
            String number = today.format(DateTimeFormatter.ofPattern("yyMMdd")) + "-" + type
                    + String.format("%03d", sequenceNumber);
            String id = UUID.randomUUID().toString();
            jdbc.update("INSERT INTO tickets(id,number,type,sequence_number,issue_date,status,issued_at) "
                    + "VALUES(?,?,?,?,?,'AGUARDANDO',?)", id, number, type, sequenceNumber, today, now);
            jdbc.update("INSERT INTO audit_events(ticket_id,action,metadata) "
                    + "VALUES(?,'EMISSAO',JSON_OBJECT('type',?,'number',?))", id, type, number);

            Map<String, Object> ticket = new LinkedHashMap<>();
            ticket.put("id", id);
            ticket.put("number", number);
            ticket.put("type", type);
            ticket.put("status", "AGUARDANDO");
            ticket.put("issued_at", now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            return ticket;
        });
    }

    public Map<String, Object> queue() {
        List<Map<String, Object>> waiting = jdbc.queryForList(
                "SELECT id,number,type,status,issued_at FROM tickets WHERE status='AGUARDANDO' ORDER BY issued_at ASC");
        List<Map<String, Object>> history = jdbc.queryForList(
                "SELECT id,number,type,counter,status,first_call_at AS called_at FROM tickets "
                        + "WHERE first_call_at IS NOT NULL ORDER BY first_call_at DESC LIMIT 5");
        List<Map<String, Object>> current = jdbc.queryForList(
                "SELECT id,number,type,counter,status,call_count FROM tickets "
                        + "WHERE first_call_at IS NOT NULL ORDER BY first_call_at DESC LIMIT 1");
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("waiting", Rows.clean(waiting));
        response.put("current", current.isEmpty() ? null : Rows.clean(current.get(0)));
        response.put("history", Rows.clean(history));
        return response;
    }

    public Map<String, Object> callNext(String userId, int counter) {
        ensureBusinessHours();
        if (counter < 1 || counter > 99) {
            throw new ApiException(HttpStatus.CONFLICT, "Guichê inválido.");
        }
        return tx.execute(ts -> {
            List<Map<String, Object>> activeRows = jdbc.queryForList(
                    "SELECT id,number,status FROM tickets WHERE attendant_id=? "
                            + "AND status IN ('CHAMADA','CHAMADA_NOVAMENTE','EM_ATENDIMENTO') "
                            + "ORDER BY first_call_at DESC LIMIT 1 FOR UPDATE", userId);
            if (!activeRows.isEmpty()) {
                Map<String, Object> active = activeRows.get(0);
                if ("CHAMADA_NOVAMENTE".equals(active.get("status"))) {
                    // Regra: depois da 2ª chamada sem comparecimento, a senha é descartada.
                    jdbc.update("UPDATE tickets SET status='NAO_COMPARECEU' WHERE id=?", active.get("id"));
                    jdbc.update("INSERT INTO audit_events(ticket_id,actor_user_id,action,metadata) "
                            + "VALUES(?,?,'NAO_COMPARECEU',JSON_OBJECT('reason','segunda chamada sem comparecimento'))",
                            active.get("id"), userId);
                } else {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "Finalize o atendimento da senha " + active.get("number") + " antes de chamar outra.");
                }
            }

            // Ordem-base SP -> SE/SG -> SP -> SE/SG (regras de negócio 3 a 6).
            String lastType = jdbc.queryForObject("SELECT last_type FROM queue_control WHERE id=1 FOR UPDATE",
                    String.class);
            List<String> candidates = "SP".equals(lastType) ? List.of("SE", "SG", "SP") : List.of("SP", "SE", "SG");
            Map<String, Object> selected = null;
            for (String type : candidates) {
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT id,type FROM tickets WHERE status='AGUARDANDO' AND type=? "
                                + "ORDER BY issued_at ASC LIMIT 1 FOR UPDATE", type);
                if (!rows.isEmpty()) {
                    selected = rows.get(0);
                    break;
                }
            }
            if (selected == null) {
                throw new ApiException(HttpStatus.CONFLICT, "Não há senhas aguardando atendimento.");
            }

            jdbc.update("UPDATE tickets SET status='CHAMADA',first_call_at=?,call_count=1,counter=?,attendant_id=? "
                    + "WHERE id=? AND status='AGUARDANDO'", LocalDateTime.now(RECIFE), counter, userId, selected.get("id"));
            jdbc.update("UPDATE queue_control SET last_type=? WHERE id=1", selected.get("type"));
            jdbc.update("INSERT INTO audit_events(ticket_id,actor_user_id,counter,action) VALUES(?,?,?,'CHAMADA')",
                    selected.get("id"), userId, counter);
            return Rows.clean(jdbc.queryForMap("SELECT * FROM tickets WHERE id=?", selected.get("id")));
        });
    }

    public Map<String, Object> repeatCall(String userId, String ticketId) {
        return tx.execute(ts -> {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT * FROM tickets WHERE id=? AND attendant_id=? FOR UPDATE", ticketId, userId);
            if (rows.isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT, "Senha não encontrada para este atendente.");
            }
            Map<String, Object> ticket = rows.get(0);
            String current = String.valueOf(ticket.get("status"));
            if (!List.of("CHAMADA", "CHAMADA_NOVAMENTE").contains(current)) {
                throw new ApiException(HttpStatus.CONFLICT, "A senha não pode ser chamada novamente neste estado.");
            }
            int calls = ((Number) ticket.get("call_count")).intValue();
            if (calls >= 2) {
                jdbc.update("UPDATE tickets SET status='NAO_COMPARECEU' WHERE id=?", ticketId);
                jdbc.update("INSERT INTO audit_events(ticket_id,actor_user_id,counter,action) VALUES(?,?,?,'NAO_COMPARECEU')",
                        ticketId, userId, ticket.get("counter"));
                Map<String, Object> result = Rows.clean(ticket);
                result.put("status", "NAO_COMPARECEU");
                return result;
            }
            jdbc.update("UPDATE tickets SET status='CHAMADA_NOVAMENTE',second_call_at=?,call_count=2 WHERE id=?",
                    LocalDateTime.now(RECIFE), ticketId);
            jdbc.update("INSERT INTO audit_events(ticket_id,actor_user_id,counter,action) VALUES(?,?,?,'CHAMADA_NOVAMENTE')",
                    ticketId, userId, ticket.get("counter"));
            return Rows.clean(jdbc.queryForMap("SELECT * FROM tickets WHERE id=?", ticketId));
        });
    }

    public Map<String, Object> startTicket(String userId, String ticketId) {
        return updateState(userId, ticketId, "EM_ATENDIMENTO", "started_at", List.of("CHAMADA", "CHAMADA_NOVAMENTE"),
                "INICIO_ATENDIMENTO", "A senha não está disponível para início.");
    }

    public Map<String, Object> finishTicket(String userId, String ticketId) {
        return updateState(userId, ticketId, "ATENDIDA", "finished_at", List.of("EM_ATENDIMENTO"),
                "FINALIZACAO_ATENDIMENTO", "A senha não está em atendimento.");
    }

    // timestampColumn vem sempre de constantes deste arquivo (nunca de dados do usuário).
    private Map<String, Object> updateState(String userId, String ticketId, String nextStatus, String timestampColumn,
            List<String> allowed, String auditAction, String errorMessage) {
        return tx.execute(ts -> {
            String placeholders = String.join(",", Collections.nCopies(allowed.size(), "?"));
            List<Object> params = new ArrayList<>();
            params.add(nextStatus);
            params.add(LocalDateTime.now(RECIFE));
            params.add(ticketId);
            params.add(userId);
            params.addAll(allowed);
            int changed = jdbc.update("UPDATE tickets SET status=?," + timestampColumn + "=? "
                    + "WHERE id=? AND attendant_id=? AND status IN (" + placeholders + ")", params.toArray());
            if (changed == 0) {
                throw new ApiException(HttpStatus.CONFLICT, errorMessage);
            }
            jdbc.update("INSERT INTO audit_events(ticket_id,actor_user_id,counter,action) "
                    + "SELECT id,attendant_id,counter,? FROM tickets WHERE id=?", auditAction, ticketId);
            return Rows.clean(jdbc.queryForMap("SELECT * FROM tickets WHERE id=?", ticketId));
        });
    }

    private void ensureBusinessHours() {
        if (!enforceBusinessHours) {
            return;
        }
        int hour = LocalDateTime.now(RECIFE).getHour();
        if (hour < 7 || hour >= 17) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Atendimento fora do expediente. O horário de operação é das 07:00 às 17:00.");
        }
    }
}
